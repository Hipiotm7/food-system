package com.grainshield.p2;

import com.grainshield.common.MockStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * P2 品种基础资料 · 范曦蓓
 * 内存实现：读写 MockStore，保证出入库页面的品种下拉与品种管理页同步。
 */
@Repository
@ConditionalOnProperty(name = "grainshield.p2.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryGrainTypeRepository implements GrainTypeRepository {

    private final MockStore store;

    public InMemoryGrainTypeRepository(MockStore store) {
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
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("grain_type_name", grainTypeName);
        return map(store.createGrainType(body));
    }

    @Override
    public GrainType update(long id, String grainTypeName) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("grain_type_name", grainTypeName);
        return map(store.updateGrainType((int) id, body));
    }

    @Override
    public boolean existsName(String grainTypeName, Long excludeId) {
        for (Map<String, Object> row : store.listGrainTypes()) {
            GrainType t = map(row);
            if (t.getGrainTypeName() != null
                    && t.getGrainTypeName().equals(grainTypeName)
                    && (excludeId == null || !excludeId.equals(t.getId()))) {
                return true;
            }
        }
        return false;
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
