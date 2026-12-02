package com.grainshield.p3;

import com.grainshield.common.BizException;
import com.grainshield.common.DemoDataStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * P3 出入库与库存 · 阮宇翔 —— 单元测试（整合人陈硕按 p1 样板补齐）
 *
 * 直接测业务层 + 内存仓储（共享 DemoDataStore，与 db/demo_data.sql 同口径），
 * 不启 Spring 容器。覆盖：入库校验与库存联动（TC-09）、出库不足拦截（TC-12）、
 * 单据过滤、阈值设置与预警动态重算（TC-22 / TC-23，补货达到阈值自动解除）。
 */
class InventoryServiceTest {

    private DemoDataStore store;
    private InventoryService service;

    @BeforeEach
    void setUp() {
        store = new DemoDataStore();
        InventoryRepository repository = new InMemoryInventoryRepository(store);
        service = new InventoryService();
        ReflectionTestUtils.setField(service, "repo", repository);
    }

    private static Map<String, Object> body(long granaryId, String grainType, double quantity) {
        Map<String, Object> m = new HashMap<String, Object>();
        m.put("granary_id", granaryId);
        m.put("grain_type", grainType);
        m.put("quantity", quantity);
        return m;
    }

    private static Map<String, Object> operator(long id) {
        Map<String, Object> m = new HashMap<String, Object>();
        m.put("id", id);
        return m;
    }

    private BigDecimal quantityOf(long granaryId, String grainType) {
        List<Map<String, Object>> rows = service.getInventoryByGranary((int) granaryId);
        for (Map<String, Object> row : rows) {
            if (grainType.equals(String.valueOf(row.get("grain_type")))) {
                return new BigDecimal(String.valueOf(row.get("quantity")));
            }
        }
        return null;
    }

    @Test
    @DisplayName("TC-09 入库：库存按数量增加，单据生成且可按粮仓过滤")
    void inboundAddsInventory() {
        BigDecimal before = quantityOf(1L, "稻谷"); // 基线 1200
        assertEquals(new BigDecimal("1200.00"), before);

        Map<String, Object> order = service.createInbound(body(1L, "稻谷", 100), operator(2));
        assertNotNull(order.get("order_no"));
        assertEquals(0, new BigDecimal("100").compareTo(new BigDecimal(String.valueOf(order.get("quantity")))));

        BigDecimal after = quantityOf(1L, "稻谷");
        assertEquals(new BigDecimal("1300.00"), after);

        Map<String, Object> q = new HashMap<String, Object>();
        q.put("granary_id", "1");
        assertEquals(3, service.listInbound(q).size()); // 基线 2 条（granary 1）+ 新 1 条
    }

    @Test
    @DisplayName("TC-10 入库数量非法（<=0 / 非数字）被拦截")
    void inboundValidatesQuantity() {
        assertTrue(assertThrows(BizException.class, () -> service.createInbound(body(1L, "稻谷", 0), operator(2)))
                .getMessage().contains("大于 0"));
        Map<String, Object> bad = body(1L, "稻谷", 1);
        bad.put("quantity", "abc");
        assertTrue(assertThrows(BizException.class, () -> service.createInbound(bad, operator(2)))
                .getMessage().contains("格式不合法"));
    }

    @Test
    @DisplayName("入库校验粮仓存在：不存在的仓直接 400")
    void inboundValidatesGranary() {
        BizException e = assertThrows(BizException.class,
                () -> service.createInbound(body(99L, "稻谷", 10), operator(2)));
        assertTrue(e.getMessage().contains("粮仓不存在"));
    }

    @Test
    @DisplayName("TC-12 出库：库存扣减，且数量不足整单拦截、不生成单据")
    void outboundDeductsAndBlocksShortage() {
        int ordersBefore = service.listOutbound(new HashMap<String, Object>()).size();

        Map<String, Object> order = service.createOutbound(body(1L, "稻谷", 100), operator(2));
        assertEquals(0, new BigDecimal("100").compareTo(new BigDecimal(String.valueOf(order.get("quantity")))));
        assertEquals(new BigDecimal("1100.00"), quantityOf(1L, "稻谷"));

        // G-002 玉米只有 50 吨，出 99999 吨必须拦截
        BizException e = assertThrows(BizException.class,
                () -> service.createOutbound(body(2L, "玉米", 99999), operator(2)));
        assertTrue(e.getMessage().contains("库存不足"));
        assertEquals(ordersBefore + 1, service.listOutbound(new HashMap<String, Object>()).size());
    }

    @Test
    @DisplayName("新粮仓（P2 刚建的）立即可入库：跨功能包数据联动")
    void granaryCreatedInP2IsVisible() {
        com.grainshield.p2.GranaryService granaryService =
                new com.grainshield.p2.GranaryService(
                        new com.grainshield.p2.InMemoryGranaryRepository(store));
        com.grainshield.p2.Granary input = new com.grainshield.p2.Granary();
        input.setGranaryCode("G-004");
        input.setName("南郊粮仓");
        com.grainshield.p2.Granary created = granaryService.create(input);
        long newId = created.getId().longValue();

        // 同一个 store：P3 的入库校验应认识这个新仓
        Map<String, Object> order = service.createInbound(body(newId, "玉米", 10), operator(2));
        assertNotNull(order.get("order_no"));
        assertEquals(0, new BigDecimal("10").compareTo(new BigDecimal(String.valueOf(order.get("quantity")))));
    }

    @Test
    @DisplayName("TC-22 / TC-23 阈值与预警：低于阈值预警，补货达到阈值自动解除（等于不算）")
    void thresholdAndWarnings() {
        // 基线：G-002 玉米 50 < 100，应有 1 条预警
        assertEquals(1, service.listWarnings().size());

        // 补货 50 吨到 100 = 阈值，恰好等于不预警
        service.createInbound(body(2L, "玉米", 50), operator(2));
        assertEquals(0, service.listWarnings().size());

        // 调高阈值到 150，重新触发预警
        Map<String, Object> th = new HashMap<String, Object>();
        th.put("granary_id", 2L);
        th.put("grain_type", "玉米");
        th.put("min_quantity", 150);
        Map<String, Object> updated = service.setThreshold(th);
        assertEquals(0, new BigDecimal("150").compareTo(new BigDecimal(String.valueOf(updated.get("min_quantity")))));
        assertEquals(1, service.listWarnings().size());

        // 预警明细字段与契约一致
        Map<String, Object> warning = service.listWarnings().get(0);
        assertEquals("G-002", warning.get("granary_code"));
        assertEquals("城东二号仓", warning.get("granary_name"));
        assertEquals("玉米", warning.get("grain_type"));
    }

    @Test
    @DisplayName("阈值非法：负数被拦截；不存在的粮仓被拦截（防孤儿库存行）")
    void thresholdValidates() {
        Map<String, Object> th = new HashMap<String, Object>();
        th.put("granary_id", 1L);
        th.put("grain_type", "稻谷");
        th.put("min_quantity", -5);
        assertTrue(assertThrows(BizException.class, () -> service.setThreshold(th))
                .getMessage().contains("负数"));

        Map<String, Object> ghost = new HashMap<String, Object>();
        ghost.put("granary_id", 99L);
        ghost.put("grain_type", "稻谷");
        ghost.put("min_quantity", 100);
        assertTrue(assertThrows(BizException.class, () -> service.setThreshold(ghost))
                .getMessage().contains("粮仓不存在"));
    }
}
