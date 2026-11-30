package com.grainshield.p1;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * P1 登录与权限 · 高兴
 *
 * 默认仓储：内存实现。零外部依赖，启动即可演示，供课程验收/截图使用。
 * 只有当 grainshield.auth.storage 显式配置为 jdbc 时才切换到 MySQL 实现。
 *
 * 为什么保留内存实现：本机/同学电脑不一定装了 MySQL，一周作业要求「人人能跑起来」；
 * 但接口已抽好，真实落库只需改配置，不需要改任何业务代码。
 */
@Repository
@ConditionalOnProperty(name = "grainshield.auth.storage", havingValue = "memory", matchIfMissing = true)
public class InMemorySysUserRepository implements SysUserRepository {

    private final List<SysUser> users = new ArrayList<>();
    private final AtomicLong seq = new AtomicLong(10);

    public InMemorySysUserRepository() {
        // 演示账号与 db/demo_data.sql 完全一致：admin / keeper / keeper2，密码 123456
        users.add(new SysUser(1L, "admin", "123456", "高兴", SysRole.ADMIN, 1, "2026-11-30 09:00:00"));
        users.add(new SysUser(2L, "keeper", "123456", "高兴", SysRole.KEEPER, 1, "2026-11-30 09:00:00"));
        users.add(new SysUser(3L, "keeper2", "123456", "阮宇翔", SysRole.KEEPER, 1, "2026-11-30 09:00:00"));
    }

    @Override
    public SysUser findByUsername(String username) {
        if (username == null) return null;
        for (SysUser u : users) {
            if (username.equals(u.getUsername())) return copy(u);
        }
        return null;
    }

    @Override
    public SysUser findById(long id) {
        for (SysUser u : users) {
            if (u.getId() != null && u.getId() == id) return copy(u);
        }
        return null;
    }

    @Override
    public List<SysUser> findAll() {
        List<SysUser> out = new ArrayList<>();
        for (SysUser u : users) out.add(copy(u));
        return out;
    }

    @Override
    public SysUser insert(SysUser user) {
        SysUser saved = new SysUser(seq.incrementAndGet(), user.getUsername(), user.getPassword(),
                user.getRealName(), user.getRoleCode(), user.getStatus(), user.getCreatedAt());
        users.add(saved);
        return copy(saved);
    }

    @Override
    public SysUser update(long id, Map<String, Object> patch) {
        SysUser u = findRaw(id);
        if (u == null) return null;
        for (String key : Arrays.asList("real_name", "role_code", "status", "password")) {
            if (!patch.containsKey(key)) continue;
            Object v = patch.get(key);
            switch (key) {
                case "real_name": u.setRealName(str(v)); break;
                case "role_code": u.setRoleCode(str(v)); break;
                case "status": u.setStatus(intVal(v, u.getStatus())); break;
                case "password": u.setPassword(str(v)); break;
                default: break;
            }
        }
        return copy(u);
    }

    @Override
    public void disable(long id) {
        SysUser u = findRaw(id);
        if (u != null) u.setStatus(0);
    }

    @Override
    public List<SysRole> findAllRoles() {
        return Arrays.asList(
                SysRole.of(1L, SysRole.ADMIN, "管理员"),
                SysRole.of(2L, SysRole.KEEPER, "仓管员"));
    }

    private SysUser findRaw(long id) {
        for (SysUser u : users) {
            if (u.getId() != null && u.getId() == id) return u;
        }
        return null;
    }

    private static SysUser copy(SysUser s) {
        return new SysUser(s.getId(), s.getUsername(), s.getPassword(), s.getRealName(),
                s.getRoleCode(), s.getStatus(), s.getCreatedAt());
    }

    private static String str(Object v) { return v == null ? null : String.valueOf(v); }

    private static Integer intVal(Object v, Integer fallback) {
        if (v == null) return fallback;
        if (v instanceof Number) return ((Number) v).intValue();
        try { return Integer.parseInt(String.valueOf(v)); } catch (NumberFormatException e) { return fallback; }
    }
}
