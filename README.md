# Grain Shield 一期 · 基层小型粮仓基础管理系统

> 课程设计《信息系统分析与设计》小组作业 · 6 个功能包 · 6 人分领 · 组长高兴（已交付 P6 底座与 P1）· **整合人陈硕**
> 本工程是**可运行骨架 + 冻结契约**：默认走内存实现，不装 MySQL 也能跑通全链路；接真实库的双实现已由 P1 / P2 / P3 / P4 / P5 落地，可用配置切换。
> **2026-12-02 整合人陈硕完成代码整合**：6 个功能包全部合并 main（P2 为范曦蓓 PR #3 交付）；
> 内存模式统一为 `common/DemoDataStore`，跨模块数字已联动。见 `docs/整合验收报告.md`、`docs/运行指南_手把手.md`。
> **2026-12-03 按老师课堂补充要求（F-11）新增「湖北粮食供应链」板块**：以湖北省统计局等
> 19 条官方公开统计为数据快照，新增 `/api/supply/*` 共 14 个接口操作、第 10 个页面与入库单产地溯源联动。
> 范围口径以 `docs/一期范围清单.md v1.2` 为唯一事实源：**仓库仍是重点，供应链是补充上下游上下文**，
> 二期的「供应链网络风险预警 / 韧性评估 / GIS / 智能调度」仍不实现，报告中严禁混写。

---

## 一、现在就启动（每人先做这一步）

### 后端（二选一）

**方式 A：IntelliJ IDEA（推荐，不用装 Maven）**
`File → Open → 选择 server/pom.xml → 作为项目打开` → 等待依赖下载完 →
右键 `GrainShieldApplication.java` → `Run`。控制台出现 `Grain Shield backend ready` 即成功。

**方式 B：命令行**（需 Maven 3.6+）

```bash
cd server
mvn spring-boot:run
```

启动后验证：浏览器打开 <http://localhost:8080/api/roles> —— 未登录应返回
`{"code":401,"message":"未登录或登录已过期","data":null}`。
**没有 `/api/health` 接口**，别用旧文档里那个地址验证。

> 仓库 `pom.xml` 的编译目标是 `java.version=8`，JDK 8 / 11 / 17 均可；本机用 JDK 25 时若报
> `InaccessibleObjectException`，在 VM options 加 `--add-opens java.base/java.lang=ALL-UNNAMED`。

### 前端（Node 18+）

```bash
cd web
npm install
npm run dev
```

打开 <http://localhost:5173> → 应看到登录页。Vite 已把 `/api/**` 代理到 8080，
**不需要配跨域、不需要改 baseURL**。

### 单端口演示 / 公网发布（整合新增）

`web/serve.js` 把「前端构建产物 + `/api` 反向代理」合并到一个 HTTP 服务，
只需暴露一个端口，便于课堂投屏、内网穿透或云端托管：

```bash
cd web
npm run build          # 生成 dist/
npm start              # 默认 http://localhost:4173，读 PORT 环境变量
```

启动时自动探测 `GS_API`（默认 `http://127.0.0.1:8080`）：

- 后端可达 → 请求走**真实 Spring Boot**，数据来自 `common/DemoDataStore`；
- 后端不可达（例如云端沙箱没有 Java 运行时）→ 自动切到 `web/demoApi.js`，
  它实现**完全相同的 `{code,message,data}` 契约、基线数据与联动规则**，
  `scripts/regression_check.py` 的全量接口回归在其上同样全绿。
  湖北供应链板块的 `/api/supply/*` 由 `web/supplyData.js` + `demoApi.js` 双端镜像，
  与 Spring Boot 后端读同一份 `hubei_grain_data.json`，本地与公网数据一致。

可用 `GS_MODE=demo` 强制走镜像；`PORT` / `GS_API` / `GS_DIST` 均可用环境变量覆盖。

### 演示账号（默认来自 `p1/InMemorySysUserRepository.java`，切 `jdbc` 后来自 `db/demo_data.sql`）

