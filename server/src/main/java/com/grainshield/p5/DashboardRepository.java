package com.grainshield.p5;

import java.util.List;
import java.util.Map;

/**
 * P5 首页看板与备份 · 王润泽 —— 仓储接口
 *
 * 只放「取数」与「写日志」两类操作，业务规则全部在 DashboardService。
 * 两个实现：
 *   InMemoryDashboardRepository  内存演示数据（默认，零依赖，启动即演示）
 *   JdbcDashboardRepository      MySQL 真库（grainshield.p5.storage=jdbc）
 *
 * 这样写的原因：看板不自己造数据，只读「台账 / 库存 / 环境 / 备份」四张表的口径。
 * memory 模式下四个功能包共享 common.DemoDataStore（同一份基线），看板数字与页面操作实时联动；
 * 接真库后走聚合 SQL，看板不用改一行业务代码。
 */
public interface DashboardRepository {

    /** 粮仓台账条数（对应 granary 表） */
    int countGranaries();

    /** 库存总量，单位吨（inventory.quantity 求和） */
    double inventoryTotal();

    /**
     * 库存明细，供 CSV 导出与看板核对。
     * 每行字段：granary_code / granary_name / grain_type / quantity / min_quantity / updated_at
     *
     * 看板的「库存预警条数」也从这份明细算（min_quantity > 0 且 quantity < min_quantity），
     * 不单独再写一条 COUNT SQL —— 保证看板数字与导出报表永远是同一口径。
     */
    List<Map<String, Object>> inventoryRows();

    /** 环境记录条数（env_data） */
    int countEnvRecords();

    /** 最近 N 条温湿度记录，按时间正序返回；字段 recorded_at / temperature / humidity */
    List<Map<String, Object>> recentEnvTrend(int limit);

    /** 温湿度超限告警条数（加分功能 G-01 的数据来源） */
    int countEnvAlarms(double temperatureMax, double humidityMax);

    /** 备份次数 */
    int countBackups();

    /** 备份日志列表，最新在前；字段 id / file_path / size / operator_id / created_at */
    List<Map<String, Object>> listBackupLogs();

    /** 写入一条备份日志并返回落库后的记录 */
    Map<String, Object> insertBackupLog(String filePath, long size, Long operatorId);
}
