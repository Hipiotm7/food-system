package com.grainshield.p4;

import com.grainshield.common.BizException;
import com.grainshield.common.DemoDataStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * P4 环境数据 + 温湿度超限告警 · 柳萤（由高兴按主仓约定改造）—— 单元测试
 *
 * 直接测业务层 + 内存仓储，不启 Spring 容器、不连数据库，与 P1 / P5 的写法一致。
 * 覆盖：录入校验、虫害枚举、重复拦截、批量导入（上限 / 部分成功 / 失败明细）、
 * 日期区间查询、告警阈值（严格大于，等于阈值不告警）。
 * 对应 GrainShield_一周执行模板.xlsx 的 P4 用例与加分项 G-01。
 */
class EnvDataServiceTest {

    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private InMemoryEnvDataRepository repository;
    private DemoDataStore store;
    private EnvDataService service;

    @BeforeEach
    void setUp() {
        store = new DemoDataStore();
        repository = new InMemoryEnvDataRepository(store);
        service = new EnvDataService(repository);
    }

    private static EnvData env(long granaryId, String temp, String humidity,
                               String pestLevel, String time) {
        EnvData e = new EnvData();
        e.setGranary_id(granaryId);
        e.setTemperature(new BigDecimal(temp));
        e.setHumidity(new BigDecimal(humidity));
        e.setPest_level(pestLevel);
        e.setRecorded_at(LocalDateTime.parse(time, FMT));
        return e;
    }

    @Test
    @DisplayName("录入成功：返回带主键的实体，字段与契约一致")
    void createOk() {
        EnvData saved = service.create(env(1L, "23.5", "61.0", "low", "2026-12-01 09:00:00"));
        assertNotNull(saved.getId());
        assertEquals(1L, saved.getGranary_id().longValue());
        assertEquals(new BigDecimal("23.5"), saved.getTemperature());
        assertEquals("low", saved.getPest_level());
        assertNotNull(repository.findById(saved.getId()));
    }

    @Test
    @DisplayName("粮仓必填")
    void createRequiresGranary() {
        BizException e = assertThrows(BizException.class,
                () -> service.create(env(0L, "23.5", "61.0", "none", "2026-12-01 09:00:00")));
        assertTrue(e.getMessage().contains("请选择粮仓"));
    }

    @Test
    @DisplayName("温度 / 湿度必填")
    void createRequiresTemperatureAndHumidity() {
        EnvData noTemp = env(1L, "23.5", "61.0", "none", "2026-12-01 09:00:00");
        noTemp.setTemperature(null);
        assertTrue(assertThrows(BizException.class, () -> service.create(noTemp))
                .getMessage().contains("温度不能为空"));

        EnvData noHumidity = env(1L, "23.5", "61.0", "none", "2026-12-01 09:00:00");
        noHumidity.setHumidity(null);
        assertTrue(assertThrows(BizException.class, () -> service.create(noHumidity))
                .getMessage().contains("湿度不能为空"));
    }

    @Test
    @DisplayName("虫害等级非法被拦截，缺省补 none")
    void pestLevelValidation() {
        EnvData bad = env(1L, "23.5", "61.0", "unknown", "2026-12-01 09:00:00");
        assertTrue(assertThrows(BizException.class, () -> service.create(bad))
                .getMessage().contains("none/low/medium/high"));

        EnvData blank = env(1L, "23.5", "61.0", "  ", "2026-12-01 10:00:00");
        assertEquals("none", service.create(blank).getPest_level());
    }

    @Test
    @DisplayName("同粮仓同记录时间不可重复")
    void createRejectsDuplicate() {
        EnvData first = env(1L, "23.5", "61.0", "none", "2026-12-01 09:00:00");
        service.create(first);
        BizException e = assertThrows(BizException.class,
                () -> service.create(env(1L, "24.0", "62.0", "none", "2026-12-01 09:00:00")));
        assertTrue(e.getMessage().contains("已存在环境记录"));
    }

    @Test
    @DisplayName("批量导入 3 条全成功")
    void batchAllSuccess() {
        List<EnvData> rows = new ArrayList<EnvData>();
        rows.add(env(1L, "22.0", "60.0", "none", "2026-12-01 09:00:00"));
        rows.add(env(1L, "23.0", "61.0", "low", "2026-12-01 10:00:00"));
        rows.add(env(2L, "24.0", "62.0", "medium", "2026-12-01 11:00:00"));
        BatchResult result = service.batchImport(rows);
        assertEquals(3, result.getSuccess_count());
        assertEquals(0, result.getFailed_count());
        assertTrue(result.getFailed_details().isEmpty());
    }

