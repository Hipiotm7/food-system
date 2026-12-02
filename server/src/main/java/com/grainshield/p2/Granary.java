package com.grainshield.p2;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * P2 粮仓台账 · 范曦蓓
 *
 * 字段与 db/schema.sql 的 granary 表、openapi.yaml 的 Granary、前端表单三处同名：
 * 输入输出统一 snake_case（granary_code / keeper_id / created_at），
 * Java 属性用驼峰只是语言习惯，接口上不会暴露驼峰字段。
 */
public class Granary {

    private Long id;

    @JsonProperty("granary_code")
    private String granaryCode;

    private String name;

    private String address;

    private BigDecimal capacity;

    @JsonProperty("keeper_id")
    private Long keeperId;

    @JsonProperty("created_at")
    private String createdAt;

    /** 对外视图：键名与 schema.sql / openapi.yaml 完全一致 */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("granary_code", granaryCode);
        m.put("name", name);
        m.put("address", address);
        m.put("capacity", capacity);
        m.put("keeper_id", keeperId);
        if (createdAt != null) {
            m.put("created_at", createdAt);
        }
        return m;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getGranaryCode() { return granaryCode; }
    public void setGranaryCode(String granaryCode) { this.granaryCode = granaryCode; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public BigDecimal getCapacity() { return capacity; }
    public void setCapacity(BigDecimal capacity) { this.capacity = capacity; }
    public Long getKeeperId() { return keeperId; }
    public void setKeeperId(Long keeperId) { this.keeperId = keeperId; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
