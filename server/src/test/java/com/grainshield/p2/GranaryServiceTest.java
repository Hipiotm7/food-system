package com.grainshield.p2;

import com.grainshield.common.BizException;
import com.grainshield.common.MockStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * P2 粮仓台账 / 品种资料 单元测试 · 范曦蓓
 * 直接跑内存实现，不需要 MySQL；覆盖 TC-06 / TC-07 / TC-08 / TC-21 的业务分支。
 */
class GranaryServiceTest {

    private MockStore store;
    private GranaryRepository granaryRepository;
    private GranaryService granaryService;
    private GrainTypeService grainTypeService;

    @BeforeEach
    void setUp() {
        store = new MockStore();
        granaryRepository = new InMemoryGranaryRepository(store);
        granaryService = new GranaryService(granaryRepository);
        grainTypeService = new GrainTypeService(new InMemoryGrainTypeRepository(store));
    }

    @Test
    @DisplayName("列表返回骨架预置的演示粮仓")
    void listReturnsDemoData() {
        List<Granary> rows = granaryService.list(null, null, null);
        assertFalse(rows.isEmpty());
        assertNotNull(rows.get(0).getGranaryCode());
    }

    @Test
    @DisplayName("TC-06 新增缺名称被拒绝")
    void createWithoutNameIsRejected() {
        Granary input = new Granary();
        input.setGranaryCode("T-001");
        input.setName("   ");

        BizException ex = assertThrows(BizException.class, () -> granaryService.create(input));
        assertEquals("粮仓名称不能为空", ex.getMessage());
    }

    @Test
    @DisplayName("TC-07 编号重复被拒绝")
    void createWithDuplicateCodeIsRejected() {
        Granary first = granaryService.list(null, null, null).get(0);

        Granary input = new Granary();
        input.setGranaryCode(first.getGranaryCode());
        input.setName("重复编号测试仓");

        BizException ex = assertThrows(BizException.class, () -> granaryService.create(input));
        assertTrue(ex.getMessage().startsWith("粮仓编号已存在："));
    }

    @Test
    @DisplayName("修改时把编号改成别的粮仓已用编号会被拒绝")
    void updateToDuplicateCodeIsRejected() {
        List<Granary> rows = granaryService.list(null, null, null);
        Granary first = rows.get(0);
        Granary second = rows.get(1);

        Granary input = new Granary();
        input.setGranaryCode(first.getGranaryCode());
        input.setName(second.getName());

        BizException ex = assertThrows(BizException.class, () -> granaryService.update(second.getId(), input));
        assertTrue(ex.getMessage().startsWith("粮仓编号已存在："));
    }

    @Test
    @DisplayName("修改粮仓名称成功")
    void updateGranaryNameSucceeds() {
        Granary first = granaryService.list(null, null, null).get(0);

        Granary input = new Granary();
        input.setGranaryCode(first.getGranaryCode());
        input.setName(first.getName() + "（改）");

        Granary updated = granaryService.update(first.getId(), input);
        assertEquals(first.getName() + "（改）", updated.getName());
        assertEquals(first.getGranaryCode(), updated.getGranaryCode());
    }

    @Test
    @DisplayName("TC-08 有库存的粮仓禁止删除")
    void deleteGranaryWithStockIsRejected() {
        Granary withStock = null;
        for (Granary row : granaryService.list(null, null, null)) {
            if (granaryRepository.stockOf(row.getId()) > 0D) {
                withStock = row;
                break;
            }
        }
        assertNotNull(withStock, "演示数据里应有带库存的粮仓");

        final long id = withStock.getId();
        BizException ex = assertThrows(BizException.class, () -> granaryService.delete(id));
        assertTrue(ex.getMessage().contains("禁止删除"));
    }

    @Test
    @DisplayName("TC-08 无库存的新增粮仓可正常删除")
    void deleteEmptyGranarySucceeds() {
        Granary input = new Granary();
        input.setGranaryCode("T-002");
        input.setName("待删除空仓");
        Granary created = granaryService.create(input);
        assertNotNull(created.getId());

        granaryService.delete(created.getId());

        BizException ex = assertThrows(BizException.class, () -> granaryService.get(created.getId()));
        assertEquals("粮仓不存在", ex.getMessage());
    }

    @Test
    @DisplayName("TC-21 品种重名被拒绝")
    void createDuplicateGrainTypeIsRejected() {
        String existing = grainTypeService.list().get(0).getGrainTypeName();

        BizException ex = assertThrows(BizException.class, () -> grainTypeService.create(existing));
        assertTrue(ex.getMessage().startsWith("品种已存在："));
    }

    @Test
    @DisplayName("TC-21 品种改名成功")
    void updateGrainTypeNameSucceeds() {
        GrainType first = grainTypeService.list().get(0);
        GrainType updated = grainTypeService.update(first.getId(), first.getGrainTypeName() + "（改）");
        assertEquals(first.getGrainTypeName() + "（改）", updated.getGrainTypeName());
    }
}
