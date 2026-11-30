package com.grainshield.controller;

import com.grainshield.common.MockStore;
import com.grainshield.common.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * P5 首页看板 / 统计报表导出 CSV（加分 G-02）/ 备份 · 王润泽
 * TODO(P5-王润泽): 看板接真实聚合 SQL；备份改为真实 mysqldump 或文件落盘，
 *                  目前只是内存日志占位，写报告时注明「骨架演示」。
 */
@RestController
@RequestMapping("/api")
public class DashboardController {

    @Autowired
    private MockStore store;

    @GetMapping("/dashboard/summary")
    public Result<Map<String, Object>> summary() {
        return Result.ok(store.dashboardSummary());
    }

    @GetMapping(value = "/dashboard/export", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> export() {
        byte[] body = store.exportCsv().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=grain_shield_report.csv")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }

    @PostMapping("/backup")
    public Result<Map<String, Object>> backup(HttpServletRequest request) {
        @SuppressWarnings("unchecked")
        Map<String, Object> user = (Map<String, Object>) request.getAttribute("currentUser");
        return Result.ok(store.runBackup(user));
    }

    @GetMapping("/backup/logs")
    public Result<List<Map<String, Object>>> backupLogs() {
        return Result.ok(store.listBackupLogs());
    }
}