    @Test
    @DisplayName("批量导入超过 20 条被拒绝")
    void batchLimit() {
        List<EnvData> rows = new ArrayList<EnvData>();
        for (int i = 0; i < 21; i++) {
            rows.add(env(1L, "22.0", "60.0", "none",
                    String.format("2026-12-01 %02d:00:00", i)));
        }
        assertTrue(assertThrows(BizException.class, () -> service.batchImport(rows))
                .getMessage().contains("最多 20 条"));
    }

    @Test
    @DisplayName("批量内重复项给出失败明细，允许部分成功")
    void batchPartialFailure() {
        List<EnvData> rows = new ArrayList<EnvData>();
        rows.add(env(1L, "22.0", "60.0", "none", "2026-12-01 09:00:00"));
        rows.add(env(1L, "23.0", "61.0", "low", "2026-12-01 09:00:00"));
        BatchResult result = service.batchImport(rows);
        assertEquals(1, result.getSuccess_count());
        assertEquals(1, result.getFailed_count());
        assertEquals(2, result.getFailed_details().get(0).getIndex());
        assertTrue(result.getFailed_details().get(0).getReason().contains("重复"));
    }

    @Test
    @DisplayName("日期格式错误被拦截")
    void queryBadDate() {
        assertTrue(assertThrows(BizException.class,
                () -> service.query(1L, "2026/11/28", null))
                .getMessage().contains("格式不正确"));
    }

    @Test
    @DisplayName("按粮仓 + 日期区间查询（含首不含尾）")
    void queryByDateRange() {
        List<EnvData> rows = service.query(1L, "2026-11-28", "2026-11-28");
        assertEquals(1, rows.size());
        assertEquals(new BigDecimal("66.8"), rows.get(0).getHumidity());
    }

    @Test
    @DisplayName("超限告警：严格大于阈值，演示数据自带超限记录")
    void alarmsStrictlyGreater() {
        List<EnvData> alarms = service.alarms(26.0, 65.0);
        assertFalse(alarms.isEmpty(), "demo_data.sql 中 66.8 / 65.5 湿度应触发告警");
        for (EnvData e : alarms) {
            assertTrue(e.getTemperature().compareTo(new BigDecimal("26.0")) > 0
                            || e.getHumidity().compareTo(new BigDecimal("65.0")) > 0,
                    "返回项必须至少有一项超限");
        }
        // 等于阈值不告警
        EnvData edge = service.create(env(1L, "26.0", "65.0", "none", "2026-12-01 12:00:00"));
        for (EnvData e : service.alarms(26.0, 65.0)) {
            assertFalse(e.getId().equals(edge.getId()), "等于阈值不应出现在告警列表");
        }
    }

    @Test
    @DisplayName("自定义阈值生效")
    void alarmsCustomLimit() {
        List<EnvData> alarms = service.alarms(18.0, 58.0);
        assertTrue(alarms.size() > 2, "降低阈值后应命中更多演示记录");
    }

    @Test
    @DisplayName("整合整改：粮仓不存在时单条录入与批量导入都被拦截")
    void granaryMustExist() {
        BizException e = assertThrows(BizException.class, () ->
                service.create(env(99999L, "30.0", "70.0", "none", "2026-12-02 09:00:00")));
        assertTrue(e.getMessage().contains("粮仓不存在"));

        BatchResult batch = service.batchImport(Arrays.asList(
                env(99999L, "30.0", "70.0", "none", "2026-12-02 09:00:00")));
        assertEquals(0, batch.getSuccess_count());
        assertEquals(1, batch.getFailed_count());
        assertTrue(batch.getFailed_details().get(0).getReason().contains("粮仓不存在"));
    }

    @Test
    @DisplayName("整合联动：P2 新建粮仓后 P4 立即可录环境数据")
    void newGranaryCanRecordEnv() {
        Map<String, Object> g = store.insertGranary("G-P4", "联动测试仓", "测试地址",
                new BigDecimal("1000"), null);
        long id = ((Number) g.get("id")).longValue();
        EnvData saved = service.create(env(id, "30.0", "70.0", "none", "2026-12-02 09:00:00"));
        assertNotNull(saved.getId());
        assertEquals(21, service.query(null, null, null).size());
    }
}
