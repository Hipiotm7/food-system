package com.grainshield.p2;

import java.util.List;

/**
 * 品种基础资料持久化接口。
 */
public interface GrainTypeRepository {

    List<GrainType> findAll();

    GrainType findById(long id);

    GrainType insert(String grainTypeName);

    GrainType update(long id, String grainTypeName);

    /** 名称唯一校验；excludeId 为改名时排除自身 */
    boolean existsName(String grainTypeName, Long excludeId);
}
