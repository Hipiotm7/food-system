package com.grainshield.p3;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * P3 出入库与库存 · 阮宇翔 —— 仓储接口
 *
 * 业务规则（数量校验、库存不足拦截、预警口径）在 InventoryService；
 * 这里只放取数与「库存变动 + 单据落库」的原子写操作。
 *
 * 两个实现，靠 application.yml 的 grainshield.p3.storage 开关切换：
 *   InMemoryInventoryRepository  内存演示数据（默认，没装 MySQL 也能跑全链路）
 *   JdbcInventoryRepository      MySQL 真库（storage=jdbc，重启后数据仍在）
 *
 * 这样设计的原因：P1、P5 都是这个模式。本机没装 MySQL 的组员 clone 下来
 * 默认走内存实现，mvn spring-boot:run 必定能启动、能演示；需要真实落库时
 * 只改一个开关 + 连接参数，Controller 和业务代码一行都不用动。
 */
public interface InventoryRepository {

    /** 粮仓是否存在（P2 的 granary 表） */
    boolean granaryExists(long granaryId);

    Map<String, Object> findInbound(long id);

    Map<String, Object> findOutbound(long id);

    /** 单据查询：按粮仓 / 品种 / 日期区间过滤，最新在前（一期不分页） */
    List<Map<String, Object>> listOrders(String table, Map<String, Object> q);

    List<Map<String, Object>> listInventory();

    List<Map<String, Object>> listInventoryByGranary(long granaryId);

    Map<String, Object> findInventoryRow(long granaryId, String grainType);

    /** 库存预警：min_quantity > 0 且 quantity < min_quantity；等于阈值不预警 */
    List<Map<String, Object>> listWarnings();

    /**
     * 入库原子写：补库存行 → 加数量 → 写入库单，同一事务。
     * 返回落库后的入库单。
     */
    Map<String, Object> commitInbound(String orderNo, long granaryId, String grainType,
                                      BigDecimal qty, long operatorId);

    /**
     * 出库原子写：查库存 → 不足则抛 BizException → 原子扣减 → 写出库单，同一事务。
     * 抛出 com.grainshield.common.BizException，消息含当前库存与本次数量。
     */
    Map<String, Object> commitOutbound(String orderNo, long granaryId, String grainType,
                                       BigDecimal qty, long operatorId);

    /** 设置最低库存阈值（真实落库，重启后仍保留） */
    Map<String, Object> commitThreshold(long granaryId, String grainType, BigDecimal min);
}
