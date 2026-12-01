package com.grainshield.controller;

import com.grainshield.common.Result;
import com.grainshield.p3.InventoryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;

/**
 * P3 出入库 / 库存 / 库存预警 · 阮宇翔
 *
 * 老师必做「出入库登记」「库存与记录查询」「库存预警」都在这里。
 * 注意口径：这里的「库存预警」= 库存低于阈值，与报告里划到二期愿景的
 * 「供应链网络风险预警」不是一回事，文档中不要混写。
 *
 * 已实现：MockStore 内存调用替换为 InventoryService + InventoryRepository。
 * 仓储有 memory（默认，零依赖）与 jdbc（storage=jdbc，真落库）两个实现，
 * 由 application.yml 的 grainshield.p3.storage 开关切换，Controller 不变。
 * 数量校验 / 库存不足拦截沿用原行为，预警动态计算、补货达标自动解除。
 */
@RestController
@RequestMapping("/api")
public class InboundController {

    @Autowired
    private InventoryService service;

    @SuppressWarnings("unchecked")
    private Map<String, Object> operator(HttpServletRequest request) {
        return (Map<String, Object>) request.getAttribute("currentUser");
    }

    @PostMapping("/inbound")
    public Result<Map<String, Object>> inbound(@RequestBody Map<String, Object> body,
                                               HttpServletRequest request) {
        return Result.ok(service.createInbound(body, operator(request)));
    }

    @GetMapping("/inbound")
    public Result<List<Map<String, Object>>> listInbound(@RequestParam Map<String, Object> q) {
        return Result.ok(service.listInbound(q));
    }

    @GetMapping("/inbound/{id}")
    public Result<Map<String, Object>> getInbound(@PathVariable int id) {
        return Result.ok(service.getInbound(id));
    }

    @PostMapping("/outbound")
    public Result<Map<String, Object>> outbound(@RequestBody Map<String, Object> body,
                                                HttpServletRequest request) {
        return Result.ok(service.createOutbound(body, operator(request)));
    }

    @GetMapping("/outbound")
    public Result<List<Map<String, Object>>> listOutbound(@RequestParam Map<String, Object> q) {
        return Result.ok(service.listOutbound(q));
    }

    @GetMapping("/inventory")
    public Result<List<Map<String, Object>>> listInventory() {
        return Result.ok(service.listInventory());
    }

    // 正则约束避免 "threshold" 被当成 granaryId 解析
    @GetMapping("/inventory/{granaryId:\\d+}")
    public Result<List<Map<String, Object>>> inventoryByGranary(@PathVariable int granaryId) {
        return Result.ok(service.getInventoryByGranary(granaryId));
    }

    @PutMapping("/inventory/threshold")
    public Result<Map<String, Object>> setThreshold(@RequestBody Map<String, Object> body) {
        return Result.ok(service.setThreshold(body));
    }

    @GetMapping("/warnings")
    public Result<List<Map<String, Object>>> listWarnings() {
        return Result.ok(service.listWarnings());
    }
}
