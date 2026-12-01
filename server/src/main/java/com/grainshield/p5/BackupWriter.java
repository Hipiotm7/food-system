package com.grainshield.p5;

/**
 * P5 备份落盘策略。
 *
 * 为什么抽接口：备份要做到「真的有一个文件」，
 * 但内存演示模式（没装 MySQL）没有库可导，此时写一份快照文件即可说明流程；
 * 接真库后换成 SQL 导出，Controller 与 Service 不用改。
 */
public interface BackupWriter {

    /**
     * 执行一次备份并落盘。
     *
     * @return 产物（文件、日志路径、字节数）
     * @throws IllegalStateException 落盘失败（磁盘/权限/数据库异常）
     */
    BackupArtifact write();
}
