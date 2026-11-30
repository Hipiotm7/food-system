package com.grainshield.p5;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * P5 首页看板与备份 · 王润泽
 *
 * 真实备份落盘：把 grain_shield 库导出成可直接恢复的 .sql 文件。
 *
 * 不用 mysqldump.exe 的原因：它不在 PATH 里、依赖 MySQL 安装路径，
 * 换台电脑就失效；这里用 JDBC 读 information_schema + SELECT *，
 * 自己生成 DROP/CREATE/INSERT，只依赖已经在用的 JDBC 驱动。
 *
 * 生成的 SQL 可用 mysql 客户端恢复：
 *   mysql -u root -p grain_shield < backups/grain_shield_20261130_200000.sql
 *
 * 与第五章「增量备份 / 定时备份」的区别：这里是**一期的手动全量备份**，
 * 增量与自动化明确属于二期，不进本期代码。
 */
@Component
@ConditionalOnProperty(name = "grainshield.p5.storage", havingValue = "jdbc")
public class SqlDumpBackupWriter implements BackupWriter {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");
    private static final DateTimeFormatter SQL_TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int ROWS_PER_INSERT = 200;

    @Value("${grainshield.p5.jdbc-url:jdbc:mysql://127.0.0.1:3306/grain_shield?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false}")
    private String jdbcUrl;

    @Value("${grainshield.p5.jdbc-username:root}")
    private String jdbcUsername;

    @Value("${grainshield.p5.jdbc-password:root}")
    private String jdbcPassword;

    @Value("${grainshield.p5.backup-dir:backups}")
    private String backupDir;

    @Override
    public BackupArtifact write() {
        File dir = new File(backupDir);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("备份目录创建失败：" + dir.getAbsolutePath());
        }
        String base = "grain_shield_" + LocalDateTime.now().format(TS);
        File out = new File(dir, base + ".sql");
        int n = 2;
        while (out.exists()) { // 同一毫秒内连点两次也不覆盖已有备份
            out = new File(dir, base + "_" + n + ".sql");
            n++;
        }

        try (Connection c = DriverManager.getConnection(jdbcUrl, jdbcUsername, jdbcPassword);
             BufferedWriter w = Files.newBufferedWriter(out.toPath(), StandardCharsets.UTF_8)) {

            w.write("-- Grain Shield 一期 · 数据库备份\n");
            w.write("-- 生成时间：" + LocalDateTime.now().format(SQL_TS) + "\n");
            w.write("-- 来源库：" + c.getCatalog() + "\n");
            w.write("-- 恢复：mysql -u root -p " + c.getCatalog() + " < " + out.getName() + "\n\n");
            w.write("SET NAMES utf8mb4;\n\n");

            for (String table : listTables(c)) {
                w.write("-- ---------------------------- " + table + " ----------------------------\n");
                w.write("DROP TABLE IF EXISTS `" + table + "`;\n");
                w.write(showCreateTable(c, table) + ";\n\n");
                writeInserts(c, table, w);
                w.write("\n");
            }
        } catch (IOException | SQLException e) {
            throw new IllegalStateException("备份失败：" + e.getMessage(), e);
        }

        String dirName = dir.getName().isEmpty() ? "." : dir.getName();
        return new BackupArtifact(dirName + "/" + out.getName(), out, out.length());
    }

    private List<String> listTables(Connection c) throws SQLException {
        List<String> tables = new ArrayList<>();
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SHOW FULL TABLES WHERE Table_type = 'BASE TABLE'")) {
            while (rs.next()) tables.add(rs.getString(1));
        }
        return tables;
    }

    private String showCreateTable(Connection c, String table) throws SQLException {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SHOW CREATE TABLE `" + table + "`")) {
            if (!rs.next()) throw new SQLException("取不到建表语句：" + table);
            return rs.getString(2);
        }
    }

    private void writeInserts(Connection c, String table, BufferedWriter w) throws SQLException, IOException {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM `" + table + "`")) {
            ResultSetMetaData md = rs.getMetaData();
            int cols = md.getColumnCount();

            StringBuilder head = new StringBuilder("INSERT INTO `" + table + "` (");
            for (int i = 1; i <= cols; i++) {
                if (i > 1) head.append(", ");
                head.append('`').append(md.getColumnLabel(i)).append('`');
            }
            head.append(") VALUES\n");

            StringBuilder batch = new StringBuilder();
            int rows = 0;
            while (rs.next()) {
                if (rows == 0) batch.append(head);
                else batch.append(",\n");
                batch.append('(');
                for (int i = 1; i <= cols; i++) {
                    if (i > 1) batch.append(", ");
                    batch.append(literal(rs.getObject(i)));
                }
                batch.append(')');
                rows++;
                if (rows >= ROWS_PER_INSERT) {
                    batch.append(";\n");
                    w.write(batch.toString());
                    batch.setLength(0);
                    rows = 0;
                }
            }
            if (rows > 0) {
                batch.append(";\n");
                w.write(batch.toString());
            }
            if (rows == 0) w.write("-- （空表）\n");
        }
    }

    /** 把 JDBC 取到的值转成 MySQL 字面量，字符串做引号与反斜杠转义，NULL 写 NULL */
    private static String literal(Object v) {
        if (v == null) return "NULL";
        if (v instanceof Number || v instanceof Boolean) return v.toString();
        if (v instanceof byte[]) return "0x" + hex((byte[]) v);
        if (v instanceof Timestamp) return "'" + ((Timestamp) v).toLocalDateTime().format(SQL_TS) + "'";
        if (v instanceof LocalDateTime) return "'" + ((LocalDateTime) v).format(SQL_TS) + "'";
        if (v instanceof LocalDate || v instanceof LocalTime) return "'" + v + "'";
        if (v instanceof java.util.Date) {
            return "'" + new Timestamp(((java.util.Date) v).getTime()).toLocalDateTime().format(SQL_TS) + "'";
        }
        String s = v.toString().replace("\\", "\\\\").replace("'", "''");
        return "'" + s + "'";
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) sb.append(String.format("%02X", b));
        return sb.toString();
    }
}
