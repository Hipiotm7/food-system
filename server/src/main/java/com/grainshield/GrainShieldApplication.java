package com.grainshield;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Grain Shield 一期 · 基层小型粮仓基础管理系统
 *
 * 统一启动入口。默认 memory 模式：全部功能包共享 common.DemoDataStore
 * 这一份内存基线（口径 = db/demo_data.sql），不连数据库也能跑通全链路；
 * 各功能包把 grainshield.pX.storage 改为 jdbc 即接真实 MySQL。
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