| 账号 | 密码 | 角色 | 能做什么 |
|---|---|---|---|
| `admin` | `123456` | admin 管理员 | 全部，含基础资料增删改、阈值设置、用户管理、备份 |
| `keeper` | `123456` | keeper 仓管员 | 查询、出入库登记、环境录入（增删改会被后端 403 拦下） |
| `keeper2` | `123456` | keeper 仓管员 | 同上 |

登录后 token 放在 `localStorage.gs_token`，后续请求自动带 `Authorization` 头。
`common/DemoDataStore.java` 是内存模式的**唯一数据仓**（粮仓 / 品种 / 库存 / 单据 / 环境 / 备份日志，
基线严格 = `db/demo_data.sql`）；账号与会话数据在 `p1/` 包。整合前各包各持一份内存快照（含已删除的 `MockStore`），
导致看板不联动，现已统一。

### 数据库：默认内存，可切 MySQL

默认 `grainshield.auth.storage=memory`、`grainshield.p5.storage=memory`，**不装 MySQL 也能启动并演示全链路**。
`pom.xml` 已包含 `mysql-connector-j` 与 `spring-boot-starter-jdbc`，**不要再补依赖**。要接真实库时：

```bash
mysql -u root -p -e "CREATE DATABASE grain_shield DEFAULT CHARSET utf8mb4;"
mysql -u root -p grain_shield < db/schema.sql
mysql -u root -p grain_shield < db/demo_data.sql
```

顺序固定 `schema.sql` → `demo_data.sql`。然后在 `application.yml` 里对齐这几处：

| 配置 | 作用 | 当前默认 |
|---|---|---|
| `spring.datasource.*` | 不再使用 | main 上**不配置**（含 P3 / P4）；各功能包用各自的 `jdbc-*` 独立参数按 storage 开关接库，避免 Hikari 启动即取连接把整个后端拖挂 |
| `grainshield.auth.storage` | P1 账号与会话 | `memory` / 改 `jdbc` 走 `sys_user` 表 |
| `grainshield.p2.storage` | P2 粮仓台账与品种 | `memory`（默认，委托 `DemoDataStore`）/ 改 `jdbc` 走 `granary` / `grain_type` 表；已合并 main |
| `grainshield.p3.storage` | P3 出入库与库存 | `memory`（默认）/ 改 `jdbc` 走 `inventory` 等表；已随 PR #2 合入 main |
| `grainshield.p4.storage` | P4 环境数据与超限告警 | `memory`（默认）/ 改 `jdbc` 走 `env_data` 表；已合并 main |
| `grainshield.p5.storage` | P5 看板聚合 SQL 与备份 | `memory` / 改 `jdbc` 走聚合查询 |

> ✅ **P3 已合并 main（PR #2 / `dd4a1b3`）**：阮宇翔在 `6cf258a` 移除 `spring.datasource` 的 3307 本机配置，
> 改为 `grainshield.p3.storage=memory|jdbc` 开关、默认 `memory`，冲突在 `9a65b1c` 解决。
> **合并后的两件待办已在整合阶段完成**：① TC-19 改走「页面操作 + 两个接口同时核对」，见
> `docs/整合验收报告.md` 的 16 项接口回归；② `InventoryServiceTest` 补齐 7 条，6 个包现均有单测。

---

## 二、目录结构（真实文件，别照旧文档找）

