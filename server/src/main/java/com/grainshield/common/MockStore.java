package com.grainshield.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * P6 工程底座：内存态数据仓，让骨架不连 MySQL 也能跑通全链路。
 *
 * 【重要】这只是"可演示的占位实现"，不是最终代码。
 * 每位功能包负责人接手时，把对应 Controller 里 store.xxx() 换成
 * 自己的 Service + Mapper + MySQL，并把 db/schema.sql 的表建起来。
 * 页面和 openapi.yaml 契约不用改 —— 这就是契约先行的意义。
 *
 * 已在内存里预置演示数据：3 仓 / 3 品种 / 4 条库存（含 1 条低库存预警）/
 * 若干环境数据（含 1 条温湿度超限告警），启动即可采证。
 */
@Component
public class MockStore {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Value("${grainshield.temperature-max:35.0}")
    private double temperatureMax;
    @Value("${grainshield.humidity-max:80.0}")
    private double humidityMax;

    private final Map<String, Map<String, Object>> tokens = new ConcurrentHashMap<>();
    private final List<Map<String, Object>> users = new ArrayList<>();
    private final List<Map<String, Object>> roles = new ArrayList<>();
    private final List<Map<String, Object>> granaries = new ArrayList<>();
    private final List<Map<String, Object>> grainTypes = new ArrayList<>();
    private final List<Map<String, Object>> inboundOrders = new ArrayList<>();
    private final List<Map<String, Object>> outboundOrders = new ArrayList<>();
    private final List<Map<String, Object>> envData = new ArrayList<>();
    private final List<Map<String, Object>> envAlarms = new ArrayList<>();
    private final List<Map<String, Object>> backupLogs = new ArrayList<>();
    /** key = granaryId + "|" + grainType */
    private final Map<String, Map<String, Object>> inventory = new LinkedHashMap<>();

    private final AtomicInteger seqUser = new AtomicInteger(10);
    private final AtomicInteger seqGranary = new AtomicInteger(10);
    private final AtomicInteger seqGrainType = new AtomicInteger(10);
    private final AtomicInteger seqInbound = new AtomicInteger(100);
    private final AtomicInteger seqOutbound = new AtomicInteger(100);
    private final AtomicInteger seqEnv = new AtomicInteger(100);
    private final AtomicInteger seqBackup = new AtomicInteger(1);

    public MockStore() {
        initDemoData();
    }

    // ---------------- 工具 ----------------
    private static Map<String, Object> m(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            map.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return map;
    }

    private static String now() { return LocalDateTime.now().format(FMT); }

    private static double num(Object v) {
        if (v == null) return 0;
        if (v instanceof Number) return ((Number) v).doubleValue();
        return Double.parseDouble(String.valueOf(v));
    }

    private static int integer(Object v) {
        if (v == null) return 0;
        if (v instanceof Number) return ((Number) v).intValue();
        return Integer.parseInt(String.valueOf(v));
    }

    private static String str(Object v) { return v == null ? "" : String.valueOf(v); }

    private static Map<String, Object> copy(Map<String, Object> src) {
        return new LinkedHashMap<>(src);
    }

    private Map<String, Object> findById(List<Map<String, Object>> list, int id) {
        for (Map<String, Object> item : list) {
            if (integer(item.get("id")) == id) return item;
        }
        return null;
    }

    private String invKey(Object granaryId, Object grainType) {
        return integer(granaryId) + "|" + str(grainType);
    }

    private Map<String, Object> ensureInventory(Object granaryId, Object grainType) {
        String key = invKey(granaryId, grainType);
        return inventory.computeIfAbsent(key, k -> m(
                "id", inventory.size() + 1,
                "granary_id", integer(granaryId),
                "grain_type", str(grainType),
                "quantity", 0.0,
                "min_quantity", 0.0,
                "updated_at", now()));
    }

    private Map<String, Object> granaryName(int granaryId) {
        Map<String, Object> g = findById(granaries, granaryId);
        return g == null ? m("granary_code", "-", "granary_name", "未知粮仓") : g;
    }

