package com.grainshield.p2;

import com.grainshield.common.DemoDataStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * P2 粮仓台账 + 品种管理 —— 内存仓储（默认实现）
 *
 * 数据全部委托 common.DemoDataStore（全包共享的统一内存数据源）：
 * 在默认 memory 模式下，这里新增的粮仓会被 P3 的入库校验看见、
 * 被 P5 的看板计数看见，全链路数字联动，不再各说各话。
 * storage=jdbc 时本实现让位给 JdbcGranaryRepository，业务代码不动。
 */
@Repository
@ConditionalOnProperty(name = "grainshield.p2.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryGranaryRepository implements GranaryRepository {

    private final DemoDataStore store;

    public InMemoryGranaryRepository(DemoDataStore store) {
        this.store = store;
    }

    @Override
    public List<Map<String, Object>> listGranaries(String keyword) {
        return store.listGranaries(keyword);
    }

    @Override
    public Map<String, Object> findGranaryById(long id) {
        return store.findGranary(id);
    }

    @Override
    public boolean granaryCodeExists(String granaryCode, Long excludeId) {
        return store.granaryCodeExists(granaryCode, excludeId);
    }

    @Override
    public boolean hasInventory(long granaryId) {
        return store.hasInventory(granaryId);
    }

    @Override
    public Map<String, Object> insertGranary(String granaryCode, String name, String address,
                                             BigDecimal capacity, Long keeperId) {
        return store.insertGranary(granaryCode, name, address, capacity, keeperId);
    }

    @Override
    public Map<String, Object> updateGranary(long id, Map<String, Object> patch) {
        return store.updateGranary(id, patch);
    }

    @Override
    public void deleteGranary(long id) {
        store.deleteGranary(id);
    }

    @Override
    public List<Map<String, Object>> listGrainTypes() {
        return store.listGrainTypes();
    }

    @Override
    public boolean grainTypeNameExists(String grainTypeName, Long excludeId) {
        return store.grainTypeNameExists(grainTypeName, excludeId);
    }

    @Override
    public Map<String, Object> insertGrainType(String grainTypeName) {
        return store.insertGrainType(grainTypeName);
    }

    @Override
    public Map<String, Object> updateGrainType(long id, String grainTypeName) {
        return store.updateGrainType(id, grainTypeName);
    }
}
