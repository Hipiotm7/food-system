package com.grainshield.p1;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * P1 登录与权限 · 高兴
 *
 * 两级角色（老师必做项「登录与角色权限」）。
 * 与 db/schema.sql 的 sys_role 表、openapi.yaml 的 SysRole 字段一致。
 * 角色只有 admin / keeper 两种，用常量而不是魔数字符串，
 * 避免散落在各处写成 "管理员" / "ADMIN" / "admin " 之类的口径漂移。
 */
public final class SysRole {

    public static final String ADMIN = "admin";
    public static final String KEEPER = "keeper";

    private final Long roleId;
    private final String roleCode;
    private final String roleName;

    private SysRole(Long roleId, String roleCode, String roleName) {
        this.roleId = roleId;
        this.roleCode = roleCode;
        this.roleName = roleName;
    }

    public static SysRole of(Long roleId, String roleCode, String roleName) {
        return new SysRole(roleId, roleCode, roleName);
    }

    public static boolean isValid(String roleCode) {
        return ADMIN.equals(roleCode) || KEEPER.equals(roleCode);
    }

    public String getRoleCode() { return roleCode; }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("role_id", roleId);
        m.put("role_code", roleCode);
        m.put("role_name", roleName);
        return m;
    }
}