    private void initDemoData() {
        roles.add(m("role_id", 1, "role_code", "admin", "role_name", "管理员"));
        roles.add(m("role_id", 2, "role_code", "keeper", "role_name", "仓管员"));

        users.add(m("id", 1, "username", "admin", "password", "123456",
                "real_name", "高兴", "role_code", "admin", "status", 1));
        users.add(m("id", 2, "username", "keeper", "password", "123456",
                "real_name", "陈硕", "role_code", "keeper", "status", 1));
        users.add(m("id", 3, "username", "keeper2", "password", "123456",
                "real_name", "阮宇翔", "role_code", "keeper", "status", 1));

        granaries.add(m("id", 1, "granary_code", "G-001", "name", "城东粮仓",
                "address", "城东镇粮站路 12 号", "capacity", 5000.0, "keeper_id", 2));
        granaries.add(m("id", 2, "granary_code", "G-002", "name", "城西粮仓",
                "address", "城西镇丰收路 8 号", "capacity", 3000.0, "keeper_id", 2));
        granaries.add(m("id", 3, "granary_code", "G-003", "name", "北郊粮仓",
                "address", "北郊乡仓前村", "capacity", 8000.0, "keeper_id", 3));

        grainTypes.add(m("id", 1, "grain_type_name", "稻谷"));
        grainTypes.add(m("id", 2, "grain_type_name", "小麦"));
        grainTypes.add(m("id", 3, "grain_type_name", "玉米"));

        addStockRow(1, "稻谷", 1200.0, 200.0);
        addStockRow(1, "小麦", 800.0, 200.0);
        addStockRow(2, "玉米", 50.0, 100.0);   // 故意低于阈值，用于演示库存预警
        addStockRow(3, "稻谷", 2000.0, 500.0);

        envData.add(m("id", 1, "granary_id", 1, "temperature", 22.5, "humidity", 58.0,
                "pest_level", "none", "recorded_at", "2026-11-28 09:30:00"));
        envData.add(m("id", 2, "granary_id", 1, "temperature", 23.1, "humidity", 60.2,
                "pest_level", "low", "recorded_at", "2026-11-29 09:30:00"));
        envData.add(m("id", 3, "granary_id", 2, "temperature", 36.5, "humidity", 83.0,
                "pest_level", "medium", "recorded_at", "2026-11-29 15:10:00"));
        envAlarms.add(m("id", 1, "granary_id", 2, "temperature", 36.5, "humidity", 83.0,
                "reason", "温度、湿度均超限", "recorded_at", "2026-11-29 15:10:00"));
    }

    private void addStockRow(int granaryId, String grainType, double qty, double min) {
        inventory.put(invKey(granaryId, grainType), m(
                "id", inventory.size() + 1,
                "granary_id", granaryId,
                "grain_type", grainType,
                "quantity", qty,
                "min_quantity", min,
                "updated_at", now()));
    }

    // ---------------- P1 登录与权限 · 陈硕 ----------------
    public Map<String, Object> userByToken(String token) {
        return token == null ? null : tokens.get(token);
    }

    public Map<String, Object> login(String username, String password) {
        for (Map<String, Object> u : users) {
            if (str(u.get("username")).equals(username)
                    && str(u.get("password")).equals(password)
                    && integer(u.get("status")) == 1) {
                String token = "gs-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
                Map<String, Object> safe = copy(u);
                safe.remove("password");
                tokens.put(token, safe);
                return m("token", token, "user", safe);
            }
        }
        throw new BizException("用户名或密码错误，或账号已停用");
    }

    public void logout(String token) { if (token != null) tokens.remove(token); }

