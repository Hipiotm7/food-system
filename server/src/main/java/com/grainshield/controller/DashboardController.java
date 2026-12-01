package com.grainshield.controller;

import com.grainshield.common.Result;
import com.grainshield.p5.DashboardService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * P5 首页看板 / 统计报表导出 CSV（加分 G-02）/ 手动备份 · 王润泽
 *
 * Controller 只做 HTTP 收发与响应头，业务在 com.grainshield.p5.DashboardService：
 *   storage=memory  看板读内存演示数据（没装 MySQL 也能演示）
 *   storage=jdbc    看板走聚合 SQL，和 granary / inventory / env_data / backup_log 四张表一致
 * 备份从「内存占位」升级为**真实落盘**：jdbc 模式导出可恢复的 .sql，内存模式写快照 .txt。
 */
@RestController
@RequestMapping("/api")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/dashboard/summary")
    public Result<Map<String, Object>> summary() {
        return Result.ok(dashboardService.summary());
    }

    /** 加分 G-02：导出统计报表 CSV（带 BOM，Excel 打开中文不乱码） */
    @GetMapping(value = "/dashboard/export", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> export() {
        byte[] body = dashboardService.exportCsv().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=grain_shield_report.csv")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }

    /** 手动备份：管理员专属（AuthInterceptor 已按 /api/backup 拦截仓管员返回 403） */
    @PostMapping("/backup")
    @SuppressWarnings("unchecked")
    public Result<Map<String, Object>> backup(HttpServletRequest request) {
        Map<String, Object> user = (Map<String, Object>) request.getAttribute("currentUser");
        return Result.ok(dashboardService.runBackup(user));
    }

    @GetMapping("/backup/logs")
    public Result<List<Map<String, Object>>> backupLogs() {
        return Result.ok(dashboardService.listBackupLogs());
    }
}
