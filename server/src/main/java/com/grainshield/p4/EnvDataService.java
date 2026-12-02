package com.grainshield.p4;

import com.grainshield.common.BizException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * P4 环境数据 + 温湿度超限告警 · 柳萤（由高兴按主仓约定改造）
 *
 * 业务逻辑层，只依赖 EnvDataRepository 接口。行为对齐 openapi.yaml：
 *   - 录入：粮仓 / 温度 / 湿度必填，虫害等级枚举 none/low/medium/high，缺省 none
 *   - 同粮仓同记录时间不可重复（契约「重复项给出提示」）
 *   - 查询：按粮仓 + 日期区间（含首不含尾），日期格式 yyyy-MM-dd
 *   - 批量：单次最多 20 条，逐条校验，返回成功数 / 失败数 / 失败明细
 *   - 告警：温度或湿度超过阈值即列出（阈值由 Controller 从 application.yml 注入）
 *
 * 用主仓 common.BizException 而不是另起异常类，保证 GlobalExceptionHandler
 * 能把它转成 {code:400, message:...}；用 Java 8 语法（无 record / Set.of / isBlank），
 * 与 server/pom.xml 的 java.version=8 一致。
 */
@Service
public class EnvDataService {

    /** 虫害等级枚举，与 openapi.yaml EnvData.pest_level 保持一致 */
    private static final Set<String> PEST_LEVELS = Collections.unmodifiableSet(
            new HashSet<String>(Arrays.asList("none", "low", "medium", "high")));

    private static final String DEFAULT_PEST_LEVEL = "none";
    private static final int BATCH_LIMIT = 20;
    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final EnvDataRepository repository;

    /** 构造器注入：与 P5 DashboardService 一致，单测可直接 new，不启 Spring 容器 */
    public EnvDataService(EnvDataRepository repository) {
        this.repository = repository;
    }

    public EnvData create(EnvData request) {
        ValidatedData data = validate(request);
        // 整合整改：粮仓必须真实存在（原来只校验 id>0，给不存在的仓也能录数据）
        if (!repository.granaryExists(data.getGranaryId())) {
            throw new BizException(400, "粮仓不存在");
        }
        if (repository.exists(data.getGranaryId(), data.getRecordedAt())) {
            throw new BizException(400, "该粮仓在 " + format(data.getRecordedAt()) + " 已存在环境记录");
        }
        long id = repository.insert(toEntity(data));
        EnvData saved = repository.findById(id);
        if (saved == null) {
            throw new BizException(500, "保存后未查询到环境数据");
        }
        return saved;
    }

    public List<EnvData> query(Long granaryId, String startDate, String endDate) {
        if (granaryId != null && granaryId <= 0) {
            throw new BizException(400, "粮仓参数不正确");
        }
        LocalDateTime start = null;
        LocalDateTime endExclusive = null;
        if (startDate != null && !startDate.trim().isEmpty()) {
            start = parseDate(startDate, "开始日期").atStartOfDay();
        }
        if (endDate != null && !endDate.trim().isEmpty()) {
            endExclusive = parseDate(endDate, "结束日期").plusDays(1).atStartOfDay();
        }
        if (start != null && endExclusive != null && !start.isBefore(endExclusive)) {
            throw new BizException(400, "开始日期不能晚于结束日期");
        }
        return repository.query(granaryId, start, endExclusive);
    }

