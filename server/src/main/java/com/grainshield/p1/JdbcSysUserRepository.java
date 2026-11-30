package com.grainshield.p1;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * P1 登录与权限 · 高兴
 *
 * MySQL 仓储实现。启用方式（application.yml）：
 *   grainshield:
 *     auth:
 *       storage: jdbc
 *       jdbc-url: jdbc:mysql://localhost:3306/grain_shield?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
 *       jdbc-username: root
 *       jdbc-password: root
 * 并在 pom.xml 加 mysql-connector-java 依赖（README 有说明）。
 *
 * 为什么用原生 JDBC 而不是 MyBatis/JdbcTemplate：这一期只在 P1 这一块落库，
 * 引入 ORM 会牵动公共构建配置，容易和其他组员正在改的 pom.xml 冲突；
 * 原生 JDBC 零新增依赖，切换开关一开就能用，SQL 与 db/schema.sql 一一对应，
 * 答辩时也能直接指着 SQL 讲清楚「数据到底存在哪」。
 *
 * 对应老师测试场景：重启服务后数据仍可查询 —— 数据落在 sys_user 表，不在内存。
 */
@Repository
@ConditionalOnProperty(name = "grainshield.auth.storage", havingValue = "jdbc")
public class JdbcSysUserRepository implements SysUserRepository {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Value("${grainshield.auth.jdbc-url:jdbc:mysql://localhost:3306/grain_shield?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai}")
    private String jdbcUrl;

    @Value("${grainshield.auth.jdbc-username:root}")
    private String jdbcUsername;

    @Value("${grainshield.auth.jdbc-password:root}")
    private String jdbcPassword;

    private Connection connection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, jdbcUsername, jdbcPassword);
    }

    @Override
    public SysUser findByUsername(String username) {
        String sql = "SELECT id, username, password, real_name, role_code, status, created_at "
                + "FROM sys_user WHERE username = ?";
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("查询用户失败：" + e.getMessage(), e);
        }
    }

    @Override
    public SysUser findById(long id) {
        String sql = "SELECT id, username, password, real_name, role_code, status, created_at "
                + "FROM sys_user WHERE id = ?";
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("查询用户失败：" + e.getMessage(), e);
        }
    }

    @Override
    public List<SysUser> findAll() {
        String sql = "SELECT id, username, password, real_name, role_code, status, created_at "
                + "FROM sys_user ORDER BY id";
        List<SysUser> out = new ArrayList<>();
        try (Connection c = connection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) out.add(map(rs));
        } catch (SQLException e) {
            throw new IllegalStateException("查询用户列表失败：" + e.getMessage(), e);
        }
        return out;
    }

    @Override
    public SysUser insert(SysUser user) {
        String sql = "INSERT INTO sys_user (username, password, real_name, role_code, status, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection c = connection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getUsername());
            ps.setString(2, user.getPassword());
            ps.setString(3, user.getRealName());
            ps.setString(4, user.getRoleCode());
            ps.setInt(5, user.getStatus() == null ? 1 : user.getStatus());
            ps.setString(6, user.getCreatedAt() == null ? LocalDateTime.now().format(FMT) : user.getCreatedAt());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) user.setId(keys.getLong(1));
            }
            return user;
        } catch (SQLException e) {
            throw new IllegalStateException("新增用户失败：" + e.getMessage(), e);
        }
    }

    @Override
    public SysUser update(long id, Map<String, Object> patch) {
        if (patch.isEmpty()) return findById(id);
        // 白名单拼接，字段来自代码常量而非请求，杜绝 SQL 注入
        List<String> allowed = Arrays.asList("real_name", "role_code", "status", "password");
        StringBuilder sql = new StringBuilder("UPDATE sys_user SET ");
        List<Object> args = new ArrayList<>();
        for (String key : allowed) {
            if (!patch.containsKey(key)) continue;
            if (args.size() > 0) sql.append(", ");
            sql.append(key).append(" = ?");
            args.add(patch.get(key));
        }
        sql.append(" WHERE id = ?");
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int i = 1;
            for (Object v : args) ps.setObject(i++, v);
            ps.setLong(i, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("修改用户失败：" + e.getMessage(), e);
        }
        return findById(id);
    }

    @Override
    public void disable(long id) {
        try (Connection c = connection();
             PreparedStatement ps = c.prepareStatement("UPDATE sys_user SET status = 0 WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("停用用户失败：" + e.getMessage(), e);
        }
    }

    @Override
    public List<SysRole> findAllRoles() {
        String sql = "SELECT role_id, role_code, role_name FROM sys_role ORDER BY role_id";
        List<SysRole> out = new ArrayList<>();
        try (Connection c = connection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) out.add(SysRole.of(rs.getLong("role_id"), rs.getString("role_code"), rs.getString("role_name")));
        } catch (SQLException e) {
            throw new IllegalStateException("查询角色失败：" + e.getMessage(), e);
        }
        return out;
    }

    private static SysUser map(ResultSet rs) throws SQLException {
        return new SysUser(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("password"),
                rs.getString("real_name"),
                rs.getString("role_code"),
                rs.getInt("status"),
                rs.getString("created_at"));
    }
}
