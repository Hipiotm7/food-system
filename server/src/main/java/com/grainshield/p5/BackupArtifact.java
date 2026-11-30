package com.grainshield.p5;

import java.io.File;

/**
 * P5 备份产物：落盘文件 + 写进 backup_log 的相对路径 + 字节数。
 * 用一个小类而不是 Map，是为了让 DashboardService 只能拿到该拿的三个值。
 */
public class BackupArtifact {

    private final String logPath;
    private final File file;
    private final long size;

    public BackupArtifact(String logPath, File file, long size) {
        this.logPath = logPath;
        this.file = file;
        this.size = size;
    }

    /** 写进 backup_log.file_path 的值，形如 backups/grain_shield_20261130_200000.sql */
    public String getLogPath() {
        return logPath;
    }

    public File getFile() {
        return file;
    }

    public long getSize() {
        return size;
    }
}
