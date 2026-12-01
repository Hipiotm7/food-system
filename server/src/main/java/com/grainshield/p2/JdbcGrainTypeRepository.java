package com.grainshield.p2;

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
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * P2 品种基础资料 · 范曦蓓
 * MySQL 实现（grainshield.p2.storage=jdbc），对应 grain_type 表。
 */
@Repository
@ConditionalOnProperty(name = "grainshield.p2.storage", havingValue = "jdbc")
public class JdbcGrainTypeRepository implements GrainTypeRepository {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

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
    public List<GrainType> findAll() {
        String sql = "SELECT id, grain_type_name, created_at FROM grain_type ORDER BY id";
        try (Connection c = connection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<GrainType> out = new ArrayList<>();
            while (rs.next()) {
                out.add(map(rs));
            }
            return out;
        } catch (SQLException e) {
            throw new IllegalStateException("查询品种失败：" + e.getMessage(), e);
        }
    }

    @Override
    public GrainType findById(long id) {
        String sql = "SELECT id, grain_type_name, created_at FROM grain_type WHERE id = ?";
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("查询品种失败：" + e.getMessage(), e);
        }
    }

    @Override
    public GrainType insert(String grainTypeName) {
        String sql = "INSERT INTO grain_type (grain_type_name) VALUES (?)";
        try (Connection c = connection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, grainTypeName);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return findById(keys.getLong(1));
                }
            }
            throw new IllegalStateException("新增品种失败：未返回主键");
        } catch (SQLException e) {
            throw new IllegalStateException("新增品种失败：" + e.getMessage(), e);
        }
    }

    @Override
    public GrainType update(long id, String grainTypeName) {
        String sql = "UPDATE grain_type SET grain_type_name = ? WHERE id = ?";
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, grainTypeName);
            ps.setLong(2, id);
            ps.executeUpdate();
            return findById(id);
        } catch (SQLException e) {
            throw new IllegalStateException("修改品种失败：" + e.getMessage(), e);
        }
    }

    @Override
    public boolean existsName(String grainTypeName, Long excludeId) {
        String sql = "SELECT COUNT(*) FROM grain_type WHERE grain_type_name = ?"
                + (excludeId == null ? "" : " AND id <> ?");
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, grainTypeName);
            if (excludeId != null) {
                ps.setLong(2, excludeId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("校验品种名称失败：" + e.getMessage(), e);
        }
    }

    private static GrainType map(ResultSet rs) throws SQLException {
        GrainType t = new GrainType();
        t.setId(rs.getLong("id"));
        t.setGrainTypeName(rs.getString("grain_type_name"));
        Timestamp createdAt = rs.getTimestamp("created_at");
        t.setCreatedAt(createdAt == null ? null : createdAt.toLocalDateTime().format(FMT));
        return t;
    }
}
