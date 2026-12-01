package com.grainshield.p5;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * P5 首页看板与备份 · 王润泽
 *
 * 内存演示模式下的「备份」：没有数据库可导，就把看板当前口径写成一份快照文件。
 * 这样做的好处是——备份流程（落盘 → 记录大小 → 写 backup_log → 页面可见）
 * 在没装 MySQL 的同学电脑上也能完整走通，不会因为环境差异演示不了。
 *
 * 文件名带 snapshot 与 .txt，一眼能看出「这不是可恢复的 SQL 备份」，
 * 避免和真实备份混淆、也避免在报告里把两种备份写成同一种。
 */
@Component
@ConditionalOnProperty(name = "grainshield.p5.storage", havingValue = "memory", matchIfMissing = true)
public class SnapshotBackupWriter implements BackupWriter {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");
    private static final DateTimeFormatter SHOW = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final DashboardRepository repository;
    private final String backupDir;

    public SnapshotBackupWriter(DashboardRepository repository,
                                @Value("${grainshield.p5.backup-dir:backups}") String backupDir) {
        this.repository = repository;
        this.backupDir = backupDir;
    }

    @Override
    public BackupArtifact write() {
        File dir = new File(backupDir);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("备份目录创建失败：" + dir.getAbsolutePath());
        }
        String base = "grain_shield_snapshot_" + LocalDateTime.now().format(TS);
        File out = new File(dir, base + ".txt");
        int n = 2;
        while (out.exists()) { // 同一毫秒内连点两次也不覆盖已有备份
            out = new File(dir, base + "_" + n + ".txt");
            n++;
        }

        List<Map<String, Object>> rows = repository.inventoryRows();
        int warningCount = 0;
        for (Map<String, Object> row : rows) {
            double qty = num(row.get("quantity"));
            double min = num(row.get("min_quantity"));
            if (min > 0 && qty < min) warningCount++;
        }

        try (BufferedWriter w = Files.newBufferedWriter(out.toPath(), StandardCharsets.UTF_8)) {
            w.write("Grain Shield 一期 · 内存模式数据快照\n");
            w.write("生成时间：" + LocalDateTime.now().format(SHOW) + "\n");
            w.write("说明：当前 grainshield.p5.storage=memory，无数据库可导，本文件仅记录看板口径。\n\n");
            w.write("粮仓数：" + repository.countGranaries() + "\n");
            w.write("库存总量（吨）：" + repository.inventoryTotal() + "\n");
            w.write("库存预警条数：" + warningCount + "\n");
            w.write("环境记录数：" + repository.countEnvRecords() + "\n");
            w.write("备份次数：" + repository.countBackups() + "\n\n");
            w.write("库存明细：\n");
            w.write("granary_code,granary_name,grain_type,quantity,min_quantity,updated_at\n");
            for (Map<String, Object> row : rows) {
                w.write(str(row.get("granary_code")) + ','
                        + str(row.get("granary_name")) + ','
                        + str(row.get("grain_type")) + ','
                        + str(row.get("quantity")) + ','
                        + str(row.get("min_quantity")) + ','
                        + str(row.get("updated_at")) + '\n');
            }
        } catch (IOException e) {
            throw new IllegalStateException("快照写入失败：" + e.getMessage(), e);
        }

        String dirName = dir.getName().isEmpty() ? "." : dir.getName();
        return new BackupArtifact(dirName + "/" + out.getName(), out, out.length());
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static double num(Object v) {
        if (v == null) return 0;
        if (v instanceof Number) return ((Number) v).doubleValue();
        try {
            return Double.parseDouble(String.valueOf(v));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
