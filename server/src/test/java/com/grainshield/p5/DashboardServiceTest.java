package com.grainshield.p5;

import com.grainshield.common.DemoDataStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * P5 首页看板与备份 · 王润泽 —— 单元测试
 *
 * 直接测业务层，不启 Spring 容器、不连数据库，`mvn test` 秒级跑完。
 * 覆盖：看板 7 个指标、CSV 导出（BOM / 转义 / 预警标记）、备份落盘与日志。
 * 用例与 GrainShield_一周执行模板.xlsx 的 TC-18 / TC-19 / TC-26 对应。
 */
class DashboardServiceTest {

    private DashboardRepository repository;
    private DashboardService service;
    private File backupDir;

    @BeforeEach
    void setUp(@TempDir Path tempDir) {
        repository = new InMemoryDashboardRepository(new DemoDataStore());
        backupDir = tempDir.toFile();
        service = newService(repository, backupDir);
    }

    private DashboardService newService(DashboardRepository repo, File dir) {
        BackupWriter writer = new SnapshotBackupWriter(repo, dir.getAbsolutePath());
        // 阈值与 application.yml 的 grainshield.temperature-max / humidity-max 一致（26 / 65）
        return new DashboardService(repo, writer, 26.0, 65.0);
    }

    // ---------------- 看板 ----------------

    @Test
    @DisplayName("TC-19 看板数字与演示台账/库存一致")
    void summaryMatchesDemoData() {
        Map<String, Object> s = service.summary();
        assertEquals(3, s.get("granary_count"));
        assertEquals(4050.0, (Double) s.get("inventory_total"), 0.001);
        assertEquals(20, s.get("env_record_count"));
        assertEquals(1, s.get("warning_count"));
        assertEquals(2, s.get("env_alarm_count"));
        assertEquals(0, s.get("backup_count"));
        // PR #4：阈值随汇总下发，测试口径与 application.yml 的 26/65 完全一致
        assertEquals(26.0, (Double) s.get("temperature_max"), 0.001);
        assertEquals(65.0, (Double) s.get("humidity_max"), 0.001);
    }

    @Test
    @DisplayName("G-01 阈值随汇总下发，且真正影响告警统计（前端不写死 35/80）")
    void summaryCarriesThresholdsFromConfig() {
        DashboardService custom = new DashboardService(repository,
                new SnapshotBackupWriter(repository, backupDir.getAbsolutePath()), 30.0, 70.0);
        Map<String, Object> s = custom.summary();
        assertEquals(30.0, (Double) s.get("temperature_max"), 0.001);
        assertEquals(70.0, (Double) s.get("humidity_max"), 0.001);
        // 放宽到 30℃/70% 后演示数据全部不超限；默认 26/65 时有 2 条
        assertEquals(0, s.get("env_alarm_count"));
        assertEquals(2, service.summary().get("env_alarm_count"));
    }

    @Test
    @DisplayName("TC-23 库存预警只算 min_quantity>0 且 quantity<min_quantity 的行，等于阈值不算")
    void warningCountUsesThresholdBoundary() {
        // 演示数据：G-002 玉米 50 吨 < 阈值 100 吨，其余三行都高于阈值
        assertEquals(1, service.summary().get("warning_count"));

        DashboardRepository edge = new InMemoryDashboardRepository(new DemoDataStore()) {
            @Override
            public List<Map<String, Object>> inventoryRows() {
                List<Map<String, Object>> rows = new ArrayList<>();
                rows.add(inv("G-001", "稻谷", 100.0, 100.0)); // 恰好等于阈值 → 不预警
                rows.add(inv("G-001", "小麦", 99.0, 100.0));  // 低于阈值 → 预警
                rows.add(inv("G-002", "玉米", 0.0, 0.0));     // 没设阈值 → 不预警
                return rows;
            }
        };
        assertEquals(1, newService(edge, backupDir).summary().get("warning_count"));
    }

