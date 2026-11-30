package com.grainshield.p3;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * P3 出入库与库存 · 阮宇翔
 *
 * 数据访问层：SQL 与 db/schema.sql 一一对应，全部使用 snake_case 列名，
 * 查询结果直接以 Map 返回（列名 = openapi.yaml 字段名），不在 Java 层改名。
 */
@Repository
public class InventoryRepository {

    private static final String ORDER_COLUMNS =
            "id, order_no, granary_id, grain_type, quantity, operator_id, "
          + "DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s') AS created_at";

    private static final String INVENTORY_COLUMNS =
            "id, granary_id, grain_type, quantity, min_quantity, "
          + "DATE_FORMAT(updated_at, '%Y-%m-%d %H:%i:%s') AS updated_at";

    @Autowired
    private JdbcTemplate jdbc;

    /** 粮仓是否存在（入库登记校验，对应 P2 的 granary 表） */
    public boolean granaryExists(long granaryId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM granary WHERE id = ?", Integer.class, granaryId);
        return n != null && n > 0;
    }

    /** 库存行不存在则补一条空行；唯一索引 (granary_id, grain_type) 保证并发下只有一条 */
    public void ensureInventory(long granaryId, String grainType) {
        jdbc.update("INSERT INTO inventory (granary_id, grain_type, quantity, min_quantity) "
                  + "VALUES (?, ?, 0, 0) ON DUPLICATE KEY UPDATE id = id",
                  granaryId, grainType);
    }

    /** 查询当前库存（不存在按 0 处理） */
    public BigDecimal currentQuantity(long granaryId, String grainType) {
        List<BigDecimal> rows = jdbc.query(
                "SELECT quantity FROM inventory WHERE granary_id = ? AND grain_type = ?",
                (rs, i) -> rs.getBigDecimal("quantity"), granaryId, grainType);
        return rows.isEmpty() ? BigDecimal.ZERO : rows.get(0);
    }

    /** 入库增加库存（原子 UPDATE，防并发丢更新） */
    public void addQuantity(long granaryId, String grainType, BigDecimal qty) {
        jdbc.update("UPDATE inventory SET quantity = quantity + ?, updated_at = NOW() "
                  + "WHERE granary_id = ? AND grain_type = ?", qty, granaryId, grainType);
    }

    /**
     * 出库扣减库存（原子条件更新）。
     * WHERE 带上 quantity >= ? 是并发兜底：即使两个请求同时读到够扣，
     * 也只有一个能更新成功，杜绝超卖。
     */
    public boolean deductQuantity(long granaryId, String grainType, BigDecimal qty) {
        int affected = jdbc.update("UPDATE inventory SET quantity = quantity - ?, updated_at = NOW() "
                                 + "WHERE granary_id = ? AND grain_type = ? AND quantity >= ?",
                                 qty, granaryId, grainType, qty);
        return affected == 1;
    }

    public long insertInbound(String orderNo, long granaryId, String grainType,
                              BigDecimal qty, long operatorId) {
        jdbc.update("INSERT INTO inbound_order "
                  + "(order_no, granary_id, grain_type, quantity, operator_id, created_at) "
                  + "VALUES (?, ?, ?, ?, ?, NOW())",
                  orderNo, granaryId, grainType, qty, operatorId);
        return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    public long insertOutbound(String orderNo, long granaryId, String grainType,
                               BigDecimal qty, long operatorId) {
        jdbc.update("INSERT INTO outbound_order "
                  + "(order_no, granary_id, grain_type, quantity, operator_id, created_at) "
                  + "VALUES (?, ?, ?, ?, ?, NOW())",
                  orderNo, granaryId, grainType, qty, operatorId);
        return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    public Map<String, Object> findInbound(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT " + ORDER_COLUMNS + " FROM inbound_order WHERE id = ?", id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public Map<String, Object> findOutbound(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT " + ORDER_COLUMNS + " FROM outbound_order WHERE id = ?", id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 单据查询：按粮仓 / 品种 / 日期区间过滤，最新在前（一期不分页，返回全量数组） */
    public List<Map<String, Object>> listOrders(String table, Map<String, Object> q) {
        StringBuilder sql = new StringBuilder("SELECT ").append(ORDER_COLUMNS)
                .append(" FROM ").append(table).append(" WHERE 1 = 1");
        List<Object> args = new ArrayList<Object>();

        Object granaryId = q.get("granary_id");
        if (granaryId != null && !"".equals(String.valueOf(granaryId))) {
            sql.append(" AND granary_id = ?");
            args.add(Long.valueOf(String.valueOf(granaryId)));
        }
        Object grainType = q.get("grain_type");
        if (grainType != null && !"".equals(String.valueOf(grainType))) {
            sql.append(" AND grain_type = ?");
            args.add(String.valueOf(grainType));
        }
        Object startDate = q.get("start_date");
        if (startDate != null && !"".equals(String.valueOf(startDate))) {
            sql.append(" AND created_at >= ?");
            args.add(String.valueOf(startDate) + " 00:00:00");
        }
        Object endDate = q.get("end_date");
        if (endDate != null && !"".equals(String.valueOf(endDate))) {
            sql.append(" AND created_at <= ?");
            args.add(String.valueOf(endDate) + " 23:59:59");
        }
        sql.append(" ORDER BY id DESC");
        return jdbc.queryForList(sql.toString(), args.toArray());
    }

    public List<Map<String, Object>> listInventory() {
        return jdbc.queryForList("SELECT " + INVENTORY_COLUMNS + " FROM inventory ORDER BY id");
    }

    public List<Map<String, Object>> listInventoryByGranary(long granaryId) {
        return jdbc.queryForList("SELECT " + INVENTORY_COLUMNS
                + " FROM inventory WHERE granary_id = ? ORDER BY id", granaryId);
    }

    public Map<String, Object> findInventoryRow(long granaryId, String grainType) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT " + INVENTORY_COLUMNS
                + " FROM inventory WHERE granary_id = ? AND grain_type = ?", granaryId, grainType);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 设置最低库存阈值（真实落库，重启后仍保留） */
    public void updateThreshold(long granaryId, String grainType, BigDecimal min) {
        jdbc.update("UPDATE inventory SET min_quantity = ?, updated_at = NOW() "
                  + "WHERE granary_id = ? AND grain_type = ?", min, granaryId, grainType);
    }

    /**
     * 库存预警：动态计算 quantity < min_quantity 且 min_quantity > 0 的记录。
     * 等于阈值不触发；补货达到阈值后自动从结果中消失，不需要单独维护预警表。
     */
    public List<Map<String, Object>> listWarnings() {
        return jdbc.queryForList(
                "SELECT i.granary_id AS granary_id, "
              + "COALESCE(g.granary_code, '-') AS granary_code, "
              + "COALESCE(g.name, '未知粮仓') AS granary_name, "
              + "i.grain_type AS grain_type, i.quantity AS quantity, "
              + "i.min_quantity AS min_quantity, "
              + "ROUND(i.min_quantity - i.quantity, 2) AS shortage, "
              + "'库存低于阈值' AS warning_type "
              + "FROM inventory i LEFT JOIN granary g ON g.id = i.granary_id "
              + "WHERE i.min_quantity > 0 AND i.quantity < i.min_quantity "
              + "ORDER BY shortage DESC");
    }
}
