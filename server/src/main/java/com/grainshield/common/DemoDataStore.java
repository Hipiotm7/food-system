package com.grainshield.common;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * P6 公共件（整合人陈硕维护）：内存模式的统一数据仓。
 *
 * 【为什么要有这个类】整合前每个功能包的内存实现各持一份数据：
 *   P2 用 MockStore（粮仓名「城东粮仓」、阈值 200/200/100/500），
 *   P3 自带 3 个粮仓 + 4 条库存，P4 自带 20 条环境数据，
 *   P5 又是一套（粮仓名「城东一号仓」、阈值 500/300/100/800、环境只有 3 条）。
 * 结果是默认 memory 模式下「建了粮仓别的包看不见、入了库看板不动」，
 * 全链路演示数字断裂。本类把四份数据合成一份，作为唯一内存数据源：
 *   - 基线严格对齐 db/demo_data.sql（jdbc 模式导入的也是它，两种模式同一口径）；
 *   - 粮仓名、库存阈值、环境条数与看板/CSV/预警全部联动；
 *   - 所有写操作 synchronized，读操作返回防御性拷贝，并发下不串数据。
 *
 * 各功能包的 InMemoryXxxRepository 只是本类的薄委托（接口不变），
 * storage=jdbc 时各包自动换 Jdbc 实现直接连库，本类不再参与，业务代码零改动。
 *
 * 字段名 = db/schema.sql 列名 = openapi.yaml 字段（契约铁律：全链路 snake_case）。
 */
@Component
public class DemoDataStore {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** P2 粮仓台账：id / granary_code / name / address / capacity / keeper_id / created_at */
    private final List<Map<String, Object>> granaries = new ArrayList<Map<String, Object>>();
    /** P2 品种基础资料：id / grain_type_name / created_at */
    private final List<Map<String, Object>> grainTypes = new ArrayList<Map<String, Object>>();
    /** P3 库存：key = granaryId|grainType，行含 id / granary_id / grain_type / quantity / min_quantity / updated_at */
    private final Map<String, Map<String, Object>> inventory = new LinkedHashMap<String, Map<String, Object>>();
    private final List<Map<String, Object>> inboundOrders = new ArrayList<Map<String, Object>>();
    private final List<Map<String, Object>> outboundOrders = new ArrayList<Map<String, Object>>();
    /** P4 环境数据：id / granary_id / temperature / humidity / pest_level / recorded_at(字符串) */
    private final List<Map<String, Object>> envData = new ArrayList<Map<String, Object>>();
    /** P5 备份日志：id / file_path / size / operator_id / created_at */
    private final List<Map<String, Object>> backupLogs = new ArrayList<Map<String, Object>>();

    // 序列号与 db/demo_data.sql 对齐：AUTO_INCREMENT 在基线之后接着编号
    // （jdbc 模式导入 demo 数据后，第 4 个粮仓 id=4；memory 模式保持一致）
    private long seqGranary = 3;      // 基线 id 1-3 → 新仓从 4 起
    private long seqGrainType = 3;    // 基线 id 1-3 → 新品种从 4 起
    private long seqInbound = 3;      // 基线 id 1-3 → 新单从 4 起
    private long seqOutbound = 1;     // 基线 id 1   → 新单从 2 起
    private long seqEnv = 20;         // 基线 id 1-20（隐式）→ 新记录从 21 起
    private long seqBackup = 1;

    public DemoDataStore() {
        seedDemoData();
    }