```
grain-shield/
├── openapi.yaml                  # 契约 v1.2：33 个既有 + 14 个 /api/supply/* 操作（共 47），唯一事实源
├── README.md
├── docs/
│   ├── 一期范围清单.md           # v1.2：必做 11 项（含 F-11 湖北供应链）+ 加分 2 项 + 二期不做
│   ├── 分支与合并规范.md
│   ├── 分支TODO与PR模板.md
│   ├── 全链路演示脚本.md         # 截图与录屏的采集顺序
│   ├── P1_设计说明.md  /  P1_高兴任务_操作卡.md
│   ├── P4_设计说明.md  /  P4_验收操作卡.md
│   ├── P5_设计说明.md  /  P5_王润泽任务_操作卡.md
│   ├── P2_设计说明.md  /  P2_验收操作卡.md
│   ├── 整合验收报告.md  /  运行指南_手把手.md     # 整合人陈硕（第九节为 F-11 验收）
│   └── 一期范围清单 / 分支与合并规范 / 分支TODO与PR模板 / 全链路演示脚本
├── db/
│   ├── schema.sql                # 建表（含 grain_type、inventory.min_quantity；F-11 不改表）
│   └── demo_data.sql
├── server/                       # Spring Boot 2.7，默认内存实现即可启动
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── resources/
│       │   │   ├── application.yml
│       │   │   └── supply/hubei_grain_data.json  # 19 条官方出处的湖北真实数据快照
│       │   └── java/com/grainshield/
│       │       ├── GrainShieldApplication.java
│       │       ├── common/        # P6 公共件：Result / 异常 / 拦截 / DemoDataStore（统一数据仓）
│       │       ├── controller/    # 5 个 Controller，按功能包分文件
│       │       ├── p1/            # 登录与权限（已完成，其余包的参考样板）
│       │       ├── p2/            # 粮仓台账与品种（范曦蓓交付 10 类，内存实现委托 DemoDataStore）
│       │       ├── p3/            # 出入库与库存（已合并 main：Service + 3 个 Repository）
│       │       ├── p4/            # 环境数据与超限告警（Service + 内存/JDBC 双 Repository）
│       │       ├── p5/            # 看板 / 导出 / 备份（已合并 main）
│       │       └── supply/        # F-11：SupplyController / SupplyService / SupplyTraceStore
│       └── test/java/com/grainshield/   # common / p1 / p2 / p3 / p4 / p5 共 63 条单测
├── web/                          # Vue 3 + Vite
│   ├── package.json  vite.config.js  index.html
│   ├── serve.js  demoApi.js  supplyData.js  # 单端口演示 / 云端镜像 / 供应链数据源
│   └── src/
│       ├── api/index.js           # 全站唯一请求封装（禁止各页面自己写 fetch）
│       ├── router/index.js
│       ├── layouts/MainLayout.vue  # 侧栏 9 项（含「湖北粮食供应链」）
│       ├── styles.css             # 全站唯一样式
│       └── views/                 # 10 个页面（含 Supply.vue），按功能包分区
└── screenshots/                  # 6 张真实界面截图（已采集）
```

---

## 二·五、当前进度与验证结果（截至 2026-12-01）

