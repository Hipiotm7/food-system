package com.grainshield.p3;

import com.grainshield.common.DemoDataStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * P3 出入库与库存 · 阮宇翔 —— 内存仓储（默认实现）
 *
 * 数据全部委托 common.DemoDataStore（与 P2/P4/P5 共享同一份内存基线，
 * 口径 = db/demo_data.sql）。整合前本类自带一份粮仓 / 库存，
 * 导致 P2 新建的粮仓这里看不见、入库被「粮仓不存在」拦截；委托统一数据仓后，
 * 新建粮仓立即可入库，看板 / 预警 / CSV 同步联动。
 * storage=jdbc 时让位给 JdbcInventoryRepository，业务代码不动。
 */
@Repository
@ConditionalOnProperty(name = "grainshield.p3.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryInventoryRepository implements InventoryRepository {

    private final DemoDataStore store;

    public InMemoryInventoryRepository(DemoDataStore store) {
        this.store = store;
    }

    @Override
    public boolean granaryExists(long granaryId) {
        return store.granaryExists(granaryId);
    }

    @Override
    public Map<String, Object> findInbound(long id) {
        return store.findInbound(id);
    }

    @Override
    public Map<String, Object> findOutbound(long id) {
        return store.findOutbound(id);
    }

    @Override
    public List<Map<String, Object>> listOrders(String table, Map<String, Object> q) {
        return store.listOrders(table, q);
    }

    @Override
    public List<Map<String, Object>> listInventory() {
        return store.listInventory();
    }

    @Override
    public List<Map<String, Object>> listInventoryByGranary(long granaryId) {
        return store.listInventoryByGranary(granaryId);
    }

    @Override
    public Map<String, Object> findInventoryRow(long granaryId, String grainType) {
        return store.findInventoryRow(granaryId, grainType);
    }

    @Override
    public List<Map<String, Object>> listWarnings() {
        return store.listWarnings();
    }

    @Override
    public Map<String, Object> commitInbound(String orderNo, long granaryId, String grainType,
                                              BigDecimal qty, long operatorId) {
        return store.commitInbound(orderNo, granaryId, grainType, qty, operatorId);
    }

    @Override
    public Map<String, Object> commitOutbound(String orderNo, long granaryId, String grainType,
                                               BigDecimal qty, long operatorId) {
        return store.commitOutbound(orderNo, granaryId, grainType, qty, operatorId);
    }

    @Override
    public Map<String, Object> commitThreshold(long granaryId, String grainType, BigDecimal min) {
        return store.commitThreshold(granaryId, grainType, min);
    }
}