    private static Map<String, Object> inv(String code, String type, double qty, double min) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("granary_code", code);
        row.put("granary_name", "测试仓");
        row.put("grain_type", type);
        row.put("quantity", qty);
        row.put("min_quantity", min);
        row.put("updated_at", "2026-11-30 09:00:00");
        return row;
    }

    @Test
    @DisplayName("G-01 温湿度超限按阈值统计，阈值内不计")
    void envAlarmHonoursThreshold() {
        // demo_data.sql 基线：66.8 / 65.5 两条湿度超 65（26/65 阈值下共 2 条）
        assertEquals(2, repository.countEnvAlarms(26.0, 65.0));
        assertEquals(0, repository.countEnvAlarms(35.0, 80.0));
        assertEquals(20, repository.countEnvAlarms(20.0, 50.0));
    }

    @Test
    @DisplayName("温湿度趋势按时间正序，条数不超过 10")
    void envTrendIsAscending() {
        List<Map<String, Object>> trend = repository.recentEnvTrend(10);
        assertEquals(10, trend.size());
        assertTrue(String.valueOf(trend.get(0).get("recorded_at"))
                .compareTo(String.valueOf(trend.get(2).get("recorded_at"))) < 0);
        assertEquals(2, repository.recentEnvTrend(2).size());
    }

    // ---------------- CSV 导出（加分 G-02） ----------------

    @Test
    @DisplayName("TC-26 CSV 带 UTF-8 BOM、表头与 4 行库存")
    void exportCsvHasBomHeaderAndRows() {
        String csv = service.exportCsv();
        assertTrue(csv.startsWith("\uFEFF"), "Excel 打开中文不乱码依赖 BOM");
        String[] lines = csv.split("\n");
        assertEquals(5, lines.length);
        assertEquals("\uFEFF粮仓编号,粮仓名称,品种,当前库存(吨),预警阈值(吨),是否预警,更新时间", lines[0]);
        assertTrue(lines[1].startsWith("G-001,城东一号仓,稻谷,1200.0,500.0,否,"));
    }

    @Test
    @DisplayName("TC-23 CSV 的「是否预警」与阈值一致：50<100 标「是」")
    void exportCsvMarksWarning() {
        String csv = service.exportCsv();
        String corn = null;
        for (String line : csv.split("\n")) {
            if (line.contains("玉米")) corn = line;
        }
        assertTrue(corn != null && corn.contains(",是,"), "G-002 玉米 50 吨低于阈值 100 吨，应为「是」");
    }

    @Test
    @DisplayName("CSV 转义：粮仓名含逗号/引号时不串列")
    void exportCsvEscapesCommaAndQuote() {
        DashboardRepository tricky = new InMemoryDashboardRepository(new DemoDataStore()) {
            @Override
            public List<Map<String, Object>> inventoryRows() {
                List<Map<String, Object>> rows = new ArrayList<>();
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("granary_code", "G-009");
                row.put("granary_name", "城东,二号\"临时\"仓");
                row.put("grain_type", "稻谷");
                row.put("quantity", 10.0);
                row.put("min_quantity", 0.0);
                row.put("updated_at", "2026-11-30 09:00:00");
                rows.add(row);
                return rows;
            }
        };
        String line = newService(tricky, backupDir).exportCsv().split("\n")[1];
        assertTrue(line.contains("\"城东,二号\"\"临时\"\"仓\""), line);
    }

    // ---------------- 备份 ----------------

    @Test
    @DisplayName("TC-18 手动备份：文件真的落盘，日志记真实字节数")
    void backupWritesFileAndLog() throws Exception {
        Map<String, Object> operator = new LinkedHashMap<>();
        operator.put("id", 1);

        Map<String, Object> log = service.runBackup(operator);

        String path = String.valueOf(log.get("file_path"));
        assertTrue(path.matches(".*/grain_shield_snapshot_\\d{8}_\\d{6}_\\d{3}\\.txt"), path);
        File file = new File(backupDir, new File(path).getName());
        assertTrue(file.isFile(), "备份文件必须真的存在");
        assertEquals(file.length(), ((Number) log.get("size")).longValue());
        assertTrue(file.length() > 0);
        assertTrue(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).contains("库存总量"));
        assertEquals(1L, ((Number) log.get("operator_id")).longValue());
        assertEquals(1, service.listBackupLogs().size());
    }

    @Test
    @DisplayName("备份日志：没有当前用户时 operator_id 为空，但仍落库")
    void backupWithoutOperator() {
        Map<String, Object> log = service.runBackup(null);
        assertNull(log.get("operator_id"));
        assertTrue(((Number) log.get("size")).longValue() > 0);
    }

    @Test
    @DisplayName("备份日志最新在前，看板 backup_count 随之增加")
    void backupLogsAreNewestFirst() {
        service.runBackup(null);
        Map<String, Object> second = service.runBackup(null);
        List<Map<String, Object>> logs = service.listBackupLogs();
        assertEquals(2, logs.size());
        assertEquals(second.get("id"), logs.get(0).get("id"));
        assertEquals(2, service.summary().get("backup_count"));
    }

    @Test
    @DisplayName("连续两次备份不会覆盖同名文件")
    void backupFilesDoNotOverwrite() {
        Map<String, Object> first = service.runBackup(null);
        Map<String, Object> second = service.runBackup(null);
        assertFalse(first.get("file_path").equals(second.get("file_path")));
        assertEquals(2, backupDir.listFiles().length);
    }
}
