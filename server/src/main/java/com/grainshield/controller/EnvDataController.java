package com.grainshield.controller;

import com.grainshield.common.BizException;
import com.grainshield.common.MockStore;
import com.grainshield.common.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * P4 环境数据 + 温湿度超限告警（加分功能 G-01） · 柳萤
 * TODO(P4-柳萤): 换成 EnvDataService + env_data 表；超限阈值读 application.yml，
 *                别在代码里写死数字（已在 MockStore 用 @Value 注入，保持一致）。
 */
@RestController
@RequestMapping("/api/env-data")
public class EnvDataController {

    @Autowired
    private MockStore store;

    @PostMapping
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return Result.ok(store.createEnvData(body));
    }

    @GetMapping
    public Result<List<Map<String, Object>>> list(@RequestParam Map<String, Object> q) {
        return Result.ok(store.listEnvData(q));
    }

    @PostMapping("/batch")
    public Result<List<Map<String, Object>>> batch(@RequestBody List<Map<String, Object>> list) {
        if (list == null || list.isEmpty()) throw new BizException("批量导入数据不能为空");
        return Result.ok(store.batchEnvData(list));
    }

    @GetMapping("/alarms")
    public Result<List<Map<String, Object>>> alarms() {
        return Result.ok(store.listEnvAlarms());
    }
}