    public BatchResult batchImport(List<EnvData> requests) {
        if (requests == null || requests.isEmpty()) {
            throw new BizException(400, "批量导入数据不能为空");
        }
        if (requests.size() > BATCH_LIMIT) {
            throw new BizException(400, "单次批量导入最多 " + BATCH_LIMIT + " 条");
        }

        int successCount = 0;
        List<BatchResult.Failure> failures = new ArrayList<BatchResult.Failure>();
        Set<String> batchKeys = new HashSet<String>();

        for (int i = 0; i < requests.size(); i++) {
            EnvData request = requests.get(i);
            int index = i + 1;
            Long granaryId = request == null ? null : request.getGranary_id();
            String rawRecordedAt = request == null || request.getRecorded_at() == null
                    ? "" : format(request.getRecorded_at());
            try {
                ValidatedData data = validate(request);
                if (!repository.granaryExists(data.getGranaryId())) {
                    throw new BizException(400, "粮仓不存在");
                }
                String key = data.getGranaryId() + "@" + data.getRecordedAt();
                if (!batchKeys.add(key)) {
                    throw new BizException(400, "批量导入数据中存在重复的粮仓与记录时间");
                }
                if (repository.exists(data.getGranaryId(), data.getRecordedAt())) {
                    throw new BizException(400, "同一粮仓同一记录时间已存在");
                }
                repository.insert(toEntity(data));
                successCount++;
            } catch (BizException e) {
                failures.add(new BatchResult.Failure(index, granaryId, rawRecordedAt, e.getMessage()));
            } catch (Exception e) {
                failures.add(new BatchResult.Failure(index, granaryId, rawRecordedAt, "保存失败"));
            }
        }
        return new BatchResult(successCount, failures.size(), failures);
    }

    public List<EnvData> alarms(double tempLimit, double humidityLimit) {
        return repository.findAlarms(BigDecimal.valueOf(tempLimit), BigDecimal.valueOf(humidityLimit));
    }

    private EnvData toEntity(ValidatedData data) {
        return new EnvData(null, data.getGranaryId(), data.getTemperature(),
                data.getHumidity(), data.getPestLevel(), data.getRecordedAt());
    }

    private ValidatedData validate(EnvData request) {
        if (request == null) {
            throw new BizException(400, "记录不能为空");
        }
        if (request.getGranary_id() == null || request.getGranary_id() <= 0) {
            throw new BizException(400, "请选择粮仓");
        }
        if (request.getTemperature() == null) {
            throw new BizException(400, "温度不能为空");
        }
        if (request.getHumidity() == null) {
            throw new BizException(400, "湿度不能为空");
        }
        String pestLevel = request.getPest_level();
        if (pestLevel == null || pestLevel.trim().isEmpty()) {
            pestLevel = DEFAULT_PEST_LEVEL;
        }
        pestLevel = pestLevel.trim();
        if (!PEST_LEVELS.contains(pestLevel)) {
            throw new BizException(400, "虫害等级只能是 none/low/medium/high");
        }
        LocalDateTime recordedAt = request.getRecorded_at() == null
                ? LocalDateTime.now().withNano(0)
                : request.getRecorded_at().withNano(0);
        return new ValidatedData(request.getGranary_id(), request.getTemperature(),
                request.getHumidity(), pestLevel, recordedAt);
    }

    private LocalDate parseDate(String value, String fieldName) {
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new BizException(400, fieldName + "格式不正确，应为 yyyy-MM-dd");
        }
    }

    private String format(LocalDateTime dateTime) {
        return dateTime.format(FMT);
    }

    /** Java 8 兼容：原实现用 record（Java 16+），改为普通静态内部类 */
    private static class ValidatedData {
        private final Long granaryId;
        private final BigDecimal temperature;
        private final BigDecimal humidity;
        private final String pestLevel;
        private final LocalDateTime recordedAt;

        ValidatedData(Long granaryId, BigDecimal temperature, BigDecimal humidity,
                      String pestLevel, LocalDateTime recordedAt) {
            this.granaryId = granaryId;
            this.temperature = temperature;
            this.humidity = humidity;
            this.pestLevel = pestLevel;
            this.recordedAt = recordedAt;
        }

        Long getGranaryId() { return granaryId; }
        BigDecimal getTemperature() { return temperature; }
        BigDecimal getHumidity() { return humidity; }
        String getPestLevel() { return pestLevel; }
        LocalDateTime getRecordedAt() { return recordedAt; }
    }
}
