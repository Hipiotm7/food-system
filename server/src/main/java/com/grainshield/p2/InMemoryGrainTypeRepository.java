package com.grainshield.p2;

import com.grainshield.common.DemoDataStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * P2 品种基础资料 · 范曦蓓（交付）／整合人陈硕（数据源统一）
 *
 * 内存实现：委托 common/DemoDataStore，保证品种管理页、出入库下拉与
 * 看板 CSV 使用的是同一份品种数据（整合前 MockStore 与 P5 快照并不相通）。
 */
@Repository
@ConditionalOnProperty(name = "grainshield.p2.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryGrainTypeRepository implements GrainTypeRepository {

    private final DemoDataStore store;

    public InMemoryGrainTypeRepository(DemoDataStore store) {
        this.store = store;
    }

    @Override
    public List<GrainType> findAll() {
        List<GrainType> out = new ArrayList<>();
        for (Map<String, Object> row : store.listGrainTypes()) {
            out.add(map(row));
        }
        return out;
    }

    @Override
    public GrainType findById(long id) {
        for (Map<String, Object> row : store.listGrainTypes()) {
            Object value = row.get("id");
            if (value instanceof Number && ((Number) value).longValue() == id) {
                return map(row);
            }
        }
        return null;
    }

    @Override
    public GrainType insert(String grainTypeName) {
        return map(store.insertGrainType(grainTypeName));
    }

    @Override
    public GrainType update(long id, String grainTypeName) {
        return map(store.updateGrainType(id, grainTypeName));
    }

    @Override
    public boolean existsName(String grainTypeName, Long excludeId) {
        return store.grainTypeNameExists(grainTypeName, excludeId);
    }

    private static GrainType map(Map<String, Object> row) {
        GrainType t = new GrainType();
        Object id = row.get("id");
        t.setId(id instanceof Number ? ((Number) id).longValue() : null);
        Object name = row.get("grain_type_name");
        t.setGrainTypeName(name == null ? null : String.valueOf(name));
        Object createdAt = row.get("created_at");
        t.setCreatedAt(createdAt == null ? null : String.valueOf(createdAt));
        return t;
    }
}