    public List<Map<String, Object>> listUsers() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> u : users) {
            Map<String, Object> safe = copy(u);
            safe.remove("password");
            out.add(safe);
        }
        return out;
    }

    public Map<String, Object> createUser(Map<String, Object> body) {
        String username = str(body.get("username"));
        for (Map<String, Object> u : users) {
            if (str(u.get("username")).equals(username)) throw new BizException("用户名已存在");
        }
        Map<String, Object> u = m("id", seqUser.incrementAndGet(),
                "username", username,
                "password", body.getOrDefault("password", "123456"),
                "real_name", body.getOrDefault("real_name", username),
                "role_code", body.getOrDefault("role_code", "keeper"),
                "status", 1);
        users.add(u);
        Map<String, Object> safe = copy(u); safe.remove("password");
        return safe;
    }

    public Map<String, Object> updateUser(int id, Map<String, Object> body) {
        Map<String, Object> u = findById(users, id);
        if (u == null) throw new BizException("用户不存在");
        for (String k : Arrays.asList("real_name", "role_code", "status", "password")) {
            if (body.containsKey(k)) u.put(k, body.get(k));
        }
        Map<String, Object> safe = copy(u); safe.remove("password");
        return safe;
    }

    public void disableUser(int id) {
        Map<String, Object> u = findById(users, id);
        if (u == null) throw new BizException("用户不存在");
        u.put("status", 0);
    }

    public List<Map<String, Object>> listRoles() { return new ArrayList<>(roles); }

    // ---------------- P2 粮仓台账 / 品种 · 范曦蓓 ----------------
    public List<Map<String, Object>> listGranaries(Map<String, Object> q) {
        String kw = str(q.get("keyword")).trim();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> g : granaries) {
            if (kw.isEmpty() || str(g.get("name")).contains(kw) || str(g.get("granary_code")).contains(kw)) {
                out.add(copy(g));
            }
        }
        return out;
    }

    public Map<String, Object> getGranary(int id) {
        Map<String, Object> g = findById(granaries, id);
        if (g == null) throw new BizException("粮仓不存在");
        return copy(g);
    }

    public Map<String, Object> createGranary(Map<String, Object> body) {
        String code = str(body.get("granary_code"));
        if (code.isEmpty()) throw new BizException("粮仓编号不能为空");
        for (Map<String, Object> g : granaries) {
            if (str(g.get("granary_code")).equals(code)) throw new BizException("粮仓编号已存在：" + code);
        }
        Map<String, Object> g = m("id", seqGranary.incrementAndGet(),
                "granary_code", code,
                "name", body.getOrDefault("name", ""),
                "address", body.getOrDefault("address", ""),
                "capacity", num(body.get("capacity")),
                "keeper_id", integer(body.get("keeper_id")));
        granaries.add(g);
        return copy(g);
    }

    public Map<String, Object> updateGranary(int id, Map<String, Object> body) {
        Map<String, Object> g = findById(granaries, id);
        if (g == null) throw new BizException("粮仓不存在");
        String code = str(body.get("granary_code"));
        for (Map<String, Object> other : granaries) {
            if (integer(other.get("id")) != id && str(other.get("granary_code")).equals(code)) {
                throw new BizException("粮仓编号已存在：" + code);
            }
        }
        for (String k : Arrays.asList("granary_code", "name", "address", "capacity", "keeper_id")) {
            if (body.containsKey(k)) g.put(k, body.get(k));
        }
        return copy(g);
    }

    public void deleteGranary(int id) {
        Map<String, Object> g = findById(granaries, id);
        if (g == null) throw new BizException("粮仓不存在");
        granaries.remove(g);
    }

    public List<Map<String, Object>> listGrainTypes() { return new ArrayList<>(grainTypes); }

    public Map<String, Object> createGrainType(Map<String, Object> body) {
        String name = str(body.get("grain_type_name")).trim();
        if (name.isEmpty()) throw new BizException("品种名称不能为空");
        for (Map<String, Object> t : grainTypes) {
            if (str(t.get("grain_type_name")).equals(name)) throw new BizException("品种已存在：" + name);
        }
        Map<String, Object> t = m("id", seqGrainType.incrementAndGet(), "grain_type_name", name);
        grainTypes.add(t);
        return copy(t);
    }

    public Map<String, Object> updateGrainType(int id, Map<String, Object> body) {
        Map<String, Object> t = findById(grainTypes, id);
        if (t == null) throw new BizException("品种不存在");
        t.put("grain_type_name", body.get("grain_type_name"));
        return copy(t);
    }

    // ---------------- P3 出入库 / 库存 / 预警 · 阮宇翔 ----------------
    public Map<String, Object> createInbound(Map<String, Object> body, Map<String, Object> operator) {
        double qty = num(body.get("quantity"));
        if (qty <= 0) throw new BizException("入库数量必须大于 0");
        String type = str(body.get("grain_type"));
        int gid = integer(body.get("granary_id"));
        if (findById(granaries, gid) == null) throw new BizException("粮仓不存在");
        if (type.isEmpty()) throw new BizException("品种不能为空");

        Map<String, Object> inv = ensureInventory(gid, type);
        inv.put("quantity", num(inv.get("quantity")) + qty);
        inv.put("updated_at", now());   // 补货达到阈值后预警自动解除（由 listWarnings 动态计算）

        Map<String, Object> order = m("id", seqInbound.incrementAndGet(),
                "order_no", "RK" + System.currentTimeMillis(),
                "granary_id", gid, "grain_type", type, "quantity", qty,
                "operator_id", integer(operator.get("id")), "created_at", now());
        inboundOrders.add(order);
        return copy(order);
    }

    public List<Map<String, Object>> listInbound(Map<String, Object> q) {
        return filterOrders(inboundOrders, q);
    }

    public Map<String, Object> getInbound(int id) {
        Map<String, Object> o = findById(inboundOrders, id);
        if (o == null) throw new BizException("入库单不存在");
        return copy(o);
    }

    public Map<String, Object> createOutbound(Map<String, Object> body, Map<String, Object> operator) {
        double qty = num(body.get("quantity"));
        if (qty <= 0) throw new BizException("出库数量必须大于 0");
        String type = str(body.get("grain_type"));
        int gid = integer(body.get("granary_id"));
        Map<String, Object> inv = ensureInventory(gid, type);
        double current = num(inv.get("quantity"));
        if (current < qty) {
            throw new BizException("库存不足：当前 " + current + " 吨，本次出库 " + qty + " 吨");
        }
        inv.put("quantity", current - qty);
        inv.put("updated_at", now());

        Map<String, Object> order = m("id", seqOutbound.incrementAndGet(),
                "order_no", "CK" + System.currentTimeMillis(),
                "granary_id", gid, "grain_type", type, "quantity", qty,
                "operator_id", integer(operator.get("id")), "created_at", now());
        outboundOrders.add(order);
        return copy(order);
    }

    public List<Map<String, Object>> listOutbound(Map<String, Object> q) {
        return filterOrders(outboundOrders, q);
    }

    private List<Map<String, Object>> filterOrders(List<Map<String, Object>> src, Map<String, Object> q) {
        int gid = integer(q.get("granary_id"));
        String type = str(q.get("grain_type"));
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> o : src) {
            if (gid > 0 && integer(o.get("granary_id")) != gid) continue;
            if (!type.isEmpty() && !str(o.get("grain_type")).equals(type)) continue;
            out.add(copy(o));
        }
        Collections.reverse(out);
        return out;
    }

    public List<Map<String, Object>> listInventory() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> v : inventory.values()) out.add(copy(v));
        return out;
    }

    public List<Map<String, Object>> getInventoryByGranary(int granaryId) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> v : inventory.values()) {
            if (integer(v.get("granary_id")) == granaryId) out.add(copy(v));
        }
        return out;
    }

    public Map<String, Object> setThreshold(Map<String, Object> body) {
        double min = num(body.get("min_quantity"));
        if (min < 0) throw new BizException("预警阈值不能为负数");
        Map<String, Object> inv = ensureInventory(body.get("granary_id"), body.get("grain_type"));
        inv.put("min_quantity", min);
        inv.put("updated_at", now());
        return copy(inv);
    }

    /** 库存预警：动态计算当前库存 < 阈值的记录；补货后自动消失 */
    public List<Map<String, Object>> listWarnings() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> v : inventory.values()) {
            double qty = num(v.get("quantity"));
            double min = num(v.get("min_quantity"));
            if (min > 0 && qty < min) {
                Map<String, Object> g = granaryName(integer(v.get("granary_id")));
                out.add(m("granary_id", v.get("granary_id"),
                        "granary_code", g.get("granary_code"),
                        "granary_name", g.get("name"),
                        "grain_type", v.get("grain_type"),
                        "quantity", qty, "min_quantity", min,
                        "shortage", Math.round((min - qty) * 100.0) / 100.0,
                        "warning_type", "库存低于阈值"));
            }
        }
        return out;
    }

    // ---------------- P4 环境数据 / 超限告警 · 柳萤 ----------------
    public Map<String, Object> createEnvData(Map<String, Object> body) {
        Map<String, Object> rec = buildEnvRecord(body);
        envData.add(rec);
        checkEnvAlarm(rec);
        return copy(rec);
    }

    public List<Map<String, Object>> batchEnvData(List<Map<String, Object>> list) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> body : list) out.add(createEnvData(body));
        return out;
    }

    private Map<String, Object> buildEnvRecord(Map<String, Object> body) {
        int gid = integer(body.get("granary_id"));
        if (findById(granaries, gid) == null) throw new BizException("粮仓不存在");
        return m("id", seqEnv.incrementAndGet(),
                "granary_id", gid,
                "temperature", num(body.get("temperature")),
                "humidity", num(body.get("humidity")),
                "pest_level", body.getOrDefault("pest_level", "none"),
                "recorded_at", body.getOrDefault("recorded_at", now()));
    }

    /** 加分功能 G-01：温度或湿度超限时自动写入告警列表 */
    private void checkEnvAlarm(Map<String, Object> rec) {
        double t = num(rec.get("temperature"));
        double h = num(rec.get("humidity"));
        List<String> reasons = new ArrayList<>();
        if (t > temperatureMax) reasons.add("温度超限(>" + temperatureMax + "℃)");
        if (h > humidityMax) reasons.add("湿度超限(>" + humidityMax + "%RH)");
        if (!reasons.isEmpty()) {
            envAlarms.add(m("id", envAlarms.size() + 1,
                    "granary_id", rec.get("granary_id"),
                    "temperature", t, "humidity", h,
                    "reason", String.join("、", reasons),
                    "recorded_at", rec.get("recorded_at")));
        }
    }

    public List<Map<String, Object>> listEnvData(Map<String, Object> q) {
        int gid = integer(q.get("granary_id"));
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> e : envData) {
            if (gid > 0 && integer(e.get("granary_id")) != gid) continue;
            out.add(copy(e));
        }
        Collections.reverse(out);
        return out;
    }

    public List<Map<String, Object>> listEnvAlarms() { return new ArrayList<>(envAlarms); }

    // ---------------- P5 看板 / 导出 / 备份 · 王润泽 ----------------
    public Map<String, Object> dashboardSummary() {
        double total = 0;
        for (Map<String, Object> v : inventory.values()) total += num(v.get("quantity"));
        List<Map<String, Object>> trend = new ArrayList<>();
        List<Map<String, Object>> recent = listEnvData(m("granary_id", 0));
        for (int i = Math.min(10, recent.size()) - 1; i >= 0; i--) {
            Map<String, Object> e = recent.get(i);
            trend.add(m("recorded_at", e.get("recorded_at"),
                    "temperature", e.get("temperature"), "humidity", e.get("humidity")));
        }
        return m("granary_count", granaries.size(),
                "inventory_total", Math.round(total * 100.0) / 100.0,
                "env_record_count", envData.size(),
                "env_trend", trend,
                "backup_count", backupLogs.size(),
                "warning_count", listWarnings().size(),
                "env_alarm_count", envAlarms.size());
    }

    /** 加分功能 G-02：统计报表导出 CSV */
    public String exportCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("\uFEFF"); // BOM，Excel 打开中文不乱码
        sb.append("粮仓编号,粮仓名称,品种,当前库存(吨),预警阈值(吨),是否预警,更新时间\n");
        for (Map<String, Object> v : inventory.values()) {
            Map<String, Object> g = granaryName(integer(v.get("granary_id")));
            double qty = num(v.get("quantity"));
            double min = num(v.get("min_quantity"));
            sb.append(str(g.get("granary_code"))).append(',')
              .append(str(g.get("name"))).append(',')
              .append(str(v.get("grain_type"))).append(',')
              .append(qty).append(',').append(min).append(',')
              .append(min > 0 && qty < min ? "是" : "否").append(',')
              .append(str(v.get("updated_at"))).append('\n');
        }
        return sb.toString();
    }

    public Map<String, Object> runBackup(Map<String, Object> operator) {
        String path = "backup/grain_shield_" + LocalDateTime.now().format(
                DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".sql";
        Map<String, Object> log = m("id", seqBackup.getAndIncrement(),
                "file_path", path,
                "size", 2048 + (int) (Math.random() * 4096),
                "operator_id", integer(operator.get("id")),
                "created_at", now());
        backupLogs.add(0, log);
        return copy(log);
    }

    public List<Map<String, Object>> listBackupLogs() { return new ArrayList<>(backupLogs); }
}
