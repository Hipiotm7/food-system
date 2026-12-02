package com.grainshield.p2;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * P2 品种基础资料 · 范曦蓓
 * 对应 grain_type 表：id / grain_type_name / created_at。
 */
public class GrainType {

    private Long id;

    @JsonProperty("grain_type_name")
    private String grainTypeName;

    @JsonProperty("created_at")
    private String createdAt;

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("grain_type_name", grainTypeName);
        if (createdAt != null) {
            m.put("created_at", createdAt);
        }
        return m;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getGrainTypeName() { return grainTypeName; }
    public void setGrainTypeName(String grainTypeName) { this.grainTypeName = grainTypeName; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