    /** 基线数据与 db/demo_data.sql 逐行对齐（编号 / 名称 / 数量 / 阈值 / 时间） */
    private void seedDemoData() {
        granaries.add(row("id", 1L, "granary_code", "G-001", "name", "城东一号仓",
                "address", "城东粮库 A 区", "capacity", new BigDecimal("5000.00"), "keeper_id", 2L,
                "created_at", "2026-11-30 09:00:00"));
        granaries.add(row("id", 2L, "granary_code", "G-002", "name", "城东二号仓",
                "address", "城东粮库 B 区", "capacity", new BigDecimal("3000.00"), "keeper_id", 2L,
                "created_at", "2026-11-30 09:00:00"));
        granaries.add(row("id", 3L, "granary_code", "G-003", "name", "城西中心仓",
                "address", "城西粮库 1 号", "capacity", new BigDecimal("8000.00"), "keeper_id", 3L,
                "created_at", "2026-11-30 09:00:00"));

        grainTypes.add(row("id", 1L, "grain_type_name", "稻谷", "created_at", "2026-11-30 09:00:00"));
        grainTypes.add(row("id", 2L, "grain_type_name", "小麦", "created_at", "2026-11-30 09:00:00"));
        grainTypes.add(row("id", 3L, "grain_type_name", "玉米", "created_at", "2026-11-30 09:00:00"));

        addStock(1L, "稻谷", "1200.00", "500.00");
        addStock(1L, "小麦", "800.00", "300.00");
        addStock(2L, "玉米", "50.00", "100.00");   // 低于阈值，演示库存预警
        addStock(3L, "稻谷", "2000.00", "800.00");

        // 单据基线：与 demo_data.sql 的 IN-20261130001..003 / OUT-20261130001 一致
        inboundOrders.add(row("id", 1L, "order_no", "IN-20261130001", "granary_id", 1L,
                "grain_type", "稻谷", "quantity", new BigDecimal("1200.00"),
                "operator_id", 2L, "created_at", "2026-11-30 09:00:00"));
        inboundOrders.add(row("id", 2L, "order_no", "IN-20261130002", "granary_id", 1L,
                "grain_type", "小麦", "quantity", new BigDecimal("800.00"),
                "operator_id", 2L, "created_at", "2026-11-30 09:30:00"));
        inboundOrders.add(row("id", 3L, "order_no", "IN-20261130003", "granary_id", 3L,
                "grain_type", "稻谷", "quantity", new BigDecimal("2000.00"),
                "operator_id", 3L, "created_at", "2026-11-30 10:00:00"));
        outboundOrders.add(row("id", 1L, "order_no", "OUT-20261130001", "granary_id", 2L,
                "grain_type", "玉米", "quantity", new BigDecimal("200.00"),
                "operator_id", 2L, "created_at", "2026-11-30 11:00:00"));

        // 环境数据 20 条：与 demo_data.sql INSERT INTO env_data 逐行一致
        seedEnv(1L, "18.5", "62.0", "none", "2026-11-24 09:00:00");
        seedEnv(1L, "19.1", "63.5", "none", "2026-11-25 09:00:00");
        seedEnv(1L, "20.3", "65.0", "low", "2026-11-26 09:00:00");
        seedEnv(1L, "19.8", "64.2", "none", "2026-11-27 09:00:00");
        seedEnv(1L, "21.0", "66.8", "low", "2026-11-28 09:00:00");   // 湿度 66.8 > 65，演示超限告警
        seedEnv(1L, "20.5", "65.5", "none", "2026-11-29 09:00:00");
        seedEnv(1L, "19.6", "63.9", "none", "2026-11-30 09:00:00");
        seedEnv(2L, "17.8", "60.5", "none", "2026-11-24 09:00:00");
        seedEnv(2L, "18.2", "61.0", "none", "2026-11-25 09:00:00");
        seedEnv(2L, "18.9", "62.3", "none", "2026-11-26 09:00:00");
        seedEnv(2L, "19.4", "63.1", "low", "2026-11-27 09:00:00");
        seedEnv(2L, "20.1", "64.0", "none", "2026-11-28 09:00:00");
        seedEnv(2L, "19.7", "62.8", "none", "2026-11-29 09:00:00");
        seedEnv(2L, "18.6", "61.4", "none", "2026-11-30 09:00:00");
        seedEnv(3L, "16.9", "58.0", "none", "2026-11-26 09:00:00");
        seedEnv(3L, "17.5", "59.2", "none", "2026-11-27 09:00:00");
        seedEnv(3L, "18.1", "60.8", "none", "2026-11-28 09:00:00");
        seedEnv(3L, "17.8", "60.1", "medium", "2026-11-29 09:00:00");
        seedEnv(3L, "18.4", "61.5", "low", "2026-11-30 09:00:00");
        seedEnv(3L, "17.2", "59.6", "none", "2026-11-30 14:00:00");
    }

