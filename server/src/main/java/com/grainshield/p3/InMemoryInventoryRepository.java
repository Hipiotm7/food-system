package com.grainshield.p3;

import com.grainshield.common.BizException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * P3 出入库与库存 · 阮宇翔 —— 内存仓储（默认实现）
 *
 * 默认启用（grainshield.p3.storage 未配置或 =memory）。与 db/demo_data.sql 同口径：
 * 3 个粮仓、4 条库存（玉米 50 吨 < 阈值 100 吨，可直接演示库存预警）。
 * 任何人 clone 仓库后不装 MySQL 也能启动、演示出入库与预警全链路。
 *
 * 与 P1/P5 的内存实现一致：需要真实落库时把 grainshield.p3.storage 改为 jdbc，
 * 本实现自动让位给 JdbcInventoryRepository，业务代码一行不用动。
 */
@Repository
@ConditionalOnProperty(name = "grainshield.p3.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryInventoryRepository implements InventoryRepository {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** key = granaryId|grainType */
    private final Map<String, Map<String, Object>> inventory = new LinkedHashMap<String, Map<String, Object>>();
    private final List<Map<String, Object>> inboundOrders = new ArrayList<Map<String, Object>>();
    private final List<Map<String, Object>> outboundOrders = new ArrayList<Map<String, Object>>();
    private final Map<Long, Map<String, Object>> granaries = new LinkedHashMap<Long, Map<String, Object>>();
    private final AtomicLong seqInbound = new AtomicLong(100);
    private final AtomicLong seqOutbound = new AtomicLong(100);

    public InMemoryInventoryRepository() {
        granaries.put(1L, row("id", 1L, "granary_code", "G-001", "name", "城东粮仓"));
        granaries.put(2L, row("id", 2L, "granary_code", "G-002", "name", "城西粮仓"));
        granaries.put(3L, row("id", 3L, "granary_code", "G-003", "name", "北郊粮仓"));
        addStock(1L, "稻谷", "1200", "200");
        addStock(1L, "小麦", "800", "200");
        addStock(2L, "玉米", "50", "100");   // 故意低于阈值，演示库存预警
        addStock(3L, "稻谷", "2000", "500");
    }

    private void addStock(long gid, String type, String qty, String min) {
        inventory.put(key(gid, type), row(
                "id", inventory.size() + 1,
                "granary_id", gid, "grain_type", type,
                "quantity", new BigDecimal(qty), "min_quantity", new BigDecimal(min),
                "updated_at", now()));
    }

    private static String key(long gid, String type) { return gid + "|" + type; }

    private static String now() { return LocalDateTime.now().format(FMT); }

    private static Map<String, Object> row(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }

    private static Map<String, Object> copy(Map<String, Object> src) {
        return src == null ? null : new LinkedHashMap<String, Object>(src);
    }

    private static BigDecimal dec(Object v) {
        if (v == null) return BigDecimal.ZERO;
        if (v instanceof BigDecimal) return (BigDecimal) v;
        if (v instanceof Number) return BigDecimal.valueOf(((Number) v).doubleValue());
        return new BigDecimal(String.valueOf(v));
    }

    // ---------------- 读操作 ----------------

    @Override
    public boolean granaryExists(long granaryId) {
        return granaries.containsKey(granaryId);
    }

    @Override
    public Map<String, Object> findInbound(long id) {
        return findById(inboundOrders, id);
    }

    @Override
    public Map<String, Object> findOutbound(long id) {
        return findById(outboundOrders, id);
    }

    @Override
    public List<Map<String, Object>> listOrders(String table, Map<String, Object> q) {
        List<Map<String, Object>> src =
                "outbound_order".equals(table) ? outboundOrders : inboundOrders;
        String gid = str(q.get("granary_id"));
        String type = str(q.get("grain_type"));
        String start = str(q.get("start_date"));
        String end = str(q.get("end_date"));
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> o : src) {
            if (!gid.isEmpty() && !String.valueOf(o.get("granary_id")).equals(gid)) continue;
            if (!type.isEmpty() && !str(o.get("grain_type")).equals(type)) continue;
            String created = str(o.get("created_at"));
            if (!start.isEmpty() && created.compareTo(start + " 00:00:00") < 0) continue;
            if (!end.isEmpty() && created.compareTo(end + " 23:59:59") > 0) continue;
            out.add(copy(o));
        }
        Collections.reverse(out);
        return out;
    }

    @Override
    public List<Map<String, Object>> listInventory() {
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> v : inventory.values()) out.add(copy(v));
        return out;
    }

    @Override
    public List<Map<String, Object>> listInventoryByGranary(long granaryId) {
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> v : inventory.values()) {
            if (longOf(v.get("granary_id")) == granaryId) out.add(copy(v));
        }
        return out;
    }

    @Override
    public Map<String, Object> findInventoryRow(long granaryId, String grainType) {
        return copy(inventory.get(key(granaryId, grainType)));
    }

    @Override
    public List<Map<String, Object>> listWarnings() {
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> v : inventory.values()) {
            BigDecimal qty = dec(v.get("quantity"));
            BigDecimal min = dec(v.get("min_quantity"));
            if (min.signum() > 0 && qty.compareTo(min) < 0) {
                long gid = longOf(v.get("granary_id"));
                Map<String, Object> g = granaries.get(gid);
                out.add(row(
                        "granary_id", gid,
                        "granary_code", g == null ? "-" : g.get("granary_code"),
                        "granary_name", g == null ? "未知粮仓" : g.get("name"),
                        "grain_type", v.get("grain_type"),
                        "quantity", qty, "min_quantity", min,
                        "shortage", min.subtract(qty).setScale(2, java.math.RoundingMode.HALF_UP),
                        "warning_type", "库存低于阈值"));
            }
        }
        return out;
    }

    // ---------------- 原子写操作（synchronized 保证一致） ----------------

    @Override
    public synchronized Map<String, Object> commitInbound(String orderNo, long granaryId, String grainType,
                                                           BigDecimal qty, long operatorId) {
        Map<String, Object> inv = ensure(granaryId, grainType);
        inv.put("quantity", dec(inv.get("quantity")).add(qty));
        inv.put("updated_at", now());
        Map<String, Object> order = row(
                "id", seqInbound.incrementAndGet(), "order_no", orderNo,
                "granary_id", granaryId, "grain_type", grainType, "quantity", qty,
                "operator_id", operatorId, "created_at", now());
        inboundOrders.add(order);
        return copy(order);
    }

    @Override
    public synchronized Map<String, Object> commitOutbound(String orderNo, long granaryId, String grainType,
                                                            BigDecimal qty, long operatorId) {
        Map<String, Object> inv = ensure(granaryId, grainType);
        BigDecimal current = dec(inv.get("quantity"));
        if (current.compareTo(qty) < 0) {
            throw new BizException("库存不足：当前 " + strip(current) + " 吨，本次出库 " + strip(qty) + " 吨");
        }
        inv.put("quantity", current.subtract(qty));
        inv.put("updated_at", now());
        Map<String, Object> order = row(
                "id", seqOutbound.incrementAndGet(), "order_no", orderNo,
                "granary_id", granaryId, "grain_type", grainType, "quantity", qty,
                "operator_id", operatorId, "created_at", now());
        outboundOrders.add(order);
        return copy(order);
    }

    @Override
    public synchronized Map<String, Object> commitThreshold(long granaryId, String grainType, BigDecimal min) {
        Map<String, Object> inv = ensure(granaryId, grainType);
        inv.put("min_quantity", min);
        inv.put("updated_at", now());
        return copy(inv);
    }

    private Map<String, Object> ensure(long granaryId, String grainType) {
        String k = key(granaryId, grainType);
        Map<String, Object> inv = inventory.get(k);
        if (inv == null) {
            inv = row("id", inventory.size() + 1, "granary_id", granaryId, "grain_type", grainType,
                    "quantity", BigDecimal.ZERO, "min_quantity", BigDecimal.ZERO, "updated_at", now());
            inventory.put(k, inv);
        }
        return inv;
    }

    // ---------------- 工具 ----------------

    private static Map<String, Object> findById(List<Map<String, Object>> list, long id) {
        for (Map<String, Object> item : list) {
            if (longOf(item.get("id")) == id) return copy(item);
        }
        return null;
    }

    private static long longOf(Object v) {
        if (v == null) return 0L;
        if (v instanceof Number) return ((Number) v).longValue();
        try { return Long.parseLong(String.valueOf(v)); } catch (NumberFormatException e) { return 0L; }
    }

    private static String str(Object v) { return v == null ? "" : String.valueOf(v).trim(); }

    private static String strip(BigDecimal v) {
        return v.stripTrailingZeros().toPlainString();
    }
}
