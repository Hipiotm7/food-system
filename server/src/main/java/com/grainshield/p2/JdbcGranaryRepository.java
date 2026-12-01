package com.grainshield.p2;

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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * P2 粮仓台账 + 品种管理 —— MySQL 仓储实现
 *
 * 启用方式（application.yml）：
 *   grainshield:
 *     p2:
 *       storage: jdbc
 *       jdbc-url / jdbc-username / jdbc-password 同 p1/p3/p4/p5
 * 对应表：granary、grain_type（见 db/schema.sql）。
 *
 * 与 P1/P3/P4/P5 的 JDBC 实现同一风格：原生 JDBC + 单连接，
 * 不配 spring.datasource（避免没装 MySQL 的电脑启动即失败）。
 * SQL 字段与 openapi.yaml / 前端表单三处同名（snake_case）。
 * 注：本实现编译通过；落库路径需在装有 MySQL 的机器上实测后才能写进报告「已验证」。
 */
@Repository
@ConditionalOnProperty(name = "grainshield.p2.storage", havingValue = "jdbc")
public class JdbcGranaryRepository implements GranaryRepository {

    @Value("${grainshield.p2.jdbc-url:jdbc:mysql://localhost:3306/grain_shield?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false}")
    private String jdbcUrl;

    @Value("${grainshield.p2.jdbc-username:root}")
    private String jdbcUsername;

    @Value("${grainshield.p2.jdbc-password:root}")
    private String jdbcPassword;

