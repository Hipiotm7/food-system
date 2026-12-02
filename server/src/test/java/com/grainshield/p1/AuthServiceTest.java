package com.grainshield.p1;

import com.grainshield.common.BizException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * P1 登录与权限 · 高兴 —— 单元测试
 *
 * 直接测业务层，不启 Spring 容器、不连数据库，`mvn test` 秒级跑完。
 * 用例编号与 GrainShield_一周执行模板.xlsx「测试用例」sheet 对应，
 * 测试记录可直接截图进报告，补上老师评语「缺少测试与验证结果」这一条。
 */
class AuthServiceTest {

    private SysUserRepository repository;
    private TokenStore tokenStore;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        repository = new InMemorySysUserRepository();
        tokenStore = new TokenStore();
        authService = new AuthService(repository, tokenStore, new PasswordEncoder());
    }

    @Test
    @DisplayName("TC-01 正确账号登录：返回 token 与用户信息，且不回传密码")
    void loginSuccess() {
        Map<String, Object> data = authService.login("admin", "123456");

        assertNotNull(data.get("token"));
        @SuppressWarnings("unchecked")
        Map<String, Object> user = (Map<String, Object>) data.get("user");
        assertEquals("admin", user.get("username"));
        assertEquals("admin", user.get("role_code"));
        assertEquals(1, user.get("status"));
        assertFalse(user.containsKey("password"), "对外视图不允许包含密码");
    }

    @Test
    @DisplayName("TC-02 密码错误：统一报错，不暴露账号是否存在")
    void loginWrongPassword() {
        BizException e = assertThrows(BizException.class, () -> authService.login("admin", "000000"));
        assertEquals("用户名或密码错误，或账号已停用", e.getMessage());
    }

    @Test
    @DisplayName("TC-02b 账号不存在 / 密码为空：同样报错")
    void loginBadInput() {
        assertThrows(BizException.class, () -> authService.login("nobody", "123456"));
        assertThrows(BizException.class, () -> authService.login("", ""));
        assertThrows(BizException.class, () -> authService.login("admin", "  "));
    }

    @Test
    @DisplayName("TC-03 仓管员越权：isAdmin 判定为 false（拦截器据此写 403）")
    void keeperIsNotAdmin() {
        assertFalse(authService.isAdmin(SysRole.KEEPER));
        assertTrue(authService.isAdmin(SysRole.ADMIN));
        assertFalse(authService.isAdmin(null));
    }

    @Test
    @DisplayName("TC-04 管理员新增用户：创建成功、ID 自增、角色生效、可用新密码登录")
    void createUser() {
        Map<String, Object> body = new HashMap<>();
        body.put("username", "keeper3");
        body.put("real_name", "测试仓管");
        body.put("role_code", "keeper");
        body.put("password", "abc123");

        Map<String, Object> created = authService.createUser(body);
        assertEquals("keeper3", created.get("username"));
        assertEquals("keeper", created.get("role_code"));
        assertEquals(1, created.get("status"));
        assertNotNull(created.get("id"));

        assertNotNull(authService.login("keeper3", "abc123").get("token"));
    }

    @Test
    @DisplayName("TC-04b 新增用户：重复用户名、非法角色都要拦下")
    void createUserValidation() {
        Map<String, Object> dup = new HashMap<>();
        dup.put("username", "admin");
        assertEquals("用户名已存在", assertThrows(BizException.class, () -> authService.createUser(dup)).getMessage());

        Map<String, Object> badRole = new HashMap<>();
        badRole.put("username", "u_bad");
        badRole.put("role_code", "root");
        assertThrows(BizException.class, () -> authService.createUser(badRole));
    }

    @Test
    @DisplayName("TC-05 未登录访问：无 token / 伪造 token 均解析为 null（拦截器据此写 401）")
    void unauthorized() {
        assertNull(authService.resolve(null));
        assertNull(authService.resolve(""));
        assertNull(authService.resolve("gs-forged-token"));
        assertThrows(BizException.class, () -> authService.current("gs-forged-token"));
    }

    @Test
    @DisplayName("TC-05b 登出后 token 立即失效")
    void logoutInvalidatesToken() {
        String token = (String) authService.login("keeper", "123456").get("token");
        assertEquals("keeper", authService.resolve(token).getUsername());

        authService.logout(token);
        assertNull(authService.resolve(token));
    }

    @Test
    @DisplayName("TC-05c 两个用户各自登录，token 互不影响")
    void tokensAreIndependent() {
        String t1 = (String) authService.login("admin", "123456").get("token");
        String t2 = (String) authService.login("keeper", "123456").get("token");
        assertNotEquals(t1, t2);
        assertEquals("admin", authService.resolve(t1).getRoleCode());
        assertEquals("keeper", authService.resolve(t2).getRoleCode());

        authService.logout(t1);
        assertNull(authService.resolve(t1));
        assertNotNull(authService.resolve(t2));
    }

    @Test
    @DisplayName("TC-05d token 过期后解析为 null")
    void tokenExpires() {
        TokenStore shortLived = new TokenStore();
        shortLived.setTtlMinutesForTest(-1); // TTL 为负 = 签发即过期
        AuthService service = new AuthService(repository, shortLived, new PasswordEncoder());

        String token = (String) service.login("admin", "123456").get("token");
        assertNull(shortLived.resolve(token));
    }

    @Test
    @DisplayName("TC-04c 修改用户：改姓名/角色生效，密码重置后新密码可用、旧密码失效")
    void updateUser() {
        Map<String, Object> patch = new HashMap<>();
        patch.put("real_name", "新名字");
        patch.put("role_code", "admin");
        patch.put("password", "newpass");

        Map<String, Object> updated = authService.updateUser(2L, patch);
        assertEquals("新名字", updated.get("real_name"));
        assertEquals("admin", updated.get("role_code"));

        assertNotNull(authService.login("keeper", "newpass").get("token"));
        assertThrows(BizException.class, () -> authService.login("keeper", "123456"));
    }

    @Test
    @DisplayName("TC-04d 修改不存在的用户报错；不允许通过 patch 改 username / id")
    void updateUserGuard() {
        assertThrows(BizException.class, () -> authService.updateUser(999L, new HashMap<>()));

        Map<String, Object> evil = new HashMap<>();
        evil.put("username", "hacked");
        evil.put("id", 999);
        authService.updateUser(2L, evil);
        // username 与 id 不在白名单内，应保持原值
        assertEquals("keeper", repository.findById(2L).getUsername());
        assertEquals(2L, repository.findById(2L).getId());
    }

    @Test
    @DisplayName("TC-04e 停用用户：status 置 0、无法再登录、已签发会话被踢下线")
    void disableUser() {
        String token = (String) authService.login("keeper2", "123456").get("token");
        assertNotNull(authService.resolve(token));

        authService.disableUser(3L);

        assertEquals(0, repository.findById(3L).getStatus());
        assertNull(authService.resolve(token), "停用后旧 token 必须失效");
        assertThrows(BizException.class, () -> authService.login("keeper2", "123456"));
    }

    @Test
    @DisplayName("TC-04f 停用后启用：status 回到 1、账号可重新登录（前端「启用」按钮调用链）")
    void reenableUser() {
        authService.disableUser(3L);
        assertEquals(0, repository.findById(3L).getStatus());
        assertThrows(BizException.class, () -> authService.login("keeper2", "123456"));

        Map<String, Object> patch = new HashMap<>();
        patch.put("status", 1);
        Map<String, Object> updated = authService.updateUser(3L, patch);

        assertEquals(1, updated.get("status"));
        assertNotNull(authService.login("keeper2", "123456").get("token"),
                "启用后必须能重新登录，否则前端启用按钮等于摆设");
    }

    @Test
    @DisplayName("TC-06 用户列表与角色列表：字段名与 openapi.yaml / schema.sql 一致")
    void listUsersAndRoles() {
        List<Map<String, Object>> users = authService.listUsers();
        assertEquals(3, users.size());
        Map<String, Object> first = users.get(0);
        assertTrue(first.containsKey("id"));
        assertTrue(first.containsKey("username"));
        assertTrue(first.containsKey("real_name"));
        assertTrue(first.containsKey("role_code"));
        assertTrue(first.containsKey("status"));
        assertFalse(first.containsKey("password"), "列表不允许回传密码");

        List<Map<String, Object>> roles = authService.listRoles();
        assertEquals(2, roles.size());
        assertTrue(roles.get(0).containsKey("role_id"));
        assertTrue(roles.get(0).containsKey("role_code"));
        assertTrue(roles.get(0).containsKey("role_name"));
    }

    @Test
    @DisplayName("密码策略：哈希可校验、明文存量兼容、改密后升级为哈希")
    void passwordEncoder() {
        PasswordEncoder encoder = new PasswordEncoder();
        String hashed = encoder.encode("123456");

        assertEquals(64, hashed.length());
        assertTrue(encoder.matches("123456", hashed));
        assertFalse(encoder.matches("000000", hashed));

        // 演示库里的明文存量仍可登录
        assertTrue(encoder.matches("123456", "123456"));

        // 明文改密后应升级为哈希
        String upgraded = encoder.upgradeIfPlain("123456");
        assertNotEquals("123456", upgraded);
        assertTrue(encoder.matches("123456", upgraded));
    }
}
