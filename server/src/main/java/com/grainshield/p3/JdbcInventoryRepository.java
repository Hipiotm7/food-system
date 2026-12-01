package com.grainshield.p3;

import com.grainshield.common.BizException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * P3 出入库与库存 · 阮宇翔 —— MySQL 仓储实现
 *
 * 启用方式（application.yml）：
 *   grainshield:
 *     p3:
 *       storage: jdbc
 *       jdbc-url: jdbc:mysql://localhost:3306/grain_shield?...
 *       jdbc-username: root
 *       jdbc-password: root
 * 并先导入 db/schema.sql → db/demo_data.sql。
 *
 * 与 P1 / P5 一致用原生 JDBC（DriverManager + @Value 读连接参数）：
 * 不依赖 spring.datasource，因此没装 MySQL 的组员用默认 memory 实现时
 * 启动完全无感；需要真实落库时打开 storage=jdbc 即可，Controller 不用动。
 *
 * 写操作在单个 Connection 上用 setAutoCommit(false) + commit/rollback 包住，
 * 保证「库存变动 + 单据落库」同成功同回滚；出库用带 quantity >= ? 的原子
 * UPDATE 兜底并发超卖。
 */
@Repository
@ConditionalOnProperty(name = "grainshield.p3.storage", havingValue = "jdbc")
public class JdbcInventoryRepository implements InventoryRepository {

    private static final String ORDER_COLUMNS =
            "id, order_no, granary_id, grain_type, quantity, operator_id, "
          + "DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s') AS created_at";

    private static final String INVENTORY_COLUMNS =
            "id, granary_id, grain_type, quantity, min_quantity, "
          + "DATE_FORMAT(updated_at, '%Y-%m-%d %H:%i:%s') AS updated_at";

    @Value("${grainshield.p3.jdbc-url:jdbc:mysql://localhost:3306/grain_shield?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false}")
    private String jdbcUrl;

    @Value("${grainshield.p3.jdbc-username:root}")
    private String jdbcUsername;

    @Value("${grainshield.p3.jdbc-password:root}")
    private String jdbcPassword;

