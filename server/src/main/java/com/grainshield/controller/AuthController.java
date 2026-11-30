package com.grainshield.controller;

import com.grainshield.common.BizException;
import com.grainshield.common.MockStore;
import com.grainshield.common.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;

/**
 * P1 登录与角色权限 · 陈硕
 * TODO(P1-陈硕): 把 store 调用换成 SysUserService + MySQL(sys_user/sys_role)，
 *                密码改为加密存储；拦截器已在 common/AuthInterceptor.java 里挡越权，别重复写。
 */
@RestController
@RequestMapping("/api")
public class AuthController {

    @Autowired
    private MockStore store;

    @PostMapping("/auth/login")
    public Result<Map<String, Object>> login(@RequestBody Map<String, Object> body) {
        String username = String.valueOf(body.getOrDefault("username", ""));
        String password = String.valueOf(body.getOrDefault("password", ""));
        if (username.trim().isEmpty() || password.trim().isEmpty()) {
            throw new BizException("用户名和密码不能为空");
        }
        return Result.ok(store.login(username, password));
    }

    @PostMapping("/auth/logout")
    public Result<Object> logout(HttpServletRequest request) {
        store.logout(request.getHeader("Authorization"));
        return Result.ok();
    }

    @GetMapping("/auth/current")
    public Result<Map<String, Object>> current(HttpServletRequest request) {
        Map<String, Object> user = store.userByToken(request.getHeader("Authorization"));
        if (user == null) throw new BizException(401, "未登录");
        return Result.ok(user);
    }

    @GetMapping("/users")
    public Result<List<Map<String, Object>>> listUsers() {
        return Result.ok(store.listUsers());
    }

    @PostMapping("/users")
    public Result<Map<String, Object>> createUser(@RequestBody Map<String, Object> body) {
        return Result.ok(store.createUser(body));
    }

    @PutMapping("/users/{id}")
    public Result<Map<String, Object>> updateUser(@PathVariable int id,
                                                  @RequestBody Map<String, Object> body) {
        return Result.ok(store.updateUser(id, body));
    }

    @DeleteMapping("/users/{id}")
    public Result<Object> disableUser(@PathVariable int id) {
        store.disableUser(id);
        return Result.ok();
    }

    @GetMapping("/roles")
    public Result<List<Map<String, Object>>> listRoles() {
        return Result.ok(store.listRoles());
    }
}
