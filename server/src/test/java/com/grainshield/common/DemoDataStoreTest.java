package com.grainshield.common;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * P6 公共件 · 整合人陈硕 —— 统一数据仓的跨功能包联动测试
 *
 * 整合前各包内存数据互相割裂（P2 建仓 P3 看不见、P3 入库 P5 看板不动），
 * 本测试证明：memory 模式下四个功能包共享同一份 DemoDataStore，
 * 任何一个包写入，其他包立即可见。答辩讲「系统整合」时可以直接指这三条用例。
 */
class DemoDataStoreTest {

    private DemoDataStore store;

    @BeforeEach
    void setUp() {
        store = new DemoDataStore();
    }

    @Test
    @DisplayName("联动① P2 建仓 → P3 入库校验放行 + P5 看板计数 +1")
    void granarySharedAcrossP2P3P5() {
        assertEquals(3, store.countGranaries());

        Map<String, Object> created = store.insertGranary("G-010", "南郊粮仓", "测试地址",
                new BigDecimal("1000"), 2L);
        long id = ((Number) created.get("id")).longValue();

        // P3 视角：粮仓可见，可入库
        assertTrue(store.granaryExists(id));
        store.commitInbound("RKTEST", id, "玉米", new BigDecimal("10"), 2L);

        // P5 视角：粮仓数与库存总量同步变化
        assertEquals(4, store.countGranaries());
        assertEquals(4060.0, store.inventoryTotal(), 0.001);
    }

    @Test
    @DisplayName("联动② P3 入库/补货 → P5 库存总量、预警数、CSV 明细同步")
    void inventorySharedAcrossP3P5() {
        // 基线：4050 吨 / 1 条预警（G-002 玉米 50 < 100）
        assertEquals(4050.0, store.inventoryTotal(), 0.001);
        assertEquals(1, store.listWarnings().size());

        // 补货 50 吨，库存总量 +50，预警解除
        store.commitInbound("RKTEST", 2L, "玉米", new BigDecimal("50"), 2L);
        assertEquals(4100.0, store.inventoryTotal(), 0.001);
        assertEquals(0, store.listWarnings().size());

        // P5 的 CSV 明细行同步反映新数量
        boolean corn100 = false;
        for (Map<String, Object> row : store.inventoryViewRows()) {
            if ("玉米".equals(row.get("grain_type")) && "G-002".equals(row.get("granary_code"))) {
                corn100 = new BigDecimal(String.valueOf(row.get("quantity")))
                        .compareTo(new BigDecimal("100")) == 0;
            }
        }
        assertTrue(corn100, "P5 的 CSV 明细必须反映 P3 补货后的 100 吨");
    }

    @Test
    @DisplayName("联动③ P4 录入超限数据 → P5 看板环境记录数 / 告警数 +1")
    void envSharedAcrossP4P5() {
        int recordsBefore = store.countEnvRecords();
        int alarmsBefore = store.countEnvAlarms(26.0, 65.0); // 基线 2 条（66.8 / 65.5）

        store.insertEnv(1L, new BigDecimal("38.0"), new BigDecimal("85.0"),
                "none", LocalDateTime.of(2026, 12, 1, 9, 0, 0));

        assertEquals(recordsBefore + 1, store.countEnvRecords());
        assertEquals(alarmsBefore + 1, store.countEnvAlarms(26.0, 65.0));
    }
}