| 功能包 | 负责人 | 状态 | 已交付内容 |
|---|---|---|---|
| P6 工程底座 | 高兴 | ✅ 已合并 main | 契约 33 接口、9 张表、前后端骨架、README、6 条分支 |
| P1 登录与权限 | 高兴 | ✅ 已合并 main | `p1/` 8 文件、8 接口、SHA-256 口令、token TTL / 登出 / 踢下线、15 条单测 |
| P5 看板 / CSV / 备份 | 王润泽 | ✅ 已合并 main（PR #1） | `p5/` 8 文件、聚合 SQL、CSV 导出、备份真实落盘、11 条单测、6 张截图 |
| P3 出入库 / 库存 / 预警 | 阮宇翔 | ✅ 已合并 main（PR #2） | `6cf258a` + `9a65b1c`：`p3/` 4 文件、3 个 Vue 页面、17 项自测、TC-24 重启落库一致；`p3.storage=memory|jdbc` 开关；**整合阶段补 `InventoryServiceTest` 7 条** |
| P2 粮仓台账 + 品种 | 范曦蓓 | ✅ 已合并 main（PR #3 / `39c7b9c`） | `p2/` 10 类（两实体 / 两接口 / 两 Service / 内存+JDBC 双实现）、`GranaryController` 接线、`p2.storage` 开关、9 条单测；**整合阶段把两个内存仓储由 `MockStore` 切到 `DemoDataStore`**，业务规则与接口签名未改，另补 2 条跨包联动断言 |
| P4 环境数据 + 超限告警 | 柳萤 | ✅ 已合并 main（`04ae0c9`） | `p4/` 6 类 + 内存/JDBC 双实现、957 行页面、12 条单测、8 项接口实测；阈值 26/65 四处统一；`BatchResult` 已补登记；改造记录见 `docs/P4_设计说明.md` |
| 整合与统稿 | 陈硕 | ✅ 代码整合已完成（v3） | 6 包全部合并 main；`common/DemoDataStore` 统一内存数据源；补 P3 单测 7 条 + 跨包联动 3 条；修 `setThreshold` 粮仓存在校验、阈值 35/80→26/65、参数错误 500→400；**合并王润泽 PR #4**（阈值下发 / 端到端验收记录 / 6 张截图）、补 P4 粮仓存在校验（单条 + 批量）；UI 收尾（看板阈值同源、用户启用 / 改密码按钮）；`mvn test` **63/63**、`npm run build` 成功、接口回归全绿。**报告统稿 / Excel 用例待补** |
| **F-11 湖北粮食供应链** | **陈硕** | ✅ 已落地（v4，2026-12-03） | 老师课堂补充要求：19 条官方出处数据快照、`/api/supply/*` 14 个操作、第 10 个页面 `Supply.vue`、侧栏第 9 项、`Inbound.vue` 产地溯源联动、CSV 导出；范围清单 v1.2 / 契约 v1.2.0 / 验收报告第九节同步；`mvn test` 63/63、`npm run build` 通过、Java 与 Node 双后端数据一致 |

**验证结果（标明来源，未实测的不算已验证）**

- 单元测试（整合后本机 `mvn test`）：P1 16 + P2 11 + P3 7 + P4 14 + P5 12 + 跨包联动 3 = **63/63 全绿**
  （整合前 47 条；新增 P2 联动 2、P3 7、跨包 3、P4 粮仓校验 2、P5 阈值下发 1）
- 合并后可运行性：P2 合并后 main **47/47 全绿**、`npm run build` 2.45s、后端 2.07 秒启动；
  整合后复跑 **63/63 全绿**、`npm run build` 成功（9 页面）、无 datasource 报错
- 接口回归：骨架阶段 25/25；P2 合并后 main 上 **10/10 通过**；P4 **8/8 通过**；
  **整合后 memory 模式 23/23 全链路通过**（建仓 3→4、入库后看板 4050→4250、阈值预警 1→2→1、
  出库不足拦截、环境告警 2→3、CSV / 备份落盘 / 越权 403），见 `docs/整合验收报告.md`
- P4 接口实测（本机真实请求，**8/8 通过**）：未登录 401、20 条预置数据、录入、批量部分成功（`success_count=1 / failed_count=1` + 失败明细）、告警 3 条（26/65）、自定义阈值、日期区间、错误 400；见 `docs/P4_验收操作卡.md`
- P2 接口实测（合并后 main 上真实请求，**10/10 通过**）：未登录 401、admin 登录、列表 3 条、新增（不带 keeper 时 `keeper_id` 为 null）、重复编号 400、名称空白 400、删有库存仓 400（"已有库存 2000 吨"）、删空仓 200、品种 3 条、keeper 新增 403
- **跨模块一致性（整合前未通过 → 整合后已修复）**：原 `p5.storage=memory` 下新增 2 个粮仓，看板 `granary_count` 仍为 3；
  P5 内存实现自持一份演示快照（3 仓 / 4 条库存 / 3 条环境），不读 P2/P3/P4 写入的数据，README 曾记录为「已知断点」。
  整合后新增 `common/DemoDataStore`，P2/P3/P4/P5 内存实现全部委托同一数据仓（基线 = `db/demo_data.sql`），
  上述 23 项接口回归证明数字全联动；另补 `DemoDataStoreTest` 3 条 + `GranaryServiceTest` 联动 2 条作为跨包证据
