package com.grainshield.p5;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * P5 首页看板 / 统计报表导出 CSV（加分 G-02）/ 手动备份 · 王润泽
 *
 * 分层：Controller 只管 HTTP，Service 管业务规则，Repository 管取数，Writer 管落盘。
 * 业务规则集中在这里，答辩时能指着讲：
 *   1) 看板 7 个数字与台账/库存/环境/备份四张表一一对应，不写死、不缓存；
 *   2) CSV 导出带 UTF-8 BOM（Excel 打开中文不乱码）且做转义（粮仓名里有逗号也不串列）；
 *   3) 备份先落盘、再按真实字节数写 backup_log，失败就不写日志。
 */
@Service
public class DashboardService {

    /** 趋势图取最近多少条环境记录 */
    private static final int TREND_LIMIT = 10;

    private final DashboardRepository repository;
    private final BackupWriter backupWriter;
    private final double temperatureMax;
    private final double humidityMax;

    public DashboardService(DashboardRepository repository,
                            BackupWriter backupWriter,
                            @Value("${grainshield.temperature-max:26.0}") double temperatureMax,
                            @Value("${grainshield.humidity-max:65.0}") double humidityMax) {
        this.repository = repository;
        this.backupWriter = backupWriter;
        this.temperatureMax = temperatureMax;
        this.humidityMax = humidityMax;
    }

    /** 首页汇总：字段名严格按 openapi.yaml 的 DashboardSummary */
    public Map<String, Object> summary() {
        List<Map<String, Object>> inventory = repository.inventoryRows();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("granary_count", repository.countGranaries());
        data.put("inventory_total", round2(repository.inventoryTotal()));
        data.put("env_record_count", repository.countEnvRecords());
        data.put("env_trend", repository.recentEnvTrend(TREND_LIMIT));
        data.put("backup_count", repository.countBackups());
        data.put("warning_count", countWarnings(inventory));
        // 加分功能 G-01 的看板卡片数据；契约 v1.1 之前漏登记，已在 openapi.yaml 补上
        data.put("env_alarm_count", repository.countEnvAlarms(temperatureMax, humidityMax));
        // PR #4（王润泽）：阈值随汇总一起下发，前端趋势表的「超限/正常」必须与后端告警口径同源，
        // 不能在 Dashboard.vue 里再写死一套数字（曾写死 35/80，配置改成 26/65 后页面自相矛盾）
        data.put("temperature_max", temperatureMax);
        data.put("humidity_max", humidityMax);
        return data;
    }

    /** 加分功能 G-02：统计报表导出 CSV */
    public String exportCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF'); // BOM，Excel 打开中文不乱码
        sb.append("粮仓编号,粮仓名称,品种,当前库存(吨),预警阈值(吨),是否预警,更新时间\n");
        for (Map<String, Object> row : repository.inventoryRows()) {
            double qty = num(row.get("quantity"));
            double min = num(row.get("min_quantity"));
            sb.append(csv(row.get("granary_code"))).append(',')
              .append(csv(row.get("granary_name"))).append(',')
              .append(csv(row.get("grain_type"))).append(',')
              .append(qty).append(',')
              .append(min).append(',')
              .append(min > 0 && qty < min ? "是" : "否").append(',')
              .append(csv(row.get("updated_at"))).append('\n');
        }
        return sb.toString();
    }

    /** 手动备份：落盘 → 按真实字节数写日志；任何一步失败都抛异常，不留半条日志 */
    public Map<String, Object> runBackup(Map<String, Object> operator) {
        Long operatorId = operatorId(operator);
        BackupArtifact artifact = backupWriter.write();
        return repository.insertBackupLog(artifact.getLogPath(), artifact.getSize(), operatorId);
    }

    public List<Map<String, Object>> listBackupLogs() {
        return new ArrayList<>(repository.listBackupLogs());
    }

    // ---------------- 小工具 ----------------

    private Long operatorId(Map<String, Object> operator) {
        if (operator == null) return null;
        Object id = operator.get("id");
        if (id instanceof Number) return ((Number) id).longValue();
        if (id == null) return null;
        try {
            return Long.parseLong(String.valueOf(id));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    /** 库存预警判定：阈值 > 0 且当前库存 < 阈值；恰好等于阈值不预警（TC-23 的边界） */
    private static int countWarnings(List<Map<String, Object>> rows) {
        int n = 0;
        for (Map<String, Object> row : rows) {
            double qty = num(row.get("quantity"));
            double min = num(row.get("min_quantity"));
            if (min > 0 && qty < min) n++;
        }
        return n;
    }

    private static double num(Object v) {
        if (v == null) return 0;
        if (v instanceof Number) return ((Number) v).doubleValue();
        try {
            return Double.parseDouble(String.valueOf(v));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** CSV 转义：含逗号 / 引号 / 换行的字段整体加引号，内部引号翻倍 */
    private static String csv(Object v) {
        if (v == null) return "";
        String s = String.valueOf(v);
        if (s.indexOf(',') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0) {
            return '"' + s.replace("\"", "\"\"") + '"';
        }
        return s;
    }
}
