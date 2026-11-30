package com.grainshield.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.grainshield.p1.AuthService;
import com.grainshield.p1.SysUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.PrintWriter;
import java.util.Map;

/**
 * P6 公共件：后端统一鉴权拦截（老师必做项「登录与角色权限」+ 测试场景「越权访问」）
 *
 * 拦截规则本身属于 P1（高兴）的权限设计，这里只做 HTTP 层的挂接：
 * 会话是否有效、当前用户什么角色、某接口是否管理员专属，一律问 AuthService，
 * 拦截器不再自己持有账号数据，避免「两套用户数据」的口径不一致。
 *
 * token 走请求头 Authorization，与 openapi.yaml 的 securitySchemes 一致。
 * 管理员专属写操作：用户管理、粮仓/品种增删改、阈值设置、手动备份。
 * 仓管员只能：登录、查询、出入库登记、环境数据录入。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    @Autowired
    private AuthService authService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        if ("/api/auth/login".equals(path)) {
            return true;
        }

        SysUser user = authService.resolve(request.getHeader("Authorization"));
        if (user == null) {
            write(response, 401, "未登录或登录已过期");
            return false;
        }
        if (isAdminOnly(path, request.getMethod()) && !authService.isAdmin(user.getRoleCode())) {
            write(response, 403, "无权限：该操作仅管理员可执行");
            return false;
        }
        Map<String, Object> safe = user.toMap();
        request.setAttribute("currentUser", safe);
        return true;
    }

    /** 只读查询两种角色都放行；写操作按路径判定是否管理员专属 */
    private boolean isAdminOnly(String path, String method) {
        if ("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method)) {
            return false;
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