- P5 实测（王润泽本机 MySQL 8.0.29 自测，未在统一环境复现）：jdbc 模式备份落盘 **10,267 字节**；
  导入临时库后 **9 张表全部重建可恢复**；keeper 登录执行手动备份被 **403** 拦截；CSV 带 BOM、4 个品种正确导出；
  看板聚合动态：基线 4050 → 入库 100 吨变 4150 → 玉米补货到 150 吨后库存预警归零（TC-19 未走页面链路，P3 已合并，待重跑）
- 界面截图：`screenshots/` **6 张**（登录 / 粮仓台账 / 出入库与库存 / 环境数据 / 首页看板 / keeper 越权 403）；
  **PR #4 已按 jdbc 真库数据重拍**，旧图「城东粮仓」与新基线「城东一号仓」不一致的问题已解决
- 持久化：TC-24「重启后端后库存 / 单据 / 预警数据一致」是**阮宇翔在其本机 MySQL 实例上的自测结论**，尚未在统一环境复现
- **jdbc 口径（别写错）**：王润泽 PR #4 在其**本机 MySQL 8.0** 上完成五个 `storage=jdbc` 的全链路端到端验收
  （TC-24 重启落库、TC-20 五并发、CSV 359 字节、备份 10,395 字节），证据见 `docs/P5_端到端验收记录.md`；
  **整合环境本机无 MySQL，未独立复现**，报告里写「组员本机实测有记录，统一环境待复现」，不要写成「本机已验证 jdbc」

---

## 三、六个人的文件边界（越界就会合并冲突）

| 成员 | 功能包 | 主要改这些文件 | 不动 |
|---|---|---|---|
| **高兴**（底座已交付）/ **陈硕**（整合接手） | P6 底座 + 整合 | `openapi.yaml`、`README.md`、`docs/`、`common/**`、`web/src/api/`、`router/`、`layouts/`、`styles.css` | 各功能包 Controller / 页面 |
| 高兴 | P1 登录与权限 | `AuthController.java`、`common/AuthInterceptor.java`、`sys_user`/`sys_role` 表、`views/Login.vue`、`views/System.vue` 用户部分 | 别人的表和接口 |
| 范曦蓓 | P2 粮仓台账 + 品种 | `p2/` 10 类、`GranaryController.java`、`granary`/`grain_type` 表、`views/Granary.vue`、`views/GrainType.vue` | 同上 |
| 阮宇翔 | P3 出入库 / 库存 / 预警 | `p3/` 4 文件、`InboundController.java`、`inbound`/`outbound`/`inventory` 表、`views/Inbound.vue`、`Outbound.vue`、`Inventory.vue` | 同上 |
| 柳萤 | P4 环境数据 + 超限告警 | `p4/` 5 类、`EnvDataController.java`、`env_data` 表、`views/EnvData.vue`、`docs/P4_*` | 同上 |
| 王润泽 | P5 看板 / 导出 / 备份 | `DashboardController.java`、`backup_log` 表、`views/Dashboard.vue`、`System.vue` 备份部分、`screenshots/` | 同上 |

**每人一条独立分支，只提 PR，不直接 push main。main 由整合人陈硕合并（仓库 owner 高兴需在保护规则里放行）。**

---

## 四、Git 分支规范

```
main                    受保护，由整合人陈硕合并
feat/p6-base            陈硕（整合与统稿；骨架/契约/公共件已由高兴交付）
feat/p1-auth            高兴
feat/p2-granary         范曦蓓（已合并 main）
feat/p3-inout           阮宇翔
feat/p4-env             柳萤（已合并 main）
feat/p5-dashboard       王润泽
```

