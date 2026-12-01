package com.grainshield.p5;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * P5 首页看板与备份 · 王润泽
 *
 * MySQL 仓储实现，启用方式：
 *   grainshield:
 *     p5:
 *       storage: jdbc
 *       jdbc-url: jdbc:mysql://localhost:3306/grain_shield?...
 *       jdbc-username: root
 *       jdbc-password: root
 *
 * 与 P1 同样用原生 JDBC 而不是 MyBatis/JdbcTemplate：不新增公共构建配置，
 * 避免和正在改 pom.xml 的其他组员冲突；每条 SQL 都能在答辩时指着 db/schema.sql 对上。
 *
 * 看板指标全部走聚合 SQL，不缓存、不落额外表：
 *   粮仓数   = COUNT(granary)
 *   库存总量 = SUM(inventory.quantity)
 *   库存预警 = COUNT(inventory WHERE min_quantity > 0 AND quantity < min_quantity)
 *   环境记录 = COUNT(env_data)
 *   超限告警 = COUNT(env_data WHERE temperature > 阈值 OR humidity > 阈值)
 *   备份次数 = COUNT(backup_log)
 * 这样 P2/P3/P4 一旦落库，看板数字自动与台账/库存一致，不需要再改代码。
 */
@Repository
@ConditionalOnProperty(name = "grainshield.p5.storage", havingValue = "jdbc")
public class JdbcDashboardRepository implements DashboardRepository {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Value("${grainshield.p5.jdbc-url:jdbc:mysql://127.0.0.1:3306/grain_shield?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false}")
    private String jdbcUrl;

    @Value("${grainshield.p5.jdbc-username:root}")
    private String jdbcUsername;

    @Value("${grainshield.p5.jdbc-password:root}")
    private String jdbcPassword;

    private Connection connection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, jdbcUsername, jdbcPassword);
    }

    @Override
    public int countGranaries() {
        return queryInt("SELECT COUNT(*) FROM granary");
    }

    @Override
    public double inventoryTotal() {
        return queryDouble("SELECT COALESCE(SUM(quantity), 0) FROM inventory");
    }

    @Override
    public List<Map<String, Object>> inventoryRows() {
        String sql = "SELECT g.granary_code, g.name AS granary_name, i.grain_type, "
                + "i.quantity, i.min_quantity, i.updated_at "
                + "FROM inventory i LEFT JOIN granary g ON g.id = i.granary_id "
                + "ORDER BY i.granary_id, i.grain_type";
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection c = connection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("granary_code", rs.getString("granary_code"));
                row.put("granary_name", rs.getString("granary_name"));
                row.put("grain_type", rs.getString("grain_type"));
                row.put("quantity", rs.getDouble("quantity"));
                row.put("min_quantity", rs.getDouble("min_quantity"));
                row.put("updated_at", format(rs.getTimestamp("updated_at")));
                out.add(row);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("查询库存明细失败：" + e.getMessage(), e);
        }
        return out;
    }

    @Override
    public int countEnvRecords() {
        return queryInt("SELECT COUNT(*) FROM env_data");
    }

    @Override
    public List<Map<String, Object>> recentEnvTrend(int limit) {
        int n = limit <= 0 ? 10 : limit;
        String sql = "SELECT recorded_at, temperature, humidity FROM env_data "
                + "ORDER BY recorded_at DESC, id DESC LIMIT ?";
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, n);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("recorded_at", format(rs.getTimestamp("recorded_at")));
                    row.put("temperature", rs.getDouble("temperature"));
                    row.put("humidity", rs.getDouble("humidity"));
                    out.add(row);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("查询温湿度趋势失败：" + e.getMessage(), e);
        }
        // SQL 按时间倒序取最近 N 条，图表要正序
        java.util.Collections.reverse(out);
        return out;
    }

    @Override
    public int countEnvAlarms(double temperatureMax, double humidityMax) {
        String sql = "SELECT COUNT(*) FROM env_data WHERE temperature > ? OR humidity > ?";
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDouble(1, temperatureMax);
            ps.setDouble(2, humidityMax);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("统计超限告警失败：" + e.getMessage(), e);
        }
    }

    @Override
    public int countBackups() {
        return queryInt("SELECT COUNT(*) FROM backup_log");
    }

    @Override
    public List<Map<String, Object>> listBackupLogs() {
        String sql = "SELECT id, file_path, size, operator_id, created_at FROM backup_log "
                + "ORDER BY created_at DESC, id DESC";
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection c = connection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", rs.getLong("id"));
                row.put("file_path", rs.getString("file_path"));
                row.put("size", rs.getLong("size"));
                long op = rs.getLong("operator_id");
                row.put("operator_id", rs.wasNull() ? null : op);
                row.put("created_at", format(rs.getTimestamp("created_at")));
                out.add(row);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("查询备份日志失败：" + e.getMessage(), e);
        }
        return out;
    }

    @Override
    public Map<String, Object> insertBackupLog(String filePath, long size, Long operatorId) {
        String sql = "INSERT INTO backup_log (file_path, size, operator_id, created_at) VALUES (?, ?, ?, ?)";
        String now = LocalDateTime.now().format(FMT);
        Map<String, Object> row = new LinkedHashMap<>();
        try (Connection c = connection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, filePath);
            ps.setLong(2, size);
            if (operatorId == null) ps.setNull(3, java.sql.Types.BIGINT);
            else ps.setLong(3, operatorId);
            ps.setString(4, now);
            ps.executeUpdate();
            long id = 0;
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) id = keys.getLong(1);
            }
            row.put("id", id);
            row.put("file_path", filePath);
            row.put("size", size);
            row.put("operator_id", operatorId);
            row.put("created_at", now);
            return row;
        } catch (SQLException e) {
            throw new IllegalStateException("写入备份日志失败：" + e.getMessage(), e);
        }
    }

    // ---------------- 小工具 ----------------

    private int queryInt(String sql) {
        try (Connection c = connection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new IllegalStateException("统计失败：" + e.getMessage(), e);
        }
    }

    private double queryDouble(String sql) {
        try (Connection c = connection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getDouble(1) : 0d;
        } catch (SQLException e) {
            throw new IllegalStateException("求和失败：" + e.getMessage(), e);
        }
    }

    private static String format(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime().format(FMT);
    }
}
