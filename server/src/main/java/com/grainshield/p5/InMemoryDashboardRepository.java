package com.grainshield.p5;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * P5 首页看板与备份 · 王润泽
 *
 * 默认仓储：内存演示数据。与 db/demo_data.sql（契约 v1.1）保持同口径：
 * 3 个粮仓（G-001 城东一号仓 / G-002 城东二号仓 / G-003 城西中心仓）、
 * 4 条库存（G-002 玉米 50 吨 < 阈值 100 吨，可直接演示库存预警）、
 * 3 条环境记录（其中 1 条 36.5℃ / 83%RH 超限）。
 *
 * 只有 grainshield.p5.storage=jdbc 时才换 MySQL 实现，业务代码不动。
 */
@Repository
@ConditionalOnProperty(name = "grainshield.p5.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryDashboardRepository implements DashboardRepository {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final List<Map<String, Object>> granaries = new ArrayList<>();
    private final List<Map<String, Object>> inventory = new ArrayList<>();
    private final List<Map<String, Object>> envData = new ArrayList<>();
    private final List<Map<String, Object>> backupLogs = new ArrayList<>();
    private final AtomicLong seqBackup = new AtomicLong(1);

    public InMemoryDashboardRepository() {
        granaries.add(row("granary_code", "G-001", "granary_name", "城东一号仓"));
        granaries.add(row("granary_code", "G-002", "granary_name", "城东二号仓"));
        granaries.add(row("granary_code", "G-003", "granary_name", "城西中心仓"));

        inventory.add(invRow("G-001", "城东一号仓", "稻谷", 1200.0, 500.0, "2026-11-30 09:00:00"));
        inventory.add(invRow("G-001", "城东一号仓", "小麦", 800.0, 300.0, "2026-11-30 09:00:00"));
        inventory.add(invRow("G-002", "城东二号仓", "玉米", 50.0, 100.0, "2026-11-30 09:00:00"));
        inventory.add(invRow("G-003", "城西中心仓", "稻谷", 2000.0, 800.0, "2026-11-30 09:00:00"));

        envData.add(envRow("2026-11-28 09:30:00", 22.5, 58.0));
        envData.add(envRow("2026-11-29 09:30:00", 23.1, 60.2));
        envData.add(envRow("2026-11-29 15:10:00", 36.5, 83.0));
    }

    @Override
    public int countGranaries() {
        return granaries.size();
    }

    @Override
    public double inventoryTotal() {
        double total = 0;
        for (Map<String, Object> r : inventory) total += num(r.get("quantity"));
        return total;
    }

    @Override
    public List<Map<String, Object>> inventoryRows() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : inventory) out.add(new LinkedHashMap<>(r));
        return out;
    }

    @Override
    public int countEnvRecords() {
        return envData.size();
    }

    @Override
    public List<Map<String, Object>> recentEnvTrend(int limit) {
        List<Map<String, Object>> out = new ArrayList<>();
        int from = Math.max(0, envData.size() - Math.max(0, limit));
        for (int i = from; i < envData.size(); i++) out.add(new LinkedHashMap<>(envData.get(i)));
        return out;
    }

    @Override
    public int countEnvAlarms(double temperatureMax, double humidityMax) {
        int n = 0;
        for (Map<String, Object> e : envData) {
            if (num(e.get("temperature")) > temperatureMax || num(e.get("humidity")) > humidityMax) n++;
        }
        return n;
    }

    @Override
    public int countBackups() {
        return backupLogs.size();
    }

    @Override
    public List<Map<String, Object>> listBackupLogs() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : backupLogs) out.add(new LinkedHashMap<>(r));
        return out;
    }

    @Override
    public Map<String, Object> insertBackupLog(String filePath, long size, Long operatorId) {
        Map<String, Object> log = row(
                "id", seqBackup.getAndIncrement(),
                "file_path", filePath,
                "size", size,
                "operator_id", operatorId,
                "created_at", LocalDateTime.now().format(FMT));
        backupLogs.add(0, log);
        return new LinkedHashMap<>(log);
    }

    private static Map<String, Object> invRow(String code, String name, String type,
                                              double qty, double min, String updatedAt) {
        return row("granary_code", code, "granary_name", name, "grain_type", type,
                "quantity", qty, "min_quantity", min, "updated_at", updatedAt);
    }

    private static Map<String, Object> envRow(String recordedAt, double temperature, double humidity) {
        return row("recorded_at", recordedAt, "temperature", temperature, "humidity", humidity);
    }

    private static Map<String, Object> row(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }

    private static double num(Object v) {
        if (v == null) return 0;
        if (v instanceof Number) return ((Number) v).doubleValue();
        return Double.parseDouble(String.valueOf(v));
    }
}
