package com.grainshield.p4;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * P4 环境数据仓储接口 · 柳萤（由高兴按主仓约定改造）
 *
 * 两个实现靠 application.yml 的 grainshield.p4.storage 开关切换，
 * 与 P1 / P3 / P5 完全一致：
 *   InMemoryEnvDataRepository  内存演示数据（默认，零依赖，clone 即跑）
 *   JdbcEnvDataRepository      MySQL 真库（storage=jdbc，重启后数据仍在）
 *
 * 业务层只依赖本接口，不碰 JdbcTemplate / spring.datasource，
 * 因此没装 MySQL 的电脑默认启动完全无感。
 */
public interface EnvDataRepository {

    /** 粮仓是否存在（整合阶段补：防止给台账里没有的仓录入环境数据） */
    boolean granaryExists(long granaryId);

    /** 同一粮仓同一记录时间是否已存在（契约：重复项给出提示） */
    boolean exists(Long granaryId, LocalDateTime recordedAt);

    /** 插入一条并返回自增主键 */
    long insert(EnvData data);

    /** 按主键取回，未找到返回 null */
    EnvData findById(long id);

    /** 按粮仓 + 日期区间查询；start 含、endExclusive 不含，均可为 null */
    List<EnvData> query(Long granaryId, LocalDateTime start, LocalDateTime endExclusive);

    /** 温湿度超限告警列表（阈值由调用方传入，默认来自 application.yml） */
    List<EnvData> findAlarms(BigDecimal tempLimit, BigDecimal humidityLimit);
}
