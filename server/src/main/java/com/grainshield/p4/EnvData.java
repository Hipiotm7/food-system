package com.grainshield.p4;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * P4 环境数据 + 温湿度超限告警 · 柳萤（由高兴按主仓约定改造）
 *
 * 字段名严格对应 openapi.yaml 的 EnvData schema 与 db/schema.sql 的 env_data 表，
 * 全链路 snake_case：granary_id / pest_level / recorded_at。
 * getter 形如 getGranary_id() 是刻意为之：Jackson 原样输出 granary_id，
 * 避免 Java 惯例的 camelCase 与契约字段不一致。
 *
 * recorded_at 统一 yyyy-MM-dd HH:mm:ss（不带 T），与 db/demo_data.sql、
 * 前端表单、批量导入 CSV 三处同口径。
 */
public class EnvData {

    private Long id;
    private Long granary_id;
    private BigDecimal temperature;
    private BigDecimal humidity;
    private String pest_level;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime recorded_at;

    public EnvData() {
    }

    public EnvData(Long id, Long granary_id, BigDecimal temperature, BigDecimal humidity,
                   String pest_level, LocalDateTime recorded_at) {
        this.id = id;
        this.granary_id = granary_id;
        this.temperature = temperature;
        this.humidity = humidity;
        this.pest_level = pest_level;
        this.recorded_at = recorded_at;
    }

    public EnvData copy() {
        return new EnvData(id, granary_id, temperature, humidity, pest_level, recorded_at);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getGranary_id() {
        return granary_id;
    }

    public void setGranary_id(Long granary_id) {
        this.granary_id = granary_id;
    }

    public BigDecimal getTemperature() {
        return temperature;
    }

    public void setTemperature(BigDecimal temperature) {
        this.temperature = temperature;
    }

    public BigDecimal getHumidity() {
        return humidity;
    }

    public void setHumidity(BigDecimal humidity) {
        this.humidity = humidity;
    }

    public String getPest_level() {
        return pest_level;
    }

    public void setPest_level(String pest_level) {
        this.pest_level = pest_level;
    }

    public LocalDateTime getRecorded_at() {
        return recorded_at;
    }

    public void setRecorded_at(LocalDateTime recorded_at) {
        this.recorded_at = recorded_at;
    }
}
