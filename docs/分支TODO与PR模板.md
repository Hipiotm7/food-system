# 六条分支 TODO 清单 + PR 模板

> 整合人陈硕维护。每人只动自己那条分支，**不要动 main、不要改报告、不要加范围外功能**。
> 字段以 `openapi.yaml` 为准，数据库字段 = 接口字段 = 报告附录数据字典，三处同名，禁止口头约定。
> 测试用例编号以 `GrainShield_一周执行模板.xlsx` 的「测试用例」sheet 为准（按负责人列筛选），本表不重复编号，避免两套口径。

---

## 通用：每人接手时做的四件事

1. `git clone <仓库地址>` → `git checkout feat/pX-xxx`
2. 按 `README.md` 把前后端本地跑起来，确认骨架能出登录页
3. 找到 `server/src/main/java/com/grainshield/controller/` 里带 `TODO(Px-姓名)` 的 Controller，把内存 mock 换成自己的 MySQL 实现（`db/schema.sql` 已有建表语句）
4. 前端页面已就位，只需按契约对接，不要另起字段名

**接口没好时的规矩**：按 `openapi.yaml` 的字段用 mock 数据先跑页面，不许干等、不许自己编字段名。

---

## feat/p1-auth · 高兴 · 登录与权限

- 库表：`sys_user`、`sys_role`
- 接口：`/api/auth/login`、`/api/auth/logout`、`/api/roles`、`/api/users`（增删改查）
- 页面：登录页、用户管理、角色菜单
- 后端校验权限：AuthInterceptor 已搭好，补上真实 token 与角色判断，管理员接口必须挡住仓管员（403）
- 自测：未登录访问 401、仓管员越权 403、管理员全通、密码错误

## feat/p2-granary · 范曦蓓 · 粮仓台账 + 品种管理　（✅ 本人已交付并合并 main，PR #3）

- 库表：`granary`、`grain_type`
- 接口：`/api/granaries`（6 个 CRUD + 条件查询）、`/api/grain-types`（新增/查询/修改，管理员）
- 页面：台账列表与表单、品种管理页；**出入库表单的品种必须改成下拉选品种表**，不许再自由填写字符串
- 自测：CRUD 闭环、编号重复校验、条件查询、非管理员改品种被拦
- **交付内容（PR #3 / `39c7b9c`，2026-12-01 merged）**：`p2/` 10 类（两实体 / 两接口 / 两 Service /
  内存+JDBC 双仓储）、`GranaryController` 接线、`p2.storage=memory|jdbc` 开关、9 条单测，
  合并后 main 上接口实测 10/10 通过。
- **整合阶段（陈硕）**：仅把两个 `InMemory*Repository` 的数据源由 `MockStore` 切到 `common/DemoDataStore`，
  业务规则、接口签名、JDBC 实现、她的 9 条单测全部原样保留；另补 2 条跨包联动断言。
  范曦蓓按 `docs/P2_验收操作卡.md` 走一遍页面、采 6～8 张截图、回填 Excel 即可，无需改代码。

## feat/p3-inout · 阮宇翔 · 出入库与库存 + 库存预警

- 库表：`inbound_order`、`outbound_order`、`inventory`（含 `min_quantity`）
- 接口：`/api/inbound`、`/api/outbound`、`/api/inventory`、`/api/inventory/threshold`、`/api/warnings`
- 页面：入库、出库、单据查询、库存与阈值设置
- 事务内联动：入库加库存 / 出库扣库存 / 数量非法与库存不足拦截 / 低于阈值生成预警 / 补货或调阈值后预警解除
- 自测：入库后库存增加、出库后减少、不足拦截、单据与库存一致、阈值边界、预警重算
- ⚠️ 接上 MySQL 后，请**实测一次「重启服务后数据仍可查询」**并截图给整合人陈硕——这条目前是内存数据，不能写进报告

## feat/p4-env · 柳萤 · 环境数据 + 温湿度超限告警

- 库表：`env_data`
- 接口：`/api/env-data`（录入/组合查询/批量导入）、`/api/env-data/alarms`（超限告警列表）
- 页面：录入、查询、批量导入、告警列表
- 加分 G-01：温度/湿度超阈值自动进告警列表，首页看板显示告警数
- 自测：录入、组合筛选、批量导入、超限自动生成告警

## feat/p5-dashboard · 王润泽 · 首页看板与备份 + 报表导出

- 库表：`backup_log`
- 接口：`/api/dashboard/summary`、`/api/dashboard/export`（CSV）、`/api/backup`、`/api/backups`
- 页面：首页看板（含预警卡片、告警数）、备份日志
- 加分 G-02：导出 CSV 带 BOM，中文不乱码
- 交付：5 张原型截图 + 一段全链路录屏、追踪矩阵、测试记录、部署 README、参考文献与调研记录
- 自测：看板汇总数正确、导出可打开、备份生成日志、仓管员备份被拦

## feat/p6-base · 陈硕 · 整合与统稿（工程底座已由高兴交付，不对外分派）

统一返回体 `{code, message, data}`、全局异常、跨域、AuthInterceptor 骨架、路由与菜单、公共组件、schema 命名规范、`openapi.yaml` 契约冻结（以上底座内容已由高兴交付，本分支后续只做整合与统稿）。

---

## PR 模板（提 PR 时原样复制填写）

```
分支：feat/pX-xxx
功能包：P? · <名称>
负责人：<姓名>

【本 PR 做了什么】
- 建表：
- 接口（对照 openapi.yaml 路径）：
- 页面：

【自测结果】
- 通过的测试（Excel 用例编号）：
- 截图（文件名）：
- 全链路是否跑通：是 / 否

【自查三项】
- [ ] 字段名与 openapi.yaml / schema.sql / 报告数据字典完全一致
- [ ] 没有偷偷加范围外功能（气象、IoT、GPS、GIS、供应链网络风险预警、智能调度）
- [ ] 本地能启动、能跑通，没动 main、没改报告

【卡点 / 需要整合人协调】
```

> 整合人（陈硕）收到 PR 只查这三样：字段名对不对、有没有范围外功能、能不能跑通。三项过了才合进 `main`。
