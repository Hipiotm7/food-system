package com.grainshield.controller;

import com.grainshield.common.Result;
import com.grainshield.p2.GrainType;
import com.grainshield.p2.GrainTypeService;
import com.grainshield.p2.Granary;
import com.grainshield.p2.GranaryService;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * P2 粮仓台账 + 品种管理（老师必做「基础资料管理」） · 范曦蓓
 *
 * 与 openapi.yaml 完全一致：6 个粮仓操作（列表 / 详情 / 新增 / 修改 / 删除 / 条件查询）
 * + 3 个品种操作（列表 / 新增 / 修改），返回体统一 {code, message, data}。
 * 权限不用在这里判：common/AuthInterceptor 已经把仓管员的 POST/PUT/DELETE 拦成 403。
 */
@RestController
@RequestMapping("/api")
public class GranaryController {

    private final GranaryService granaryService;
    private final GrainTypeService grainTypeService;

    public GranaryController(GranaryService granaryService, GrainTypeService grainTypeService) {
        this.granaryService = granaryService;
        this.grainTypeService = grainTypeService;
    }

    /** 列表 / 条件查询：keyword 同时匹配编号与名称，另支持契约里的 granary_code、name 精确筛选 */
    @GetMapping("/granaries")
    public Result<List<Map<String, Object>>> list(@RequestParam Map<String, Object> q) {
        List<Granary> rows = granaryService.list(
                str(q.get("keyword")), str(q.get("granary_code")), str(q.get("name")));
        List<Map<String, Object>> data = new ArrayList<>();
        for (Granary row : rows) {
            data.add(row.toMap());
        }
        return Result.ok(data);
    }

    @GetMapping("/granaries/{id}")
    public Result<Map<String, Object>> get(@PathVariable long id) {
        return Result.ok(granaryService.get(id).toMap());
    }

    @PostMapping("/granaries")
    public Result<Map<String, Object>> create(@RequestBody Granary body) {
        return Result.ok(granaryService.create(body).toMap());
    }

    @PutMapping("/granaries/{id}")
    public Result<Map<String, Object>> update(@PathVariable long id, @RequestBody Granary body) {
        return Result.ok(granaryService.update(id, body).toMap());
    }

    @DeleteMapping("/granaries/{id}")
    public Result<Object> delete(@PathVariable long id) {
        granaryService.delete(id);
        return Result.ok();
    }

    /** 出入库表单的品种下拉就是调这个接口，别让组员自己写死数组 */
    @GetMapping("/grain-types")
    public Result<List<Map<String, Object>>> listTypes() {
        List<Map<String, Object>> data = new ArrayList<>();
        for (GrainType row : grainTypeService.list()) {
            data.add(row.toMap());
        }
        return Result.ok(data);
    }

    @PostMapping("/grain-types")
    public Result<Map<String, Object>> createType(@RequestBody GrainType body) {
        return Result.ok(grainTypeService.create(body.getGrainTypeName()).toMap());
    }

    @PutMapping("/grain-types/{id}")
    public Result<Map<String, Object>> updateType(@PathVariable long id, @RequestBody GrainType body) {
        return Result.ok(grainTypeService.update(id, body.getGrainTypeName()).toMap());
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
