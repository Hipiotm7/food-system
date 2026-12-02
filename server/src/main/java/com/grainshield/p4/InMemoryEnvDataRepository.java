package com.grainshield.p4;

import com.grainshield.common.DemoDataStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * P4 环境数据 · 柳萤（由高兴按主仓约定改造；数据源由整合人陈硕统一）—— 内存仓储（默认实现）
 *
 * 数据委托 common.DemoDataStore：预置 20 条 env_data 与 db/demo_data.sql 逐行一致，
 * 且与 P3 的库存 / P5 的看板共享同一份内存基线 —— 这里录入一条超限数据，
 * 首页看板的 env_alarm_count 立即 +1（整合前 P5 只读自己的 3 条旧数据，不会变）。
 * storage=jdbc 时让位给 JdbcEnvDataRepository，Controller 与 Service 一行不用动。
 */
@Repository
@ConditionalOnProperty(name = "grainshield.p4.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryEnvDataRepository implements EnvDataRepository {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final DemoDataStore store;

    public InMemoryEnvDataRepository(DemoDataStore store) {
        this.store = store;
    }

    @Override
    public boolean granaryExists(long granaryId) {
        return store.granaryExists(granaryId);
    }

    @Override
    public boolean exists(Long granaryId, LocalDateTime recordedAt) {
        if (granaryId == null || recordedAt == null) {
            return false;
        }
        return store.envExists(granaryId, recordedAt);
    }

    @Override
    public long insert(EnvData data) {
        return store.insertEnv(data.getGranary_id(), data.getTemperature(), data.getHumidity(),
                data.getPest_level(), data.getRecorded_at());
    }

    @Override
    public EnvData findById(long id) {
        return toEnvData(store.findEnv(id));
    }

    @Override
    public List<EnvData> query(Long granaryId, LocalDateTime start, LocalDateTime endExclusive) {
        List<EnvData> out = new ArrayList<EnvData>();
        for (Map<String, Object> row : store.queryEnv(granaryId, start, endExclusive)) {
            out.add(toEnvData(row));
        }
        return out;
    }

    @Override
    public List<EnvData> findAlarms(BigDecimal tempLimit, BigDecimal humidityLimit) {
        List<EnvData> out = new ArrayList<EnvData>();
        for (Map<String, Object> row : store.alarmEnv(
                tempLimit == null ? Double.MAX_VALUE : tempLimit.doubleValue(),
                humidityLimit == null ? Double.MAX_VALUE : humidityLimit.doubleValue())) {
            out.add(toEnvData(row));
        }
        return out;
    }

    /** Map 行（snake_case，与 env_data 表一致）→ EnvData 实体 */
    private static EnvData toEnvData(Map<String, Object> row) {
        if (row == null) {
            return null;
        }
        BigDecimal temperature = row.get("temperature") == null
                ? null : new BigDecimal(String.valueOf(row.get("temperature")));
        BigDecimal humidity = row.get("humidity") == null
                ? null : new BigDecimal(String.valueOf(row.get("humidity")));
        LocalDateTime recordedAt = row.get("recorded_at") == null
                ? null : LocalDateTime.parse(String.valueOf(row.get("recorded_at")), FMT);
        return new EnvData(longOf(row.get("id")), longOf(row.get("granary_id")),
                temperature, humidity, String.valueOf(row.get("pest_level")), recordedAt);
    }

    private static long longOf(Object v) {
        if (v == null) return 0L;
        if (v instanceof Number) return ((Number) v).longValue();
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}
