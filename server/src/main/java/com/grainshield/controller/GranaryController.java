package com.grainshield.controller;

import com.grainshield.common.Result;
import com.grainshield.p2.GranaryService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * P2 粮仓台账 + 品种管理（老师必做「基础资料管理」） · 范曦蓓
 *
 * 接口层：8 个接口路径与 openapi.yaml 完全一致，只做 HTTP 收发，
 * 业务规则（编号唯一 / 名称必填 / 有库存禁删 / 品种唯一）全部在 p2.GranaryService，
 * 仓储按 grainshield.p2.storage 切换内存 / MySQL 双实现。
 * 出入库表单的品种下拉就是调 GET /api/grain-types，不写死数组。
 */
@RestController
@RequestMapping("/api")
public class GranaryController {

    private final GranaryService granaryService;

    public GranaryController(GranaryService granaryService) {
        this.granaryService = granaryService;
    }

    @GetMapping("/granaries")
    public Result<List<Map<String, Object>>> list(@RequestParam Map<String, Object> q) {
        return Result.ok(granaryService.listGranaries(q));
    }

    @PostMapping("/granaries")
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return Result.ok(granaryService.createGranary(body));
    }

    @GetMapping("/granaries/{id}")
    public Result<Map<String, Object>> get(@PathVariable long id) {
        return Result.ok(granaryService.getGranary(id));
    }

    @PutMapping("/granaries/{id}")
    public Result<Map<String, Object>> update(@PathVariable long id,
                                              @RequestBody Map<String, Object> body) {
        return Result.ok(granaryService.updateGranary(id, body));
    }

    @DeleteMapping("/granaries/{id}")
    public Result<Object> delete(@PathVariable long id) {
        granaryService.deleteGranary(id);
        return Result.ok();
    }

    @GetMapping("/grain-types")
    public Result<List<Map<String, Object>>> listTypes() {
        return Result.ok(granaryService.listGrainTypes());
    }

    @PostMapping("/grain-types")
    public Result<Map<String, Object>> createType(@RequestBody Map<String, Object> body) {
        return Result.ok(granaryService.createGrainType(body));
    }

    @PutMapping("/grain-types/{id}")
    public Result<Map<String, Object>> updateType(@PathVariable long id,
                                                  @RequestBody Map<String, Object> body) {
        return Result.ok(granaryService.updateGrainType(id, body));
    }
}
