package com.grainshield.controller;

import com.grainshield.common.Result;
import com.grainshield.p1.AuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;

/**
 * P1 登录与权限 · 高兴 —— 接口层（8 个接口）
 *
 * 只做 HTTP 收发，业务逻辑全部委托给 com.grainshield.p1.AuthService。
 * 路径、请求参数、返回体 {code, message, data} 与 openapi.yaml 完全一致，
 * 前端一行都不用改 —— 这就是「契约先行、分层实现」的意义。
 *
 * 分工对照：
 *   /api/auth/login          登录、签发 token
 *   /api/auth/logout         登出、token 失效
 *   /api/auth/current        当前用户与角色
 *   /api/users GET/POST      用户列表与新增
 *   /api/users/{id} PUT/DEL 修改与停用（逻辑删除）
 *   /api/roles               两级角色枚举
 * 管理员专属写操作由 common/AuthInterceptor 统一拦截，仓管员调用返回 403。
 */
@RestController
@RequestMapping("/api")
public class AuthController {

    @Autowired
    private AuthService authService;

    @PostMapping("/auth/login")
    public Result<Map<String, Object>> login(@RequestBody Map<String, Object> body) {
        String username = String.valueOf(body.getOrDefault("username", ""));
        String password = String.valueOf(body.getOrDefault("password", ""));
        return Result.ok(authService.login(username, password));
    }

    @PostMapping("/auth/logout")
    public Result<Object> logout(HttpServletRequest request) {
        authService.logout(request.getHeader("Authorization"));
        return Result.ok();
    }

    @GetMapping("/auth/current")
    public Result<Map<String, Object>> current(HttpServletRequest request) {
        return Result.ok(authService.current(request.getHeader("Authorization")));
    }

    @GetMapping("/users")
    public Result<List<Map<String, Object>>> listUsers() {
        return Result.ok(authService.listUsers());
    }

    @PostMapping("/users")
    public Result<Map<String, Object>> createUser(@RequestBody Map<String, Object> body) {
        return Result.ok(authService.createUser(body));
    }

    @PutMapping("/users/{id}")
    public Result<Map<String, Object>> updateUser(@PathVariable long id,
                                                  @RequestBody Map<String, Object> body) {
        return Result.ok(authService.updateUser(id, body));
    }

    @DeleteMapping("/users/{id}")
    public Result<Object> disableUser(@PathVariable long id) {
        authService.disableUser(id);
        return Result.ok();
    }

    @GetMapping("/roles")
    public Result<List<Map<String, Object>>> listRoles() {
        return Result.ok(authService.listRoles());
    }
}
