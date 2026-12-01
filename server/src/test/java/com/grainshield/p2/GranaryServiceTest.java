package com.grainshield.p2;

import com.grainshield.common.BizException;
import com.grainshield.common.DemoDataStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * P2 粮仓台账 + 品种管理 · 范曦蓓（整合人陈硕补齐）—— 单元测试
 *
 * 直接测业务层 + 内存仓储（共享 DemoDataStore），不启 Spring 容器。
 * 覆盖：CRUD 闭环、编号重复校验（TC-06～08）、有库存禁删、
 * 品种唯一（F-09，出入库下拉数据源）、查询关键字。
 */
class GranaryServiceTest {

    private GranaryService service;

    @BeforeEach
    void setUp() {
        service = new GranaryService(new InMemoryGranaryRepository(new DemoDataStore()));
    }

    private static Map<String, Object> body(String code, String name) {
        Map<String, Object> m = new HashMap<String, Object>();
        m.put("granary_code", code);
        m.put("name", name);
        m.put("address", "测试地址");
        m.put("capacity", 1000);
        m.put("keeper_id", 2);
        return m;
    }

    @Test
    @DisplayName("TC-06 演示基线：默认 3 个粮仓 / 3 个品种")
    void demoBaseline() {
        assertEquals(3, service.listGranaries(null).size());
        assertEquals(3, service.listGrainTypes().size());
        Map<String, Object> g = service.getGranary(1L);
        assertEquals("G-001", g.get("granary_code"));
        assertEquals("城东一号仓", g.get("name"));
    }

    @Test
    @DisplayName("TC-07 新增粮仓成功：ID 自增、字段回显")
    void createGranaryOk() {
        Map<String, Object> g = service.createGranary(body("G-004", "南郊粮仓"));
        assertNotNull(g.get("id"));
        assertEquals("G-004", g.get("granary_code"));
        assertEquals(0, new BigDecimal("1000").compareTo(new BigDecimal(String.valueOf(g.get("capacity")))));
        assertEquals(4, service.listGranaries(null).size());
    }

    @Test
    @DisplayName("TC-08 编号重复被拦截（新增与更新两个入口）")
    void duplicateCodeRejected() {
        BizException create = assertThrows(BizException.class,
                () -> service.createGranary(body("G-001", "重名仓")));
        assertTrue(create.getMessage().contains("编号已存在"));

        Map<String, Object> patch = new HashMap<String, Object>();
        patch.put("granary_code", "G-002");
        BizException update = assertThrows(BizException.class,
                () -> service.updateGranary(1L, patch));
        assertTrue(update.getMessage().contains("编号已存在"));
    }

    @Test
    @DisplayName("编号 / 名称必填，仓容不能为负")
    void requiredFields() {
        assertTrue(assertThrows(BizException.class, () -> service.createGranary(body("", "无编号仓")))
                .getMessage().contains("编号不能为空"));
        assertTrue(assertThrows(BizException.class, () -> service.createGranary(body("G-005", "")))
                .getMessage().contains("名称不能为空"));
        Map<String, Object> bad = body("G-006", "负容量仓");
        bad.put("capacity", -1);
        assertTrue(assertThrows(BizException.class, () -> service.createGranary(bad))
                .getMessage().contains("负数"));
    }

    @Test
    @DisplayName("F-03 有库存的粮仓禁止删除（G-002 有玉米库存）")
    void deleteWithInventoryRejected() {
        BizException e = assertThrows(BizException.class, () -> service.deleteGranary(2L));
        assertTrue(e.getMessage().contains("禁止删除"));
    }

    @Test
    @DisplayName("F-03 无库存的粮仓可以删除")
    void deleteEmptyGranaryOk() {
        long id = ((Number) service.createGranary(body("G-099", "临时仓")).get("id")).longValue();
        service.deleteGranary(id);
        assertTrue(assertThrows(BizException.class, () -> service.getGranary(id))
                .getMessage().contains("粮仓不存在"));
    }

    @Test
    @DisplayName("更新粮仓：改名不改号，编号唯一校验排除自身")
    void updateGranaryOk() {
        Map<String, Object> patch = new HashMap<String, Object>();
        patch.put("name", "城东一号仓（扩建）");
        Map<String, Object> updated = service.updateGranary(1L, patch);
        assertEquals("城东一号仓（扩建）", updated.get("name"));
        assertEquals("G-001", updated.get("granary_code"));

        // 编号保持不变时更新不应误报重复
        Map<String, Object> keepCode = new HashMap<String, Object>();
        keepCode.put("granary_code", "G-001");
        keepCode.put("name", "城东一号仓");
        service.updateGranary(1L, keepCode);
    }

    @Test
    @DisplayName("TC-09 品种新增 / 重名拦截 / 更新（F-09 出入库下拉数据源）")
    void grainTypeCrud() {
        Map<String, Object> created = service.createGrainType(map("grain_type_name", "大豆"));
        assertEquals("大豆", created.get("grain_type_name"));

        assertTrue(assertThrows(BizException.class, () -> service.createGrainType(map("grain_type_name", "大豆")))
                .getMessage().contains("品种已存在"));
        assertTrue(assertThrows(BizException.class, () -> service.createGrainType(map("grain_type_name", "  ")))
                .getMessage().contains("名称不能为空"));

        long id = ((Number) created.get("id")).longValue();
        assertEquals("燕麦", service.updateGrainType(id, map("grain_type_name", "燕麦")).get("grain_type_name"));
    }

    @Test
    @DisplayName("关键字查询：匹配编号或名称")
    void keywordSearch() {
        Map<String, Object> q = new HashMap<String, Object>();
        q.put("keyword", "G-002");
        List<Map<String, Object>> byCode = service.listGranaries(q);
        assertEquals(1, byCode.size());
        assertEquals("城东二号仓", byCode.get(0).get("name"));

        q.put("keyword", "城东");
        assertEquals(2, service.listGranaries(q).size());
    }

    private static Map<String, Object> map(String key, Object value) {
        Map<String, Object> m = new HashMap<String, Object>();
        m.put(key, value);
        return m;
    }
}
