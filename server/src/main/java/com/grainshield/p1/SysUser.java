package com.grainshield.p1;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * P1 登录与权限 · 高兴
 *
 * 用户实体。字段与 db/schema.sql 的 sys_user 表、openapi.yaml 的 SysUser、
 * 报告附录数据字典三处同名，避免出现「一套业务两套字段名」。
 *
 * 设计说明：Java 属性按惯例用驼峰，但对外一律通过 toMap()/toSafeMap()
 * 输出 snake_case（username / real_name / role_code / status），
 * 保证数据库列名 = 接口字段 = 前端取值完全一致。
 * password 只在服务内部使用，任何对外输出都不包含它。
 */
public class SysUser {

    private Long id;
    private String username;
    private String password;
    private String realName;
    private String roleCode;
    private Integer status;
    private String createdAt;

    public SysUser() {}

    public SysUser(Long id, String username, String password, String realName,
                   String roleCode, Integer status, String createdAt) {
        this.id = id;
        this.username = username;
        this.password = password;
        this.realName = realName;
        this.roleCode = roleCode;
        this.status = status;
        this.createdAt = createdAt;
    }

    /** 对外视图：字段名与 openapi.yaml / schema.sql 一致，且不含密码 */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("username", username);
        m.put("real_name", realName);
        m.put("role_code", roleCode);
        m.put("status", status);
        if (createdAt != null) m.put("created_at", createdAt);
        return m;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getRealName() { return realName; }
    public void setRealName(String realName) { this.realName = realName; }
    public String getRoleCode() { return roleCode; }
    public void setRoleCode(String roleCode) { this.roleCode = roleCode; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
