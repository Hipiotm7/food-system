package com.grainshield.p1;

import com.grainshield.common.BizException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * P1 登录与权限 · 高兴 —— 业务服务层
 *
 * 登录与权限的全部业务逻辑集中在这里，Controller 只负责收发 HTTP，
 * 仓储只负责取数。这样每一层都能单独测、单独换，也便于在答辩时
 * 指着某一层说「这是我做的」。
 *
 * 覆盖老师必做项「登录与角色权限」，以及分工表列出的 8 个接口：
 *   /api/auth/login  /api/auth/logout  /api/auth/current
 *   /api/users (GET/POST)  /api/users/{id} (PUT/DELETE)  /api/roles
 */
@Service
public class AuthService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SysUserRepository repository;
    private final TokenStore tokenStore;
    private final PasswordEncoder passwordEncoder;

    public AuthService(SysUserRepository repository, TokenStore tokenStore, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.tokenStore = tokenStore;
        this.passwordEncoder = passwordEncoder;
    }

    /** 登录：账号存在 + 密码匹配 + 状态启用，三者缺一不可，统一错误信息避免账号枚举 */
    public Map<String, Object> login(String username, String password) {
        if (isBlank(username) || isBlank(password)) {
            throw new BizException("用户名和密码不能为空");
        }
        SysUser user = repository.findByUsername(username.trim());
        if (user == null || user.getStatus() == null || user.getStatus() != 1
                || !passwordEncoder.matches(password, user.getPassword())) {
            throw new BizException("用户名或密码错误，或账号已停用");
        }
        String token = tokenStore.issue(user);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("token", token);
        data.put("user", user.toMap());
        return data;
    }

    public void logout(String token) {
        tokenStore.revoke(token);
    }

    /** 当前登录用户；未登录/过期抛 401，与 openapi.yaml 的 401 定义一致 */
    public Map<String, Object> current(String token) {
        SysUser user = requireLogin(token);
        return user.toMap();
    }

    public List<Map<String, Object>> listUsers() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysUser u : repository.findAll()) out.add(u.toMap());
        return out;
    }

    /** 新增用户：用户名必填且唯一，角色必须是 admin/keeper，密码入库前哈希 */
    public Map<String, Object> createUser(Map<String, Object> body) {
        String username = str(body.get("username"));
        if (isBlank(username)) throw new BizException("用户名不能为空");
        if (repository.findByUsername(username) != null) throw new BizException("用户名已存在");

        String roleCode = str(body.get("role_code"));
        if (isBlank(roleCode)) roleCode = SysRole.KEEPER;
        if (!SysRole.isValid(roleCode)) throw new BizException("角色只能是 admin 或 keeper");

        String rawPassword = str(body.get("password"));
        if (isBlank(rawPassword)) rawPassword = "123456";

        SysUser user = new SysUser(null, username, passwordEncoder.encode(rawPassword),
                defaultIfBlank(str(body.get("real_name")), username), roleCode, 1,
                LocalDateTime.now().format(FMT));
        return repository.insert(user).toMap();
    }

    /** 修改用户：只允许改姓名/角色/状态/密码，密码改前哈希，防止越权改 id 或 username */
    public Map<String, Object> updateUser(long id, Map<String, Object> body) {
        if (repository.findById(id) == null) throw new BizException("用户不存在");
        Map<String, Object> patch = new LinkedHashMap<>();
        if (body.containsKey("real_name")) patch.put("real_name", body.get("real_name"));
        if (body.containsKey("role_code")) {
            String rc = str(body.get("role_code"));
            if (!SysRole.isValid(rc)) throw new BizException("角色只能是 admin 或 keeper");
            patch.put("role_code", rc);
        }
        if (body.containsKey("status")) patch.put("status", body.get("status"));
        if (body.containsKey("password")) {
            String raw = str(body.get("password"));
            if (isBlank(raw)) throw new BizException("密码不能为空");
            patch.put("password", passwordEncoder.encode(raw));
        }
        SysUser updated = repository.update(id, patch);
        if (updated == null) throw new BizException("用户不存在");
        return updated.toMap();
    }

    /** 停用用户是逻辑删除（status=0），不物理删数据，保留审计线索；同时踢掉其在线会话 */
    public void disableUser(long id) {
        if (repository.findById(id) == null) throw new BizException("用户不存在");
        repository.disable(id);
        tokenStore.revokeByUserId(id);
    }

    public List<Map<String, Object>> listRoles() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysRole r : repository.findAllRoles()) out.add(r.toMap());
        return out;
    }

    /** 供拦截器调用：返回当前用户，未登录返回 null（由拦截器决定写 401） */
    public SysUser resolve(String token) {
        return tokenStore.resolve(token);
    }

    /** 权限判定：管理员专属接口，仓管员调用返回 false（拦截器写 403） */
    public boolean isAdmin(String roleCode) {
        return SysRole.ADMIN.equals(roleCode);
    }

    private SysUser requireLogin(String token) {
        SysUser user = tokenStore.resolve(token);
        if (user == null) throw new BizException(401, "未登录或登录已过期");
        return user;
    }

    private static boolean isBlank(String s) { return s == null || s.trim().isEmpty(); }
    private static String str(Object v) { return v == null ? null : String.valueOf(v); }
    private static String defaultIfBlank(String s, String fallback) {
        return isBlank(s) ? fallback : s;
    }
}
