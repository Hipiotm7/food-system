package com.grainshield.p1;

import java.util.List;
import java.util.Map;

/**
 * P1 登录与权限 · 高兴
 *
 * 用户数据访问接口。把「怎么取数据」与「登录业务逻辑」分开，
 * 这样换数据库时只换实现类，AuthService / Controller / 前端一行都不用改。
 *
 * 两个实现：
 *  - InMemorySysUserRepository：默认，零依赖，启动即能演示（课程演示用）
 *  - JdbcSysUserRepository    ：配置 grainshield.auth.storage=jdbc 启用，真连 MySQL，
 *                               满足老师测试场景「重启服务后数据仍可查询」
 */
public interface SysUserRepository {

    SysUser findByUsername(String username);

    SysUser findById(long id);

    List<SysUser> findAll();

    SysUser insert(SysUser user);

    SysUser update(long id, Map<String, Object> patch);

    void disable(long id);

    List<SysRole> findAllRoles();
}
