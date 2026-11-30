package com.grainshield.controller;

import com.grainshield.common.MockStore;
import com.grainshield.common.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * P2 粮仓台账 + 品种管理（老师必做「基础资料管理」） · 范曦蓓
 * TODO(P2-范曦蓓): 换成 GranaryService / GrainTypeService + granary、grain_type 两张表。
 *                  出入库表单的品种下拉就是调 GET /api/grain-types，别让组员自己写死数组。
 */
@RestController
@RequestMapping("/api")
public class GranaryController {

    @Autowired
    private MockStore store;

    @GetMapping("/granaries")
    public Result<List<Map<String, Object>>> list(@RequestParam Map<String, Object> q) {
        return Result.ok(store.listGranaries(q));
    }

    @PostMapping("/granaries")
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return Result.ok(store.createGranary(body));
    }

    @GetMapping("/granaries/{id}")
    public Result<Map<String, Object>> get(@PathVariable int id) {
        return Result.ok(store.getGranary(id));
    }

    @PutMapping("/granaries/{id}")
    public Result<Map<String, Object>> update(@PathVariable int id,
                                              @RequestBody Map<String, Object> body) {
        return Result.ok(store.updateGranary(id, body));
    }

    @DeleteMapping("/granaries/{id}")
    public Result<Object> delete(@PathVariable int id) {
        store.deleteGranary(id);
        return Result.ok();
    }

    @GetMapping("/grain-types")
    public Result<List<Map<String, Object>>> listTypes() {
        return Result.ok(store.listGrainTypes());
    }

    @PostMapping("/grain-types")
    public Result<Map<String, Object>> createType(@RequestBody Map<String, Object> body) {
        return Result.ok(store.createGrainType(body));
    }

    @PutMapping("/grain-types/{id}")
    public Result<Map<String, Object>> updateType(@PathVariable int id,
                                                  @RequestBody Map<String, Object> body) {
        return Result.ok(store.updateGrainType(id, body));
    }
}