    private Connection connection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, jdbcUsername, jdbcPassword);
    }

    // ---------------- 读操作 ----------------

    @Override
    public boolean granaryExists(long granaryId) {
        return queryInt("SELECT COUNT(*) FROM granary WHERE id = ?", granaryId) > 0;
    }

    @Override
    public Map<String, Object> findInbound(long id) {
        List<Map<String, Object>> rows = queryMapList(
                "SELECT " + ORDER_COLUMNS + " FROM inbound_order WHERE id = ?", id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    @Override
    public Map<String, Object> findOutbound(long id) {
        List<Map<String, Object>> rows = queryMapList(
                "SELECT " + ORDER_COLUMNS + " FROM outbound_order WHERE id = ?", id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    @Override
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
        return queryMapList(sql.toString(), args.toArray());
    }

    @Override
    public List<Map<String, Object>> listInventory() {
        return queryMapList("SELECT " + INVENTORY_COLUMNS + " FROM inventory ORDER BY id");
    }

    @Override
    public List<Map<String, Object>> listInventoryByGranary(long granaryId) {
        return queryMapList("SELECT " + INVENTORY_COLUMNS
                + " FROM inventory WHERE granary_id = ? ORDER BY id", granaryId);
    }

    @Override
    public Map<String, Object> findInventoryRow(long granaryId, String grainType) {
        List<Map<String, Object>> rows = queryMapList("SELECT " + INVENTORY_COLUMNS
                + " FROM inventory WHERE granary_id = ? AND grain_type = ?", granaryId, grainType);
        return rows.isEmpty() ? null : rows.get(0);
    }

    @Override
    public List<Map<String, Object>> listWarnings() {
        return queryMapList(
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

    // ---------------- 原子写操作（单连接事务） ----------------

    @Override
    public Map<String, Object> commitInbound(String orderNo, long granaryId, String grainType,
                                             BigDecimal qty, long operatorId) {
        Connection c = null;
        try {
            c = connection();
            c.setAutoCommit(false);
            // 库存行不存在则补一条
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO inventory (granary_id, grain_type, quantity, min_quantity) "
                  + "VALUES (?, ?, 0, 0) ON DUPLICATE KEY UPDATE id = id")) {
                ps.setLong(1, granaryId); ps.setString(2, grainType); ps.executeUpdate();
            }
            // 原子加库存
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE inventory SET quantity = quantity + ?, updated_at = NOW() "
                  + "WHERE granary_id = ? AND grain_type = ?")) {
                ps.setBigDecimal(1, qty); ps.setLong(2, granaryId); ps.setString(3, grainType);
                ps.executeUpdate();
            }
            // 写入库单
            long id = insertOrder(c, "inbound_order", orderNo, granaryId, grainType, qty, operatorId);
            c.commit();
            return findOrderOn(c, "inbound_order", id);
        } catch (SQLException e) {
            rollbackQuietly(c);
            throw new IllegalStateException("入库失败：" + e.getMessage(), e);
        } finally {
            closeQuietly(c);
        }
    }

    @Override
    public Map<String, Object> commitOutbound(String orderNo, long granaryId, String grainType,
                                              BigDecimal qty, long operatorId) {
        Connection c = null;
        try {
            c = connection();
            c.setAutoCommit(false);
            // 读当前库存（同一事务内）
            BigDecimal current = BigDecimal.ZERO;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT quantity FROM inventory WHERE granary_id = ? AND grain_type = ?")) {
                ps.setLong(1, granaryId); ps.setString(2, grainType);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) current = rs.getBigDecimal("quantity");
                }
            }
            if (current.compareTo(qty) < 0) {
                c.rollback();
                throw new BizException("库存不足：当前 " + strip(current) + " 吨，本次出库 " + strip(qty) + " 吨");
            }
            // 原子扣减，WHERE 带 quantity >= ? 防并发超卖
            int affected;
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE inventory SET quantity = quantity - ?, updated_at = NOW() "
                  + "WHERE granary_id = ? AND grain_type = ? AND quantity >= ?")) {
                ps.setBigDecimal(1, qty); ps.setLong(2, granaryId);
                ps.setString(3, grainType); ps.setBigDecimal(4, qty);
                affected = ps.executeUpdate();
            }
            if (affected != 1) {
                c.rollback();
                throw new BizException("库存不足，请重试");
            }
            // 写出库单
            long id = insertOrder(c, "outbound_order", orderNo, granaryId, grainType, qty, operatorId);
            c.commit();
            return findOrderOn(c, "outbound_order", id);
        } catch (SQLException e) {
            rollbackQuietly(c);
            throw new IllegalStateException("出库失败：" + e.getMessage(), e);
        } finally {
            closeQuietly(c);
        }
    }

    @Override
    public Map<String, Object> commitThreshold(long granaryId, String grainType, BigDecimal min) {
        Connection c = null;
        try {
            c = connection();
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO inventory (granary_id, grain_type, quantity, min_quantity) "
                  + "VALUES (?, ?, 0, ?) ON DUPLICATE KEY UPDATE min_quantity = ?")) {
                ps.setLong(1, granaryId); ps.setString(2, grainType);
                ps.setBigDecimal(3, min); ps.setBigDecimal(4, min);
                ps.executeUpdate();
            }
            c.commit();
            return findInventoryOn(c, granaryId, grainType);
        } catch (SQLException e) {
            rollbackQuietly(c);
            throw new IllegalStateException("设置阈值失败：" + e.getMessage(), e);
        } finally {
            closeQuietly(c);
        }
    }

    // ---------------- JDBC 工具 ----------------

    private long insertOrder(Connection c, String table, String orderNo, long granaryId,
                             String grainType, BigDecimal qty, long operatorId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO " + table + " (order_no, granary_id, grain_type, quantity, operator_id, created_at) "
              + "VALUES (?, ?, ?, ?, ?, NOW())", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, orderNo); ps.setLong(2, granaryId); ps.setString(3, grainType);
            ps.setBigDecimal(4, qty); ps.setLong(5, operatorId);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getLong(1) : 0L;
            }
        }
    }

    private Map<String, Object> findOrderOn(Connection c, String table, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT " + ORDER_COLUMNS + " FROM " + table + " WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    private Map<String, Object> findInventoryOn(Connection c, long granaryId, String grainType) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT " + INVENTORY_COLUMNS + " FROM inventory WHERE granary_id = ? AND grain_type = ?")) {
            ps.setLong(1, granaryId); ps.setString(2, grainType);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    private int queryInt(String sql, Object... args) {
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, args);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("查询失败：" + e.getMessage(), e);
        }
    }

    private List<Map<String, Object>> queryMapList(String sql, Object... args) {
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, args);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapRow(rs));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("查询失败：" + e.getMessage(), e);
        }
        return out;
    }

    private static Map<String, Object> mapRow(ResultSet rs) throws SQLException {
        Map<String, Object> row = new java.util.LinkedHashMap<String, Object>();
        java.sql.ResultSetMetaData md = rs.getMetaData();
        int cols = md.getColumnCount();
        for (int i = 1; i <= cols; i++) row.put(md.getColumnLabel(i), rs.getObject(i));
        return row;
    }

    private static void bind(PreparedStatement ps, Object... args) throws SQLException {
        for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
    }

    private static String strip(BigDecimal v) {
        return v == null ? "0" : v.stripTrailingZeros().toPlainString();
    }

    private static void rollbackQuietly(Connection c) {
        if (c == null) return;
        try { c.rollback(); } catch (SQLException ignored) { }
    }

    private static void closeQuietly(Connection c) {
        if (c == null) return;
        try { c.setAutoCommit(true); } catch (SQLException ignored) { }
        try { c.close(); } catch (SQLException ignored) { }
    }
}
