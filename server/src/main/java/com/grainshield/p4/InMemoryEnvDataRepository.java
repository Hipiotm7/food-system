package com.grainshield.p4;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * P4 环境数据 · 柳萤（由高兴按主仓约定改造）—— 内存仓储（默认实现）
 *
 * 默认启用（grainshield.p4.storage 未配置或 =memory）。预置数据与 db/demo_data.sql
 * 的 20 条 env_data 完全一致；其中 (1, 21.0, 66.8) 湿度 66.8 > 65，
 * 打开页面就能看到超限告警，不需要先连 MySQL。
 *
 * 任何人 clone 仓库后不装 MySQL 也能启动、演示录入 / 查询 / 批量导入 / 告警全链路。
 * 需要真实落库时把 grainshield.p4.storage 改为 jdbc，本实现自动让位，
 * Controller 与 Service 一行不用动。
 */
@Repository
@ConditionalOnProperty(name = "grainshield.p4.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryEnvDataRepository implements EnvDataRepository {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final Comparator<EnvData> NEWEST_FIRST = new Comparator<EnvData>() {
        @Override
        public int compare(EnvData a, EnvData b) {
            int c = b.getRecorded_at().compareTo(a.getRecorded_at());
            return c != 0 ? c : Long.compare(b.getId(), a.getId());
        }
    };

    private final List<EnvData> rows = new ArrayList<EnvData>();
    private final AtomicLong seq = new AtomicLong(100);

    public InMemoryEnvDataRepository() {
        // 与 db/demo_data.sql INSERT INTO env_data 逐行一致
        seed(1, "18.5", "62.0", "none", "2026-11-24 09:00:00");
        seed(1, "19.1", "63.5", "none", "2026-11-25 09:00:00");
        seed(1, "20.3", "65.0", "low", "2026-11-26 09:00:00");
        seed(1, "19.8", "64.2", "none", "2026-11-27 09:00:00");
        seed(1, "21.0", "66.8", "low", "2026-11-28 09:00:00");
        seed(1, "20.5", "65.5", "none", "2026-11-29 09:00:00");
        seed(1, "19.6", "63.9", "none", "2026-11-30 09:00:00");
        seed(2, "17.8", "60.5", "none", "2026-11-24 09:00:00");
        seed(2, "18.2", "61.0", "none", "2026-11-25 09:00:00");
        seed(2, "18.9", "62.3", "none", "2026-11-26 09:00:00");
        seed(2, "19.4", "63.1", "low", "2026-11-27 09:00:00");
        seed(2, "20.1", "64.0", "none", "2026-11-28 09:00:00");
        seed(2, "19.7", "62.8", "none", "2026-11-29 09:00:00");
        seed(2, "18.6", "61.4", "none", "2026-11-30 09:00:00");
        seed(3, "16.9", "58.0", "none", "2026-11-26 09:00:00");
        seed(3, "17.5", "59.2", "none", "2026-11-27 09:00:00");
        seed(3, "18.1", "60.8", "none", "2026-11-28 09:00:00");
        seed(3, "17.8", "60.1", "medium", "2026-11-29 09:00:00");
        seed(3, "18.4", "61.5", "low", "2026-11-30 09:00:00");
        seed(3, "17.2", "59.6", "none", "2026-11-30 14:00:00");
    }

    private void seed(long granaryId, String temp, String humidity, String pestLevel, String time) {
        rows.add(new EnvData(seq.incrementAndGet(), granaryId,
                new BigDecimal(temp), new BigDecimal(humidity), pestLevel,
                LocalDateTime.parse(time, FMT)));
    }

    @Override
    public synchronized boolean exists(Long granaryId, LocalDateTime recordedAt) {
        for (EnvData e : rows) {
            if (e.getGranary_id().equals(granaryId) && e.getRecorded_at().equals(recordedAt)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public synchronized long insert(EnvData data) {
        long id = seq.incrementAndGet();
        EnvData saved = data.copy();
        saved.setId(id);
        rows.add(saved);
        return id;
    }

    @Override
    public synchronized EnvData findById(long id) {
        for (EnvData e : rows) {
            if (e.getId() == id) {
                return e.copy();
            }
        }
        return null;
    }

    @Override
    public synchronized List<EnvData> query(Long granaryId, LocalDateTime start, LocalDateTime endExclusive) {
        List<EnvData> out = new ArrayList<EnvData>();
        for (EnvData e : rows) {
            if (granaryId != null && !e.getGranary_id().equals(granaryId)) {
                continue;
            }
            if (start != null && e.getRecorded_at().isBefore(start)) {
                continue;
            }
            if (endExclusive != null && !e.getRecorded_at().isBefore(endExclusive)) {
                continue;
            }
            out.add(e.copy());
        }
        Collections.sort(out, NEWEST_FIRST);
        return out;
    }

    @Override
    public synchronized List<EnvData> findAlarms(BigDecimal tempLimit, BigDecimal humidityLimit) {
        List<EnvData> out = new ArrayList<EnvData>();
        for (EnvData e : rows) {
            boolean hot = e.getTemperature() != null && e.getTemperature().compareTo(tempLimit) > 0;
            boolean wet = e.getHumidity() != null && e.getHumidity().compareTo(humidityLimit) > 0;
            if (hot || wet) {
                out.add(e.copy());
            }
        }
        Collections.sort(out, NEWEST_FIRST);
        return out;
    }
}