    private void addStock(long granaryId, String grainType, String quantity, String minQuantity) {
        inventory.put(inventoryKey(granaryId, grainType), row(
                "id", (long) (inventory.size() + 1),
                "granary_id", granaryId,
                "grain_type", grainType,
                "quantity", new BigDecimal(quantity),
                "min_quantity", new BigDecimal(minQuantity),
                "updated_at", "2026-11-30 09:00:00"));
    }

    private void seedEnv(long granaryId, String temp, String humidity, String pestLevel, String time) {
        envData.add(row("id", seqEnv++, "granary_id", granaryId,
                "temperature", new BigDecimal(temp), "humidity", new BigDecimal(humidity),
                "pest_level", pestLevel, "recorded_at", time));
    }

    // ==================== P2 粮仓台账 / 品种 ====================

    public synchronized List<Map<String, Object>> listGranaries(String keyword) {
        String kw = keyword == null ? "" : keyword.trim();
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> g : granaries) {
            if (kw.isEmpty() || str(g.get("name")).contains(kw) || str(g.get("granary_code")).contains(kw)) {
                out.add(copy(g));
            }
        }
        return out;
    }

    public synchronized Map<String, Object> findGranary(long id) {
        return copy(findById(granaries, id));
    }

    public synchronized boolean granaryExists(long id) {
        return findById(granaries, id) != null;
    }

    /** 编号唯一校验；excludeId 非空时排除自身（更新场景） */
    public synchronized boolean granaryCodeExists(String granaryCode, Long excludeId) {
        for (Map<String, Object> g : granaries) {
            if (str(g.get("granary_code")).equals(granaryCode)
                    && (excludeId == null || longOf(g.get("id")) != excludeId)) {
                return true;
            }
        }
        return false;
    }

    /** F-03 删除保护：该仓存在库存记录（含数量为 0 的历史行）则禁止删除 */
    public synchronized boolean hasInventory(long granaryId) {
        for (Map<String, Object> v : inventory.values()) {
            if (longOf(v.get("granary_id")) == granaryId) {
                return true;
            }
        }
        return false;
    }

    public synchronized Map<String, Object> insertGranary(String granaryCode, String name,
                                                          String address, BigDecimal capacity, Long keeperId) {
        Map<String, Object> g = row("id", ++seqGranary,
                "granary_code", granaryCode, "name", name,
                "address", address == null ? "" : address,
                "capacity", capacity,
                "keeper_id", keeperId == null ? 0L : keeperId,
                "created_at", now());
        granaries.add(g);
        return copy(g);
    }

    /** 白名单字段替换；调用方（Service）已完成校验 */
    public synchronized Map<String, Object> updateGranary(long id, Map<String, Object> patch) {
        Map<String, Object> g = findById(granaries, id);
        if (g == null) {
            throw new BizException("粮仓不存在");
        }
        for (String key : new String[]{"granary_code", "name", "address", "capacity", "keeper_id"}) {
            if (patch.containsKey(key)) {
                g.put(key, patch.get(key));
            }
        }
        return copy(g);
    }

    public synchronized void deleteGranary(long id) {
        Map<String, Object> g = findById(granaries, id);
        if (g == null) {
            throw new BizException("粮仓不存在");
        }
        granaries.remove(g);
    }

    public synchronized List<Map<String, Object>> listGrainTypes() {
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> t : grainTypes) {
            out.add(copy(t));
        }
        return out;
    }

    public synchronized boolean grainTypeNameExists(String grainTypeName, Long excludeId) {
        for (Map<String, Object> t : grainTypes) {
            if (str(t.get("grain_type_name")).equals(grainTypeName)
                    && (excludeId == null || longOf(t.get("id")) != excludeId)) {
                return true;
            }
        }
        return false;
    }

    public synchronized Map<String, Object> insertGrainType(String grainTypeName) {
        Map<String, Object> t = row("id", ++seqGrainType, "grain_type_name", grainTypeName,
                "created_at", now());
        grainTypes.add(t);
        return copy(t);
    }

    public synchronized Map<String, Object> updateGrainType(long id, String grainTypeName) {
        Map<String, Object> t = findById(grainTypes, id);
        if (t == null) {
            throw new BizException("品种不存在");
        }
        t.put("grain_type_name", grainTypeName);
        return copy(t);
    }

    // ==================== P3 出入库 / 库存 / 预警 ====================

    public synchronized Map<String, Object> findInbound(long id) {
        return copy(findById(inboundOrders, id));
    }

    public synchronized Map<String, Object> findOutbound(long id) {
        return copy(findById(outboundOrders, id));
    }

    /** 单据查询：granary_id / grain_type / start_date / end_date（yyyy-MM-dd），最新在前 */
    public synchronized List<Map<String, Object>> listOrders(String table, Map<String, Object> q) {
        List<Map<String, Object>> src = "outbound_order".equals(table) ? outboundOrders : inboundOrders;
        String gid = str(q == null ? null : q.get("granary_id"));
        String type = str(q == null ? null : q.get("grain_type"));
        String start = str(q == null ? null : q.get("start_date"));
        String end = str(q == null ? null : q.get("end_date"));
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> o : src) {
            if (!gid.isEmpty() && !str(o.get("granary_id")).equals(gid)) {
                continue;
            }
            if (!type.isEmpty() && !str(o.get("grain_type")).equals(type)) {
                continue;
            }
            String created = str(o.get("created_at"));
            if (!start.isEmpty() && created.compareTo(start + " 00:00:00") < 0) {
                continue;
            }
            if (!end.isEmpty() && created.compareTo(end + " 23:59:59") > 0) {
                continue;
            }
            out.add(copy(o));
        }
        Collections.reverse(out);
        return out;
    }

    public synchronized List<Map<String, Object>> listInventory() {
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> v : inventory.values()) {
            out.add(copy(v));
        }
        return out;
    }

    public synchronized List<Map<String, Object>> listInventoryByGranary(long granaryId) {
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> v : inventory.values()) {
            if (longOf(v.get("granary_id")) == granaryId) {
                out.add(copy(v));
            }
        }
        return out;
    }

    public synchronized Map<String, Object> findInventoryRow(long granaryId, String grainType) {
        return copy(inventory.get(inventoryKey(granaryId, grainType)));
    }

    public synchronized Map<String, Object> commitInbound(String orderNo, long granaryId, String grainType,
                                                           BigDecimal quantity, long operatorId) {
        Map<String, Object> inv = ensureInventory(granaryId, grainType);
        inv.put("quantity", dec(inv.get("quantity")).add(quantity));
        inv.put("updated_at", now());
        Map<String, Object> order = row("id", ++seqInbound, "order_no", orderNo,
                "granary_id", granaryId, "grain_type", grainType, "quantity", quantity,
                "operator_id", operatorId, "created_at", now());
        inboundOrders.add(order);
        return copy(order);
    }

    public synchronized Map<String, Object> commitOutbound(String orderNo, long granaryId, String grainType,
                                                            BigDecimal quantity, long operatorId) {
        Map<String, Object> inv = ensureInventory(granaryId, grainType);
        BigDecimal current = dec(inv.get("quantity"));
        if (current.compareTo(quantity) < 0) {
            throw new BizException("库存不足：当前 " + strip(current) + " 吨，本次出库 " + strip(quantity) + " 吨");
        }
        inv.put("quantity", current.subtract(quantity));
        inv.put("updated_at", now());
        Map<String, Object> order = row("id", ++seqOutbound, "order_no", orderNo,
                "granary_id", granaryId, "grain_type", grainType, "quantity", quantity,
                "operator_id", operatorId, "created_at", now());
        outboundOrders.add(order);
        return copy(order);
    }

    public synchronized Map<String, Object> commitThreshold(long granaryId, String grainType, BigDecimal minQuantity) {
        Map<String, Object> inv = ensureInventory(granaryId, grainType);
        inv.put("min_quantity", minQuantity);
        inv.put("updated_at", now());
        return copy(inv);
    }

    /** 库存预警：动态计算 quantity < min_quantity 的行；补货达到阈值自动解除 */
    public synchronized List<Map<String, Object>> listWarnings() {
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> v : inventory.values()) {
            BigDecimal qty = dec(v.get("quantity"));
            BigDecimal min = dec(v.get("min_quantity"));
            if (min.signum() > 0 && qty.compareTo(min) < 0) {
                long gid = longOf(v.get("granary_id"));
                Map<String, Object> g = findById(granaries, gid);
                out.add(row(
                        "granary_id", gid,
                        "granary_code", g == null ? "-" : g.get("granary_code"),
                        "granary_name", g == null ? "未知粮仓" : g.get("name"),
                        "grain_type", v.get("grain_type"),
                        "quantity", qty, "min_quantity", min,
                        "shortage", min.subtract(qty).setScale(2, RoundingMode.HALF_UP),
                        "warning_type", "库存低于阈值"));
            }
        }
        return out;
    }

    // ==================== P4 环境数据 / 超限告警 ====================

    public synchronized boolean envExists(long granaryId, LocalDateTime recordedAt) {
        String time = recordedAt.format(FMT);
        for (Map<String, Object> e : envData) {
            if (longOf(e.get("granary_id")) == granaryId && str(e.get("recorded_at")).equals(time)) {
                return true;
            }
        }
        return false;
    }

    public synchronized long insertEnv(long granaryId, BigDecimal temperature, BigDecimal humidity,
                                       String pestLevel, LocalDateTime recordedAt) {
        Map<String, Object> e = row("id", ++seqEnv, "granary_id", granaryId,
                "temperature", temperature, "humidity", humidity,
                "pest_level", pestLevel, "recorded_at", recordedAt.format(FMT));
        envData.add(e);
        return seqEnv;
    }

    public synchronized Map<String, Object> findEnv(long id) {
        return copy(findById(envData, id));
    }

    /** 按粮仓 + 日期区间查询（start 含、endExclusive 不含），最新在前 */
    public synchronized List<Map<String, Object>> queryEnv(Long granaryId, LocalDateTime start, LocalDateTime endExclusive) {
        String startStr = start == null ? null : start.format(FMT);
        String endStr = endExclusive == null ? null : endExclusive.format(FMT);
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> e : envData) {
            if (granaryId != null && longOf(e.get("granary_id")) != granaryId) {
                continue;
            }
            String time = str(e.get("recorded_at"));
            if (startStr != null && time.compareTo(startStr) < 0) {
                continue;
            }
            if (endStr != null && time.compareTo(endStr) >= 0) {
                continue;
            }
            out.add(copy(e));
        }
        sortEnvNewestFirst(out);
        return out;
    }

    /** 温湿度超限（严格大于），最新在前 */
    public synchronized List<Map<String, Object>> alarmEnv(double temperatureMax, double humidityMax) {
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> e : envData) {
            if (num(e.get("temperature")) > temperatureMax || num(e.get("humidity")) > humidityMax) {
                out.add(copy(e));
            }
        }
        sortEnvNewestFirst(out);
        return out;
    }

    private static void sortEnvNewestFirst(List<Map<String, Object>> rows) {
        Collections.sort(rows, new java.util.Comparator<Map<String, Object>>() {
            @Override
            public int compare(Map<String, Object> a, Map<String, Object> b) {
                int c = str(b.get("recorded_at")).compareTo(str(a.get("recorded_at")));
                return c != 0 ? c : Long.compare(longOf(b.get("id")), longOf(a.get("id")));
            }
        });
    }

    // ==================== P5 看板 / 备份 ====================

    public synchronized int countGranaries() {
        return granaries.size();
    }

    public synchronized double inventoryTotal() {
        double total = 0;
        for (Map<String, Object> v : inventory.values()) {
            total += num(v.get("quantity"));
        }
        return total;
    }

    /** 看板 / CSV 用库存明细：granary_code / granary_name / grain_type / quantity / min_quantity / updated_at */
    public synchronized List<Map<String, Object>> inventoryViewRows() {
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> v : inventory.values()) {
            Map<String, Object> g = findById(granaries, longOf(v.get("granary_id")));
            out.add(row(
                    "granary_code", g == null ? "-" : g.get("granary_code"),
                    "granary_name", g == null ? "未知粮仓" : g.get("name"),
                    "grain_type", v.get("grain_type"),
                    "quantity", num(v.get("quantity")),
                    "min_quantity", num(v.get("min_quantity")),
                    "updated_at", v.get("updated_at")));
        }
        return out;
    }

    public synchronized int countEnvRecords() {
        return envData.size();
    }

    /** 最近 limit 条温湿度，按时间正序返回（趋势图从左到右） */
    public synchronized List<Map<String, Object>> recentEnvTrend(int limit) {
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        int from = Math.max(0, envData.size() - Math.max(0, limit));
        for (int i = from; i < envData.size(); i++) {
            Map<String, Object> e = envData.get(i);
            out.add(row("recorded_at", e.get("recorded_at"),
                    "temperature", num(e.get("temperature")), "humidity", num(e.get("humidity"))));
        }
        return out;
    }

    public synchronized int countEnvAlarms(double temperatureMax, double humidityMax) {
        return alarmEnv(temperatureMax, humidityMax).size();
    }

    public synchronized int countBackups() {
        return backupLogs.size();
    }

    public synchronized List<Map<String, Object>> listBackupLogs() {
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> log : backupLogs) {
            out.add(copy(log));
        }
        return out;
    }

    public synchronized Map<String, Object> insertBackupLog(String filePath, long size, Long operatorId) {
        Map<String, Object> log = row("id", seqBackup++, "file_path", filePath, "size", size,
                "operator_id", operatorId, "created_at", now());
        backupLogs.add(0, log);
        return copy(log);
    }

    // ==================== 内部工具 ====================

    private Map<String, Object> ensureInventory(long granaryId, String grainType) {
        String key = inventoryKey(granaryId, grainType);
        Map<String, Object> inv = inventory.get(key);
        if (inv == null) {
            inv = row("id", (long) (inventory.size() + 1),
                    "granary_id", granaryId, "grain_type", grainType,
                    "quantity", BigDecimal.ZERO, "min_quantity", BigDecimal.ZERO,
                    "updated_at", now());
            inventory.put(key, inv);
        }
        return inv;
    }

    private static String inventoryKey(long granaryId, String grainType) {
        return granaryId + "|" + grainType;
    }

    private static Map<String, Object> findById(List<Map<String, Object>> list, long id) {
        for (Map<String, Object> item : list) {
            if (longOf(item.get("id")) == id) {
                return item;
            }
        }
        return null;
    }

    private static String now() {
        return LocalDateTime.now().format(FMT);
    }

    private static Map<String, Object> row(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            map.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return map;
    }

    private static Map<String, Object> copy(Map<String, Object> src) {
        return src == null ? null : new LinkedHashMap<String, Object>(src);
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v).trim();
    }

    private static long longOf(Object v) {
        if (v == null) return 0L;
        if (v instanceof Number) return ((Number) v).longValue();
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static double num(Object v) {
        return dec(v).doubleValue();
    }

    private static BigDecimal dec(Object v) {
        if (v == null) return BigDecimal.ZERO;
        if (v instanceof BigDecimal) return (BigDecimal) v;
        if (v instanceof Number) return BigDecimal.valueOf(((Number) v).doubleValue());
        String s = String.valueOf(v).trim();
        if (s.isEmpty()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(s);
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    private static String strip(BigDecimal v) {
        return v.stripTrailingZeros().toPlainString();
    }
}
