package com.grainshield.p2;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * P2 粮仓台账 + 品种管理 · 范曦蓓（整合人陈硕按 p1/p4 样板补齐实现）—— 仓储接口
 *
 * 两个实现靠 application.yml 的 grainshield.p2.storage 开关切换，与 P1/P3/P4/P5 一致：
 *   InMemoryGranaryRepository  内存演示数据（默认，零依赖，clone 即跑）
 *   JdbcGranaryRepository      MySQL 真库（storage=jdbc，走 granary / grain_type 两张表）
 *
 * 业务层只依赖本接口，字段名与 openapi.yaml / db/schema.sql 完全一致（snake_case）。
 */
public interface GranaryRepository {

    /** 粮仓列表，keyword 匹配名称或编号 */
    List<Map<String, Object>> listGranaries(String keyword);

    /** 按主键取回，未找到返回 null */
    Map<String, Object> findGranaryById(long id);

    /** 编号是否已存在；excludeId 非空时排除自身（更新场景） */
    boolean granaryCodeExists(String granaryCode, Long excludeId);

    /** 该粮仓是否存在库存记录（F-03：有库存禁删） */
    boolean hasInventory(long granaryId);

    Map<String, Object> insertGranary(String granaryCode, String name, String address,
                                      BigDecimal capacity, Long keeperId);

    /** 白名单字段（granary_code/name/address/capacity/keeper_id）替换更新 */
    Map<String, Object> updateGranary(long id, Map<String, Object> patch);

    void deleteGranary(long id);

    /** 品种列表（出入库登记下拉数据源） */
    List<Map<String, Object>> listGrainTypes();

    /** 品种名称是否已存在；excludeId 非空时排除自身 */
    boolean grainTypeNameExists(String grainTypeName, Long excludeId);

    Map<String, Object> insertGrainType(String grainTypeName);

    Map<String, Object> updateGrainType(long id, String grainTypeName);
}
