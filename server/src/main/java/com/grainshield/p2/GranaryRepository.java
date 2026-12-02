package com.grainshield.p2;

import java.util.List;

/**
 * 粮仓持久化接口。memory / jdbc 两套实现由 grainshield.p2.storage 开关选择，
 * Controller 与 Service 只依赖本接口，页面和契约都不用感知底层是内存还是 MySQL。
 */
public interface GranaryRepository {

    /** 条件查询：keyword 同时模糊匹配编号与名称；granaryCode / name 为契约里的独立筛选参数 */
    List<Granary> findAll(String keyword, String granaryCode, String name);

    Granary findById(long id);

    Granary insert(Granary granary);

    Granary update(long id, Granary granary);

    void delete(long id);

    /** 编号唯一校验；excludeId 为修改时排除自身 */
    boolean existsCode(String granaryCode, Long excludeId);

    /** 该粮仓当前库存合计（吨），删除前做「有库存禁止删除」判断 */
    double stockOf(long granaryId);
}
