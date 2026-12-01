package com.grainshield.controller;

import com.grainshield.common.Result;
import com.grainshield.p4.BatchResult;
import com.grainshield.p4.EnvData;
import com.grainshield.p4.EnvDataService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * P4 环境数据 + 温湿度超限告警（加分功能 G-01） · 柳萤（由高兴按主仓约定改造）
 *
 * 4 个接口与 openapi.yaml 逐项对应，路径 / 参数名 / 字段名全部不动：
 *   POST /api/env-data         温湿度 / 虫害录入
 *   GET  /api/env-data         按粮仓 + 日期查询
 *   POST /api/env-data/batch   批量导入（单次最多 20 条，返回 BatchResult）
 *   GET  /api/env-data/alarms  温湿度超限告警
 *
 * 骨架里的 MockStore 调用已换成 p4/EnvDataService（Service → Repository 接口 →
 * 内存/JDBC 双实现）；阈值不再写死在代码里，从 application.yml 的
 * grainshield.temperature-max / humidity-max 注入，与 MockStore、契约、前端一致。
 * 登录鉴权由 common/AuthInterceptor 统一处理，本类不重复实现。
 */
@RestController
@RequestMapping("/api/env-data")
public class EnvDataController {

    private final EnvDataService service;

    /** 阈值默认值来自配置，契约中 temp_limit / humidity_limit 的 default 与之相同 */
    @Value("${grainshield.temperature-max:26.0}")
    private double temperatureMax;

    @Value("${grainshield.humidity-max:65.0}")
    private double humidityMax;

    public EnvDataController(EnvDataService service) {
        this.service = service;
    }

    @PostMapping
    public Result<EnvData> create(@RequestBody EnvData request) {
        return Result.ok(service.create(request));
    }

    @GetMapping
    public Result<List<EnvData>> query(
            @RequestParam(value = "granary_id", required = false) Long granaryId,
            @RequestParam(value = "start_date", required = false) String startDate,
            @RequestParam(value = "end_date", required = false) String endDate) {
        return Result.ok(service.query(granaryId, startDate, endDate));
    }

    @PostMapping("/batch")
    public Result<BatchResult> batchImport(@RequestBody List<EnvData> requests) {
        return Result.ok(service.batchImport(requests));
    }

    @GetMapping("/alarms")
    public Result<List<EnvData>> alarms(
            @RequestParam(value = "temp_limit", required = false) Double tempLimit,
            @RequestParam(value = "humidity_limit", required = false) Double humidityLimit) {
        double t = tempLimit == null ? temperatureMax : tempLimit;
        double h = humidityLimit == null ? humidityMax : humidityLimit;
        return Result.ok(service.alarms(t, h));
    }
}
