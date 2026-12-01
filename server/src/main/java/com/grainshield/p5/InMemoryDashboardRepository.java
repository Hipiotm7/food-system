package com.grainshield.p5;

import com.grainshield.common.DemoDataStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * P5 首页看板与备份 · 王润泽 —— 内存仓储（默认实现）
 *
 * 数据委托 common.DemoDataStore：与 P2 台账 / P3 库存 / P4 环境共享同一份内存基线
 * （口径 = db/demo_data.sql）。整合前本类自带一套「城东一号仓 + 3 条环境数据」，
 * 与 P2/P3 的数据互相看不见 —— 页面入了库、建了仓，看板数字纹丝不动；
 * 现在看板 7 个数字全部实时反映各页面的操作结果（这正是看板该有的样子）。
 * storage=jdbc 时让位给 JdbcDashboardRepository（聚合 SQL），业务代码不动。
 */
@Repository
@ConditionalOnProperty(name = "grainshield.p5.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryDashboardRepository implements DashboardRepository {

    private final DemoDataStore store;

    public InMemoryDashboardRepository(DemoDataStore store) {
        this.store = store;
    }

    @Override
    public int countGranaries() {
        return store.countGranaries();
    }

    @Override
    public double inventoryTotal() {
        return store.inventoryTotal();
    }

    @Override
    public List<Map<String, Object>> inventoryRows() {
        return store.inventoryViewRows();
    }

    @Override
    public int countEnvRecords() {
        return store.countEnvRecords();
    }

    @Override
    public List<Map<String, Object>> recentEnvTrend(int limit) {
        return new ArrayList<Map<String, Object>>(store.recentEnvTrend(limit));
    }

    @Override
    public int countEnvAlarms(double temperatureMax, double humidityMax) {
        return store.countEnvAlarms(temperatureMax, humidityMax);
    }

    @Override
    public int countBackups() {
        return store.countBackups();
    }

    @Override
    public List<Map<String, Object>> listBackupLogs() {
        return store.listBackupLogs();
    }

    @Override
    public Map<String, Object> insertBackupLog(String filePath, long size, Long operatorId) {
        return store.insertBackupLog(filePath, size, operatorId);
    }
}
