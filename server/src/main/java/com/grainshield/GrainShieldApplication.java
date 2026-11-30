package com.grainshield;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Grain Shield 一期 · 基层小型粮仓基础管理系统
 *
 * P6 工程底座（高兴）生成的统一启动入口。
 * 骨架阶段使用内存 MockStore，不连数据库也能跑通全链路；
 * 各功能包负责人接真实 MySQL 时，只需替换对应 Controller 里的调用。
 */
@SpringBootApplication
public class GrainShieldApplication {

    public static void main(String[] args) {
        SpringApplication.run(GrainShieldApplication.class, args);
        System.out.println("\n==================================================");
        System.out.println("  Grain Shield backend ready: http://localhost:8080");
        System.out.println("  Demo: admin/123456 (admin), keeper/123456 (keeper)");
        System.out.println("  Contract: openapi.yaml | Response: {code,message,data}");
        System.out.println("==================================================\n");
    }
}