    private Connection connection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, jdbcUsername, jdbcPassword);
    }

    @Override
    public List<Map<String, Object>> listGranaries(String keyword) {
        String sql = "SELECT id, granary_code, name, address, capacity, keeper_id, created_at "
                + "FROM granary ORDER BY id";
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        try (Connection c = connection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> g = map(rs);
                if (keyword == null || keyword.trim().isEmpty()
                        || String.valueOf(g.get("name")).contains(keyword.trim())
                        || String.valueOf(g.get("granary_code")).contains(keyword.trim())) {
                    out.add(g);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("查询粮仓失败：" + e.getMessage(), e);
        }
        return out;
    }

    @Override
    public Map<String, Object> findGranaryById(long id) {
        String sql = "SELECT id, granary_code, name, address, capacity, keeper_id, created_at "
                + "FROM granary WHERE id = ?";
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("查询粮仓失败：" + e.getMessage(), e);
        }
    }

    @Override
    public boolean granaryCodeExists(String granaryCode, Long excludeId) {
        String sql = "SELECT COUNT(*) FROM granary WHERE granary_code = ?"
                + (excludeId == null ? "" : " AND id <> ?");
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, granaryCode);
            if (excludeId != null) {
                ps.setLong(2, excludeId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getLong(1) > 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("校验粮仓编号失败：" + e.getMessage(), e);
        }
    }

    @Override
    public boolean hasInventory(long granaryId) {
        String sql = "SELECT COUNT(*) FROM inventory WHERE granary_id = ?";
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, granaryId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getLong(1) > 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("校验粮仓库存失败：" + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> insertGranary(String granaryCode, String name, String address,
                                             BigDecimal capacity, Long keeperId) {
        String sql = "INSERT INTO granary (granary_code, name, address, capacity, keeper_id) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (Connection c = connection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, granaryCode);
            ps.setString(2, name);
            ps.setString(3, address);
            ps.setBigDecimal(4, capacity);
            if (keeperId == null) {
                ps.setNull(5, java.sql.Types.BIGINT);
            } else {
                ps.setLong(5, keeperId);
            }
            ps.executeUpdate();
            long id = 0;
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    id = keys.getLong(1);
                }
            }
            return findGranaryById(id);
        } catch (SQLException e) {
            throw new IllegalStateException("新增粮仓失败：" + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> updateGranary(long id, Map<String, Object> patch) {
        // 白名单拼接，字段来自代码常量而非请求，杜绝 SQL 注入
        String[] allowed = {"granary_code", "name", "address", "capacity", "keeper_id"};
        StringBuilder sql = new StringBuilder("UPDATE granary SET ");
        List<Object> args = new ArrayList<Object>();
        for (String key : allowed) {
            if (!patch.containsKey(key)) {
                continue;
            }
            if (args.size() > 0) {
                sql.append(", ");
            }
            sql.append(key).append(" = ?");
            args.add(patch.get(key));
        }
        if (args.isEmpty()) {
            return findGranaryById(id);
        }
        sql.append(" WHERE id = ?");
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int i = 1;
            for (Object v : args) {
                ps.setObject(i++, v);
            }
            ps.setLong(i, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("修改粮仓失败：" + e.getMessage(), e);
        }
        return findGranaryById(id);
    }

    @Override
    public void deleteGranary(long id) {
        try (Connection c = connection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM granary WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("删除粮仓失败：" + e.getMessage(), e);
        }
    }

    @Override
    public List<Map<String, Object>> listGrainTypes() {
        String sql = "SELECT id, grain_type_name, created_at FROM grain_type ORDER BY id";
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        try (Connection c = connection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> t = new LinkedHashMap<String, Object>();
                t.put("id", rs.getLong("id"));
                t.put("grain_type_name", rs.getString("grain_type_name"));
                t.put("created_at", rs.getString("created_at"));
                out.add(t);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("查询品种失败：" + e.getMessage(), e);
        }
        return out;
    }

    @Override
    public boolean grainTypeNameExists(String grainTypeName, Long excludeId) {
        String sql = "SELECT COUNT(*) FROM grain_type WHERE grain_type_name = ?"
                + (excludeId == null ? "" : " AND id <> ?");
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, grainTypeName);
            if (excludeId != null) {
                ps.setLong(2, excludeId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getLong(1) > 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("校验品种失败：" + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> insertGrainType(String grainTypeName) {
        String sql = "INSERT INTO grain_type (grain_type_name) VALUES (?)";
        try (Connection c = connection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, grainTypeName);
            ps.executeUpdate();
            long id = 0;
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    id = keys.getLong(1);
                }
            }
            String query = "SELECT id, grain_type_name, created_at FROM grain_type WHERE id = ?";
            try (PreparedStatement q = c.prepareStatement(query)) {
                q.setLong(1, id);
                try (ResultSet rs = q.executeQuery()) {
                    if (rs.next()) {
                        Map<String, Object> t = new LinkedHashMap<String, Object>();
                        t.put("id", rs.getLong("id"));
                        t.put("grain_type_name", rs.getString("grain_type_name"));
                        t.put("created_at", rs.getString("created_at"));
                        return t;
                    }
                }
            }
            return null;
        } catch (SQLException e) {
            throw new IllegalStateException("新增品种失败：" + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> updateGrainType(long id, String grainTypeName) {
        try (Connection c = connection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE grain_type SET grain_type_name = ? WHERE id = ?")) {
            ps.setString(1, grainTypeName);
            ps.setLong(2, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("修改品种失败：" + e.getMessage(), e);
        }
        String sql = "SELECT id, grain_type_name, created_at FROM grain_type WHERE id = ?";
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Map<String, Object> t = new LinkedHashMap<String, Object>();
                    t.put("id", rs.getLong("id"));
                    t.put("grain_type_name", rs.getString("grain_type_name"));
                    t.put("created_at", rs.getString("created_at"));
                    return t;
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("查询品种失败：" + e.getMessage(), e);
        }
        return null;
    }

    private static Map<String, Object> map(ResultSet rs) throws SQLException {
        Map<String, Object> g = new LinkedHashMap<String, Object>();
        g.put("id", rs.getLong("id"));
        g.put("granary_code", rs.getString("granary_code"));
        g.put("name", rs.getString("name"));
        g.put("address", rs.getString("address"));
        BigDecimal capacity = rs.getBigDecimal("capacity");
        g.put("capacity", capacity == null ? BigDecimal.ZERO : capacity);
        long keeperId = rs.getLong("keeper_id");
        g.put("keeper_id", rs.wasNull() ? null : keeperId);
        g.put("created_at", rs.getString("created_at"));
        return g;
    }
}
