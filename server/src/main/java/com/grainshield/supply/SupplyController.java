package com.grainshield.supply;

import com.grainshield.common.Result;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 湖北粮食供应链板块接口（P6 整合扩展 · 陈硕）。
 *
 * 老师要求「接入真实数据 API」的落地：官方公开统计 → 项目内带出处快照 → 本组 /api/supply/* 查询接口。
 * 只读接口不需额外权限（登录即可），溯源登记与现有入库登记保持同一权限口径。
 * 云端镜像 web/demoApi.js 实现同名同契约接口。
 */
@RestController
@RequestMapping("/api/supply")
public class SupplyController {

    private final SupplyService service;

    public SupplyController(SupplyService service) {
        this.service = service;
    }

    /** 板块一次性取数：KPI + 链路 + 图表数据 + 出处 + 批次溯源 */
    @GetMapping("/overview")
    public Result<Map<String, Object>> overview() {
        return Result.ok(service.overview());
    }

    @GetMapping("/kpi")
    public Result<Map<String, Object>> kpi() {
        return Result.ok(service.kpi());
    }

    @GetMapping("/chain")
    public Result<List<Map<String, Object>>> chain() {
        return Result.ok(service.chain());
    }

    @GetMapping("/annual")
    public Result<Object> annual() {
        return Result.ok(service.annual());
    }

    @GetMapping("/cities")
    public Result<Object> cities() {
        return Result.ok(service.cities());
    }

    @GetMapping("/varieties")
    public Result<Object> varieties(@RequestParam(defaultValue = "2024") int year) {
        return Result.ok(service.varieties(year));
    }

    @GetMapping("/procurement")
    public Result<Object> procurement() {
        return Result.ok(service.procurement());
    }

    @GetMapping("/prices")
    public Result<Object> prices() {
        return Result.ok(service.prices());
    }

    @GetMapping("/trades")
    public Result<Object> trades() {
        return Result.ok(service.trades());
    }

    @GetMapping("/logistics")
    public Result<Object> logistics() {
        return Result.ok(service.logistics());
    }

    @GetMapping("/sources")
    public Result<Object> sources() {
        return Result.ok(service.sources());
    }

    /** 批次溯源：真实入库单 + 来源市州 / 等级 / 收购价 / 去向 */
    @GetMapping("/trace")
    public Result<List<Map<String, Object>>> trace() {
        return Result.ok(service.trace());
    }

    /** 登记溯源附加信息（前端在提交入库单后调用，不改动原入库接口） */
    @PostMapping("/trace")
    public Result<Map<String, Object>> attachTrace(@RequestBody Map<String, Object> body) {
        return Result.ok(service.attachTrace(body));
    }

    /** 导出 CSV（带 BOM） */
    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> export() {
        byte[] body = service.exportCsv().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=hubei_supply_report.csv")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }
}
