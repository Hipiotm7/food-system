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
import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * P2 粮仓台账 · 范曦蓓
 *
 * MySQL 实现（grainshield.p2.storage=jdbc）。SQL 与 db/schema.sql 的 granary 表一一对应，
 * 不新增 ORM 依赖，避免和组员正在改的 pom.xml 冲突（与 P1 的做法保持一致）。
 *
 * 启用步骤：
 *   1) mysql -u root -p grain_shield < db/schema.sql
 *   2) application.yml 里 grainshield.p2.storage 改成 jdbc，并填 jdbc-username / jdbc-password
 *   3) 重启后端，新增粮仓后重启，数据仍在 —— 这就是「接真实数据库」的证据
 */
@Repository
@ConditionalOnProperty(name = "grainshield.p2.storage", havingValue = "jdbc")
public class JdbcGranaryRepository implements GranaryRepository {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String COLUMNS =
            "id, granary_code, name, address, capacity, keeper_id, created_at";

    @Value("${grainshield.p2.jdbc-url:jdbc:mysql://localhost:3306/grain_shield?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai}")
    private String jdbcUrl;

    @Value("${grainshield.p2.jdbc-username:root}")
    private String jdbcUsername;

    @Value("${grainshield.p2.jdbc-password:root}")
    private String jdbcPassword;

    private Connection connection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, jdbcUsername, jdbcPassword);
    }

    @Override
    public List<Granary> findAll(String keyword, String granaryCode, String name) {
        String sql = "SELECT " + COLUMNS + " FROM granary "
                + "WHERE granary_code LIKE ? AND name LIKE ? "
                + "AND (granary_code LIKE ? OR name LIKE ?) ORDER BY id";
        String kw = like(keyword);
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, like(granaryCode));
            ps.setString(2, like(name));
            ps.setString(3, kw);
            ps.setString(4, kw);
            try (ResultSet rs = ps.executeQuery()) {
                List<Granary> out = new ArrayList<>();
                while (rs.next()) {
                    out.add(map(rs));
                }
                return out;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("查询粮仓失败：" + e.getMessage(), e);
        }
    }

    @Override
    public Granary findById(long id) {
        String sql = "SELECT " + COLUMNS + " FROM granary WHERE id = ?";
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
    public Granary insert(Granary granary) {
        String sql = "INSERT INTO granary (granary_code, name, address, capacity, keeper_id) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (Connection c = connection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, granary.getGranaryCode());
            ps.setString(2, granary.getName());
            ps.setString(3, granary.getAddress());
            ps.setBigDecimal(4, granary.getCapacity());
            if (granary.getKeeperId() == null) {
                ps.setNull(5, java.sql.Types.BIGINT);
            } else {
                ps.setLong(5, granary.getKeeperId());
            }
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return findById(keys.getLong(1));
                }
            }
            throw new IllegalStateException("新增粮仓失败：未返回主键");
        } catch (SQLException e) {
            throw new IllegalStateException("新增粮仓失败：" + e.getMessage(), e);
        }
    }

    @Override
    public Granary update(long id, Granary granary) {
        String sql = "UPDATE granary SET granary_code = ?, name = ?, address = ?, capacity = ?, "
                + "keeper_id = ? WHERE id = ?";
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, granary.getGranaryCode());
            ps.setString(2, granary.getName());
            ps.setString(3, granary.getAddress());
            ps.setBigDecimal(4, granary.getCapacity());
            if (granary.getKeeperId() == null) {
                ps.setNull(5, java.sql.Types.BIGINT);
            } else {
                ps.setLong(5, granary.getKeeperId());
            }
            ps.setLong(6, id);
            ps.executeUpdate();
            return findById(id);
        } catch (SQLException e) {
            throw new IllegalStateException("修改粮仓失败：" + e.getMessage(), e);
        }
    }

    @Override
    public void delete(long id) {
        String sql = "DELETE FROM granary WHERE id = ?";
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("删除粮仓失败：" + e.getMessage(), e);
        }
    }

    @Override
    public boolean existsCode(String granaryCode, Long excludeId) {
        String sql = "SELECT COUNT(*) FROM granary WHERE granary_code = ?"
                + (excludeId == null ? "" : " AND id <> ?");
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, granaryCode);
            if (excludeId != null) {
                ps.setLong(2, excludeId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("校验粮仓编号失败：" + e.getMessage(), e);
        }
    }

    @Override
    public double stockOf(long granaryId) {
        String sql = "SELECT COALESCE(SUM(quantity), 0) FROM inventory WHERE granary_id = ?";
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, granaryId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getDouble(1) : 0D;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("查询粮仓库存失败：" + e.getMessage(), e);
        }
    }

    private static String like(String value) {
        return "%" + (value == null ? "" : value.trim()) + "%";
    }

    private static Granary map(ResultSet rs) throws SQLException {
        Granary g = new Granary();
        g.setId(rs.getLong("id"));
        g.setGranaryCode(rs.getString("granary_code"));
        g.setName(rs.getString("name"));
        g.setAddress(rs.getString("address"));
        BigDecimal capacity = rs.getBigDecimal("capacity");
        g.setCapacity(capacity);
        long keeperId = rs.getLong("keeper_id");
        g.setKeeperId(rs.wasNull() ? null : keeperId);
        Timestamp createdAt = rs.getTimestamp("created_at");
        g.setCreatedAt(createdAt == null ? null : createdAt.toLocalDateTime().format(FMT));
        return g;
    }
}
