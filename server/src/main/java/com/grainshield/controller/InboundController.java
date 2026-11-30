package com.grainshield.controller;

import com.grainshield.common.MockStore;
import com.grainshield.common.Result;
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
 * TODO(P3-阮宇翔): 换成真实事务（@Transactional）+ inbound/outbound/inventory 三张表，
 *                  保证「数量无效 / 库存不足」拦截和单据一致性在数据库层也成立。
 */
@RestController
@RequestMapping("/api")
public class InboundController {

    @Autowired
    private MockStore store;

    @SuppressWarnings("unchecked")
    private Map<String, Object> operator(HttpServletRequest request) {
        return (Map<String, Object>) request.getAttribute("currentUser");
    }

    @PostMapping("/inbound")
    public Result<Map<String, Object>> inbound(@RequestBody Map<String, Object> body,
                                               HttpServletRequest request) {
        return Result.ok(store.createInbound(body, operator(request)));
    }

    @GetMapping("/inbound")
    public Result<List<Map<String, Object>>> listInbound(@RequestParam Map<String, Object> q) {
        return Result.ok(store.listInbound(q));
    }

    @GetMapping("/inbound/{id}")
    public Result<Map<String, Object>> getInbound(@PathVariable int id) {
        return Result.ok(store.getInbound(id));
    }

    @PostMapping("/outbound")
    public Result<Map<String, Object>> outbound(@RequestBody Map<String, Object> body,
                                                HttpServletRequest request) {
        return Result.ok(store.createOutbound(body, operator(request)));
    }

    @GetMapping("/outbound")
    public Result<List<Map<String, Object>>> listOutbound(@RequestParam Map<String, Object> q) {
        return Result.ok(store.listOutbound(q));
    }

    @GetMapping("/inventory")
    public Result<List<Map<String, Object>>> listInventory() {
        return Result.ok(store.listInventory());
    }

    // 正则约束避免 "threshold" 被当成 granaryId 解析
    @GetMapping("/inventory/{granaryId:\\d+}")
    public Result<List<Map<String, Object>>> inventoryByGranary(@PathVariable int granaryId) {
        return Result.ok(store.getInventoryByGranary(granaryId));
    }

    @PutMapping("/inventory/threshold")
    public Result<Map<String, Object>> setThreshold(@RequestBody Map<String, Object> body) {
        return Result.ok(store.setThreshold(body));
    }

    @GetMapping("/warnings")
    public Result<List<Map<String, Object>>> listWarnings() {
        return Result.ok(store.listWarnings());
    }
}
