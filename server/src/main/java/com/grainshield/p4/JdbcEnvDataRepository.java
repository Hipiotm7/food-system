package com.grainshield.p4;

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
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * P4 环境数据 · 柳萤（由高兴按主仓约定改造）—— MySQL 仓储实现
 *
 * 启用方式（application.yml）：
 *   grainshield:
 *     p4:
 *       storage: jdbc
 *       jdbc-url: jdbc:mysql://localhost:3306/grain_shield?...
 *       jdbc-username: root
 *       jdbc-password: root
 * 并先导入 db/schema.sql → db/demo_data.sql（env_data 表）。
 *
 * 与 P1 / P3 / P5 一致用原生 JDBC（DriverManager + @Value 读连接参数），
 * 不依赖 spring.datasource：没装 MySQL 的组员用默认 memory 实现时启动完全无感；
 * 打开 storage=jdbc 才连真库，Controller / Service 不用动。
 *
 * 对应老师测试场景：重启服务后数据仍可查询 —— 数据落在 env_data 表，不在内存。
 */
@Repository
@ConditionalOnProperty(name = "grainshield.p4.storage", havingValue = "jdbc")
public class JdbcEnvDataRepository implements EnvDataRepository {

    private static final String COLUMNS =
            "id, granary_id, temperature, humidity, pest_level, recorded_at";

    @Value("${grainshield.p4.jdbc-url:jdbc:mysql://localhost:3306/grain_shield?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false}")
    private String jdbcUrl;

    @Value("${grainshield.p4.jdbc-username:root}")
    private String jdbcUsername;

    @Value("${grainshield.p4.jdbc-password:root}")
    private String jdbcPassword;

    private Connection connection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, jdbcUsername, jdbcPassword);
    }

    private EnvData map(ResultSet rs) throws SQLException {
        EnvData e = new EnvData();
        e.setId(rs.getLong("id"));
        e.setGranary_id(rs.getLong("granary_id"));
        e.setTemperature(rs.getBigDecimal("temperature"));
        e.setHumidity(rs.getBigDecimal("humidity"));
        e.setPest_level(rs.getString("pest_level"));
        Timestamp ts = rs.getTimestamp("recorded_at");
        e.setRecorded_at(ts == null ? null : ts.toLocalDateTime());
        return e;
    }

    @Override
    public boolean granaryExists(long granaryId) {
        String sql = "SELECT COUNT(*) FROM granary WHERE id = ?";
        try (Connection conn = connection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, granaryId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            throw new BizException(500, "粮仓查询失败：" + e.getMessage());
        }
    }

    @Override
    public boolean exists(Long granaryId, LocalDateTime recordedAt) {
        String sql = "SELECT COUNT(*) FROM env_data WHERE granary_id = ? AND recorded_at = ?";
        try (Connection conn = connection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, granaryId);
            ps.setTimestamp(2, Timestamp.valueOf(recordedAt));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            throw new BizException(500, "环境数据查询失败：" + e.getMessage());
        }
    }

    @Override
    public long insert(EnvData data) {
        String sql = "INSERT INTO env_data (granary_id, temperature, humidity, pest_level, recorded_at) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = connection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, data.getGranary_id());
            ps.setBigDecimal(2, data.getTemperature());
            ps.setBigDecimal(3, data.getHumidity());
            ps.setString(4, data.getPest_level());
            ps.setTimestamp(5, Timestamp.valueOf(data.getRecorded_at()));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
            throw new BizException(500, "插入环境数据后未获取到主键");
        } catch (SQLException e) {
            throw new BizException(500, "环境数据保存失败：" + e.getMessage());
        }
    }

    @Override
    public EnvData findById(long id) {
        String sql = "SELECT " + COLUMNS + " FROM env_data WHERE id = ?";
        try (Connection conn = connection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (SQLException e) {
            throw new BizException(500, "环境数据查询失败：" + e.getMessage());
        }
    }

    @Override
    public List<EnvData> query(Long granaryId, LocalDateTime start, LocalDateTime endExclusive) {
        StringBuilder sql = new StringBuilder("SELECT " + COLUMNS + " FROM env_data WHERE 1 = 1");
        List<Object> args = new ArrayList<Object>();
        if (granaryId != null) {
            sql.append(" AND granary_id = ?");
            args.add(granaryId);
        }
        if (start != null) {
            sql.append(" AND recorded_at >= ?");
            args.add(Timestamp.valueOf(start));
        }
        if (endExclusive != null) {
            sql.append(" AND recorded_at < ?");
            args.add(Timestamp.valueOf(endExclusive));
        }
        sql.append(" ORDER BY recorded_at DESC, id DESC");
        return queryList(sql.toString(), args);
    }

    @Override
    public List<EnvData> findAlarms(BigDecimal tempLimit, BigDecimal humidityLimit) {
        String sql = "SELECT " + COLUMNS + " FROM env_data "
                + "WHERE temperature > ? OR humidity > ? "
                + "ORDER BY recorded_at DESC, id DESC";
        List<Object> args = new ArrayList<Object>();
        args.add(tempLimit);
        args.add(humidityLimit);
        return queryList(sql, args);
    }

    private List<EnvData> queryList(String sql, List<Object> args) {
        try (Connection conn = connection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < args.size(); i++) {
                ps.setObject(i + 1, args.get(i));
            }
            List<EnvData> out = new ArrayList<EnvData>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(map(rs));
                }
            }
            return out;
        } catch (SQLException e) {
            throw new BizException(500, "环境数据查询失败：" + e.getMessage());
        }
    }
}
