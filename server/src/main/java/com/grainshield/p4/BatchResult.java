package com.grainshield.p4;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * P4 批量导入结果 · 柳萤（由高兴按主仓约定改造）
 *
 * 字段与 openapi.yaml 的 BatchResult schema 同名（snake_case）：
 * success_count / failed_count / failed_details[]（index、granary_id、recorded_at、reason）。
 * 用 @JsonProperty 显式声明，避免 getSuccess_count() 这类命名在不同 Jackson 版本下
 * 被推断成 success_count 或 success_Count 的歧义。
 */
public class BatchResult {

    @JsonProperty("success_count")
    private int success_count;

    @JsonProperty("failed_count")
    private int failed_count;

    @JsonProperty("failed_details")
    private List<Failure> failed_details;

    public BatchResult(int success_count, int failed_count, List<Failure> failed_details) {
        this.success_count = success_count;
        this.failed_count = failed_count;
        this.failed_details = failed_details;
    }

    public int getSuccess_count() {
        return success_count;
    }

    public int getFailed_count() {
        return failed_count;
    }

    public List<Failure> getFailed_details() {
        return failed_details;
    }

    public static class Failure {

        @JsonProperty("index")
        private int index;

        @JsonProperty("granary_id")
        private Long granary_id;

        @JsonProperty("recorded_at")
        private String recorded_at;

        @JsonProperty("reason")
        private String reason;

        public Failure(int index, Long granary_id, String recorded_at, String reason) {
            this.index = index;
            this.granary_id = granary_id;
            this.recorded_at = recorded_at;
            this.reason = reason;
        }

        public int getIndex() {
            return index;
        }

        public Long getGranary_id() {
            return granary_id;
        }

        public String getRecorded_at() {
            return recorded_at;
        }

        public String getReason() {
            return reason;
        }
    }
}