```bash
git clone https://github.com/Hipiotm7/food-system.git
cd grain-shield
git checkout -b feat/p2-granary origin/main   # 以范曦蓓为例

git add . && git commit -m "feat(p2): 粮仓台账 CRUD"
git push -u origin feat/p2-granary
# 在 Git 平台提 Pull Request → 整合人陈硕 review → 合并进 main
```

合并顺序是**接口依赖**，不是排班：`p6 → p1 → p2 → p3/p4/p5 并行 → 整合`
（目前 p6 / p1 / p2 / p3 / p4 / p5 **全部已合并 main**，6 个功能包齐全）。
被别人的接口卡住时，按 `openapi.yaml` 的字段用 mock 数据先跑，不要干等、不要自己编字段名。

---

## 五、契约三条铁律

1. **字段名三处同名**：`db/schema.sql` 列名 = `openapi.yaml` 字段 = 前端表单字段名，全链路 `snake_case`。禁止 Java 里写 `granaryCode` 再映射回去。
2. **统一返回体**：`{ "code": 200, "message": "success", "data": ... }`。**是 `message` 不是 `msg`**。code 语义固定：200 成功 / 400 参数错 / 401 未登录 / 403 无权限 / 500 服务异常。
3. **改契约先找整合人陈硕**：任何字段增删改必须先改 `openapi.yaml` 并在群里同步，禁止口头约定。

---

## 六、骨架已经做了什么 / 各组员要做什么

**P6 已做（启动即可演示）**

- 统一返回体、全局异常、跨域、`Authorization` 鉴权拦截器（管理员接口挡 403）
- 内存 `DemoDataStore` 统一数据仓：3 仓 / 3 品种 / 4 条库存（含 1 条低库存预警）/ 20 条环境记录（含 2 条超限）/ 3 入库单 + 1 出库单，基线 = `db/demo_data.sql`
- 33 个既有接口全部可用：登录权限、粮仓与品种 CRUD、出入库（含数量无效 / 库存不足拦截）、库存联动、阈值设置与库存预警、环境录入 / 批量导入 / 超限告警、看板汇总、CSV 导出、备份日志
- 另有 F-11 湖北粮食供应链 14 个 `/api/supply/*` 操作（overview / kpi / chain / annual / cities / varieties / procurement / prices / trades / logistics / sources / trace GET+POST / export），数据来自项目内 19 条官方出处快照
- 10 个 Vue 页面全部可操作（第 10 页为「湖北粮食供应链」），能跑通全链路并采集截图

**已完成的分层样板：6 个功能包同一套结构（新包照 `p1/` 复制）**

P1 / P2 / P3 / P4 / P5 都已经按「Service + Repository + 内存/JDBC 双实现 + 配置开关」落地，
**6 个包均有单测（P3 的 `InventoryServiceTest` 在整合阶段补齐 7 条）**。
内存实现统一委托 `common/DemoDataStore`，不要再从 `MockStore` 起步（该类已删除）：

```
pN/XxxRepository.java        # 接口，只声明取数方法
pN/InMemoryXxxRepository.java  # 默认实现，委托 common/DemoDataStore，零依赖可演示
pN/JdbcXxxRepository.java      # MySQL 实现，application.yml 加 xxx.storage=memory|jdbc 开关
pN/XxxService.java            # 业务规则 + @Transactional
src/test/.../XxxServiceTest.java
```

Controller 只做参数转发、不改字段名，路径与 `openapi.yaml` 保持一致。

**各组员剩余工作（文件里标了 `TODO(Px-姓名)`）**

- P2 已完成并合并（`39c7b9c`，范曦蓓交付）：`p2/` 10 类 + `GranaryController` 接线；整合阶段把两个内存仓储
  从 `MockStore` 切到 `DemoDataStore`，业务规则与接口签名未改，可作第二个参考样板
