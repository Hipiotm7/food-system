package com.grainshield.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.PrintWriter;
import java.util.Map;

/**
 * P6 公共件：后端权限校验（老师必做项「登录与角色权限」+ 测试场景「越权访问」）
 *
 * token 走请求头 Authorization，与 openapi.yaml 的 securitySchemes 一致。
 * 管理员专属接口：用户管理、粮仓/品种增删改、阈值设置、手动备份。
 * 仓管员只能：登录、查询、出入库登记、环境数据录入。
 *
 * TODO(P1-陈硕): 接真实数据库后，把 store.userByToken 换成 Redis/DB 会话校验。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    @Autowired
    private MockStore store;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        if ("/api/auth/login".equals(path)) {
            return true;
        }

        Map<String, Object> user = store.userByToken(request.getHeader("Authorization"));
        if (user == null) {
            write(response, 401, "未登录或登录已过期");
            return false;
        }
        if (isAdminOnly(path, request.getMethod()) && !"admin".equals(user.get("role_code"))) {
            write(response, 403, "无权限：该操作仅管理员可执行");
            return false;
        }
        request.setAttribute("currentUser", user);
        return true;
    }

    private boolean isAdminOnly(String path, String method) {
        if ("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method)) {
            return false; // 查询类接口两种角色都可访问
        }
        return path.startsWith("/api/users")
                || path.startsWith("/api/granaries")
                || path.startsWith("/api/grain-types")
                || path.startsWith("/api/inventory/threshold")
                || path.equals("/api/backup");
    }

    private void write(HttpServletResponse response, int code, String message) throws Exception {
        response.setStatus(200); // 业务码走 body，HTTP 状态保持 200，前端统一解包
        response.setContentType("application/json;charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        PrintWriter out = response.getWriter();
        out.write(new ObjectMapper().writeValueAsString(Result.fail(code, message)));
        out.flush();
    }
}