- 补自己那块的单元测试 / 测试记录，写进 Excel「测试用例」（P3 的 7 条已在整合阶段补齐）
- 每块交一份不超过半页的《模块实现说明》给整合人陈硕统稿
- 已完成的加分项：P1 口令 SHA-256 哈希、P3 事务防超卖、P4 温湿度超限告警、P5 备份真实落盘与 CSV 导出；图表美化有余力再做

**范围外，一律不做**：气象 API、交通路网、IoT 传感器、车载 GPS 等**实时第三方接口**，供应链网络风险预警、GIS、韧性评估、智能调度、Redis、灰度升级、增量备份。这些只写进报告的「二期愿景」。
**例外（老师课堂补充要求，已在一期实现）**：F-11 湖北粮食供应链板块 —— 官方公开统计的**离线快照**（附 19 条出处 URL / 发布日期）+ 本组自建 `/api/supply/*` 查询接口 + 第 10 个页面 + 入库单溯源联动，见 `docs/一期范围清单.md v1.2` 与 `docs/整合验收报告.md` 第九节。
注意区分三件事，文档中不要混写：① 老师要的**「库存预警」= 库存低于阈值**（一期）；② **「湖北粮食供应链板块」= 真实统计数据的查询展示**（一期，F-11）；③ **「供应链网络风险预警」= 多源实时数据风险建模**（二期愿景，本期不实现）。

---

## 七、验收前必做

- [x] 全链路**接口层**跑通（整合阶段 23 项回归全过，memory 模式，见 `docs/整合验收报告.md`）；
  ✅ 原「已知断点」已修复：P2/P3/P4/P5 内存实现统一委托 `common/DemoDataStore`，看板随建仓 / 入库 / 环境录入实时变化
- [ ] 全链路**页面**走查：按 `docs/运行指南_手把手.md` 从登录到导出 CSV 走一遍（TC-19 页面链路）
- [x] **UI 收尾**（已完成）：`Dashboard.vue` 趋势表改读 `summary` 下发的 `temperature_max` / `humidity_max`
  （26/65）并在标题显示阈值；`System.vue` 用户管理补「启用」与「改密码」按钮，见 `docs/整合验收报告.md` 第 8.3 节；
  剩余可选：新建台账后下拉自动刷新
- [x] `screenshots/` 6 张真实界面截图已采集；**建议按新基线重拍**（粮仓名现为「城东一号仓」，旧图是「城东粮仓」）
- [x] P3 已合并 main（PR #2）；`application.yml` 冲突已在 `9a65b1c` 解决，`p2/p3/p4/p5.jdbc-*` 均为 `3306 / root / root`
- [x] P2 已合并 main（PR #3 / `39c7b9c`，范曦蓓交付 10 类 + 9 条单测）；整合阶段数据源改为 `DemoDataStore`，另补 2 条跨包联动断言
- [x] 补 `InventoryServiceTest`（7 条，整合阶段完成）
- [ ] P4 合并后待办：采集 P4 页面截图、把 `p4.storage=jdbc` 落库路径在装了 MySQL 的机器上实测、回填 Excel 用例
- [ ] Excel「测试用例」26 条有实际执行结果，「追踪矩阵」12 条已填
- [ ] 报告里「尚未完成编码」「未经代码验证」「按课程演示场景估算」等过期措辞已回改
- [ ] 全篇系统名、Vue 3、Spring Cloud、章节编号、图号统一
- [x] `docs/一期范围清单.md` v1.2 / `openapi.yaml` v1.2.0 / 报告口径一致；报告中「供应链 = 二期愿景」的旧表述已清除
- [x] F-11 湖北粮食供应链：19 条出处快照、`/api/supply/*` 14 个操作、第 10 页、侧栏第 9 项、入库溯源联动、CSV 导出，见 `docs/整合验收报告.md` 第九节
- [x] 报告、看板、分工表、Excel、开工信息包与仓库 README 的署名口径一致（组长高兴 / 整合人陈硕）
- [ ] 公网链接重新发布后按确认稿实拍复核（登录页 / 供应链页 / 手机端 9 项菜单）
