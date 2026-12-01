# Grain Shield 一期 · 基层小型粮仓基础管理系统

> 课程设计《信息系统分析与设计》小组作业 · 6 个功能包 · 6 人分领 · 组长高兴（已交付 P6 底座与 P1）· **整合人陈硕**
> 本工程是**可运行骨架 + 冻结契约**：默认走内存实现，不装 MySQL 也能跑通全链路；接真实库的双实现已由 P1 / P3 / P4 / P5 落地，可用配置切换。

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

### 演示账号（默认来自 `p1/InMemorySysUserRepository.java`，切 `jdbc` 后来自 `db/demo_data.sql`）

| 账号 | 密码 | 角色 | 能做什么 |
|---|---|---|---|
| `admin` | `123456` | admin 管理员 | 全部，含基础资料增删改、阈值设置、用户管理、备份 |
| `keeper` | `123456` | keeper 仓管员 | 查询、出入库登记、环境录入（增删改会被后端 403 拦下） |
| `keeper2` | `123456` | keeper 仓管员 | 同上 |

登录后 token 放在 `localStorage.gs_token`，后续请求自动带 `Authorization` 头。
内存模式的数据统一由 `common/DemoDataStore` 提供（基线 = `db/demo_data.sql`），
P2～P5 的内存仓储都是它的薄委托，所以**页面之间数字实时联动**；账号数据在 `p1/` 包，不在这个数据仓里。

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
| `spring.datasource.*` | 不再使用 | main 上**不配置**；各功能包用各自的 `jdbc-*` 独立参数按 storage 开关接库，避免 Hikari 启动即取连接把整个后端拖挂 |
| `grainshield.auth.storage` | P1 账号与会话 | `memory` / 改 `jdbc` 走 `sys_user` 表 |
| `grainshield.p2.storage` | P2 粮仓台账与品种 | `memory`（默认）/ 改 `jdbc` 走 `granary`、`grain_type` 表 |
| `grainshield.p3.storage` | P3 出入库与库存 | `memory`（默认）/ 改 `jdbc` 走 `inventory` 等表；已随 PR #2 合入 main |
| `grainshield.p4.storage` | P4 环境数据与超限告警 | `memory`（默认）/ 改 `jdbc` 走 `env_data` 表；已合并 main |
| `grainshield.p5.storage` | P5 看板聚合 SQL 与备份 | `memory` / 改 `jdbc` 走聚合查询 |

> ✅ **P3 已合并 main（2026-12-01 09:05，PR #2 / `dd4a1b3`）**：阮宇翔在 `6cf258a` 已移除
> `spring.datasource` 的 `localhost:3307` 免密码与本机绝对路径，改为
> `grainshield.p3.storage=memory|jdbc` 开关、默认 `memory`，并补了
> `InMemoryInventoryRepository` / `JdbcInventoryRepository`；`application.yml` 冲突在 `9a65b1c`
> 融合两边注释后解决。Hikari 启动失败风险已消除，没装 MySQL 的人 clone 下来照样能跑全链路，
> `p2/p3/p4/p5.jdbc-*` 均为 `3306 / root / root`。
> ✅ **整合阶段已补**：`InventoryServiceTest`（7 条）、`setThreshold` 的粮仓存在校验
> （原来给不存在的仓设阈值会产生 `granary_code = "-"` 的孤儿库存行）。

---

## 二、目录结构（真实文件，别照旧文档找）

```
grain-shield/
├── openapi.yaml                  # 契约 v1.1：33 个接口操作，唯一事实源
├── README.md
├── docs/
│   ├── 一期范围清单.md           # 必做 5 项 + 加分 2 项 + 二期不做
│   ├── 分支与合并规范.md
│   ├── 分支TODO与PR模板.md
│   ├── 全链路演示脚本.md         # 截图与录屏的采集顺序
│   ├── 运行指南_手把手.md        # 从 0 跑通系统 + 七步演示 + 排错
│   ├── 整合验收报告.md           # 逐人完成度 / 问题 / 整改 / 实测结果
│   ├── P1_设计说明.md  /  P1_高兴任务_操作卡.md
│   ├── P2_设计说明.md  /  P2_验收操作卡.md
│   ├── P4_设计说明.md  /  P4_验收操作卡.md
│   └── P5_设计说明.md  /  P5_王润泽任务_操作卡.md
├── db/
│   ├── schema.sql                # 建表（含 grain_type、inventory.min_quantity）
│   └── demo_data.sql
├── server/                       # Spring Boot 2.7，默认内存实现即可启动
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── resources/application.yml
│       │   └── java/com/grainshield/
│       │       ├── GrainShieldApplication.java
│       │       ├── common/        # P6 公共件：Result / 异常 / 拦截 / DemoDataStore
│       │       ├── controller/    # 5 个 Controller，按功能包分文件
│       │       ├── p1/            # 登录与权限
│       │       ├── p2/            # 粮仓台账与品种（Service + 内存/JDBC 双仓储）
│       │       ├── p3/            # 出入库与库存（Service + 3 个 Repository）
│       │       ├── p4/            # 环境数据与超限告警（Service + 内存/JDBC 双 Repository）
│       │       └── p5/            # 看板 / 导出 / 备份
│       └── test/java/com/grainshield/   # p1/p2/p3/p4/p5 + common，共 57 条
├── web/                          # Vue 3 + Vite
│   ├── package.json  vite.config.js  index.html
│   └── src/
│       ├── api/index.js           # 全站唯一请求封装（禁止各页面自己写 fetch）
│       ├── router/index.js
│       ├── layouts/MainLayout.vue
│       ├── styles.css             # 全站唯一样式
│       └── views/                 # 9 个页面，按功能包分区
└── screenshots/                  # 6 张真实界面截图（已采集）
```

---

## 二·五、当前进度与验证结果（截至 2026-12-01）

| 功能包 | 负责人 | 状态 | 已交付内容 |
|---|---|---|---|
| P6 工程底座 | 高兴 | ✅ 已合并 main | 契约 33 接口、9 张表、前后端骨架、README、6 条分支 |
| P1 登录与权限 | 高兴 | ✅ 已合并 main | `p1/` 8 文件、8 接口、SHA-256 口令、token TTL / 登出 / 踢下线、15 条单测 |
| P5 看板 / CSV / 备份 | 王润泽 | ✅ 已合并 main（PR #1） | `p5/` 8 文件、聚合 SQL、CSV 导出、备份真实落盘、11 条单测、6 张截图 |
| P3 出入库 / 库存 / 预警 | 阮宇翔 | ✅ 已合并 main（PR #2） | `p3/` 4 文件、3 个 Vue 页面、17 项自测、TC-24 重启落库一致；`p3.storage` 开关；整合阶段补 7 条单测 |
| P2 粮仓台账 + 品种 | 范曦蓓 | ✅ 整合阶段补齐（待本人确认） | `p2/` 5 文件（Service + 内存/JDBC 双仓储）、8 接口、9 条单测、设计说明 + 验收操作卡；编号唯一 / 有库存禁删 / 品种唯一 |
| P4 环境数据 + 超限告警 | 柳萤 | ✅ 已合并 main（`04ae0c9`） | `p4/` 6 类 + 内存/JDBC 双实现、957 行页面、12 条单测、8 项接口实测；阈值 26/65 四处统一 |
| 整合与统稿 | 陈硕 | 🟡 代码整合完成，报告统稿待做 | 统一内存数据源 `DemoDataStore`、跨包联动测试、全链路接口回归 16/16、验证报告与运行指南 |

**验证结果（标明来源，未实测的不算已验证）**

- 单元测试：**57/57 全绿**（P1 15 + P2 9 + P3 7 + P4 12 + P5 11 + 跨包联动 3），
  整合阶段本机 `mvn test` 实跑
- 前端：`npm run build` 成功（40 模块 / 9 页面，1.48s）
- 接口全链路回归（整合后，memory 模式，本机真实请求 **16/16 通过**）：
  未登录 401 → 登录 → 建仓（G-004，看板 3→4）→ 建品种 → 入库 100 吨（单据生成、库存 0→100）
  → 阈值 200（预警 1→2、明细含 G-004）→ 补货至 200（预警回落 1）→ 出库 99999（400 库存不足）
  → 环境 38℃/85%（告警 2→3）→ 看板（库存 4050→4250、环境 20→21）→ CSV 导出（BOM 正常）
  → 备份落盘 683 字节 + 日志 → 有库存禁删（400）→ keeper 越权 403 / 查询放行 → 更新粮仓
- 骨架阶段接口回归 25/25、P3 的 17 项、P5 的本机 MySQL 自测仍有效，但**未在统一环境复跑**
- P4 接口实测 8/8（本机真实请求）
- 界面截图：`screenshots/` 6 张（登录 / 台账 / 出入库与库存 / 环境数据 / 首页看板 / keeper 越权 403）；
  数据口径已统一为 `db/demo_data.sql`，旧截图的粮仓名可能需要按新基线重拍
- 持久化：TC-24 是**阮宇翔在其本机 MySQL 实例上的自测结论**，尚未在统一环境复现
- **未验证**：`auth/p2/p3/p4/p5.storage=jdbc` 五条落库路径，本机无 MySQL，不能写进报告的「已验证」

---

## 三、六个人的文件边界（越界就会合并冲突）

| 成员 | 功能包 | 主要改这些文件 | 不动 |
|---|---|---|---|
| **高兴**（底座已交付）/ **陈硕**（整合接手） | P6 底座 + 整合 | `openapi.yaml`、`README.md`、`docs/`、`common/**`、`web/src/api/`、`router/`、`layouts/`、`styles.css` | 各功能包 Controller / 页面 |
| 高兴 | P1 登录与权限 | `AuthController.java`、`common/AuthInterceptor.java`、`sys_user`/`sys_role` 表、`views/Login.vue`、`views/System.vue` 用户部分 | 别人的表和接口 |
| 范曦蓓 | P2 粮仓台账 + 品种 | `p2/` 5 文件、`GranaryController.java`、`granary`/`grain_type` 表、`views/Granary.vue`、`views/GrainType.vue` | 同上 |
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
feat/p2-granary         范曦蓓（实现已由整合按 p1 样板补齐，待本人确认）
feat/p3-inout           阮宇翔
feat/p4-env             柳萤（已合并 main）
feat/p5-dashboard       王润泽
```

```bash
git clone https://github.com/Hipiotm7/food-system.git
cd food-system
git checkout -b feat/p2-granary origin/main   # 以范曦蓓为例

git add . && git commit -m "feat(p2): 粮仓台账 CRUD"
git push -u origin feat/p2-granary
# 在 Git 平台提 Pull Request → 整合人陈硕 review → 合并进 main
```

合并顺序是**接口依赖**，不是排班：`p6 → p1 → p2 → p3/p4/p5 并行 → 整合`
（目前 p6 / p1 / p2 / p3 / p4 / p5 均已进 main，进入验收阶段）。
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
- 内存 `DemoDataStore` 统一数据仓：3 仓 / 3 品种 / 4 条库存（含 1 条低库存预警）/ 20 条环境记录（含 2 条超限告警）/ 3 入库单 + 1 出库单
- 33 个接口全部可用：登录权限、粮仓与品种 CRUD、出入库（含数量无效 / 库存不足拦截）、库存联动、阈值设置与库存预警、环境录入 / 批量导入 / 超限告警、看板汇总、CSV 导出、备份日志
- 9 个 Vue 页面全部可操作，能跑通全链路并采集截图

**已完成的分层样板：照 `p1/` 包写（P2 / P3 / P4 / P5 均已按此落地）**

P1 / P2 / P3 / P4 / P5 都已把「Service + Repository + 内存/JDBC 双实现 + 配置开关」跑通，
新功能包照这个结构复制即可：

```
pN/XxxRepository.java        # 接口，只声明取数方法
pN/InMemoryXxxRepository.java  # 默认实现，委托 common/DemoDataStore，零依赖可演示
pN/JdbcXxxRepository.java      # MySQL 实现，application.yml 加 xxx.storage=memory|jdbc 开关
pN/XxxService.java            # 业务规则（原子性下沉到仓储的 commitXxx）
src/test/.../XxxServiceTest.java
```

Controller 只做参数转发、不改字段名，路径与 `openapi.yaml` 保持一致。

**各组员剩余工作（文件里标了 `TODO(Px-姓名)`）**

- ~~P2：按样板把 `MockStore` 调用换成自己的 Service + Repository~~（整合阶段已完成，见 `p2/`，范曦蓓确认后回填自测记录）
- 补自己那块的单元测试 / 测试记录，写进 Excel「测试用例」
- 每块交一份不超过半页的《模块实现说明》给整合人陈硕统稿
- 已完成的加分项：P1 口令 SHA-256 哈希、P3 事务防超卖、P4 温湿度超限告警、P5 备份真实落盘与 CSV 导出；图表美化有余力再做

**范围外，一律不做**：气象 API、交通路网、IoT 传感器、车载 GPS、供应链网络风险预警、GIS、韧性评估、智能调度、Redis、灰度升级、增量备份。这些只写进报告的「二期愿景」。
注意区分：老师要的**「库存预警」= 库存低于阈值**，与二期愿景的「供应链网络风险预警」是两回事，文档中不要混写。

---

## 七、验收前必做

- [x] 全链路接口层跑通（整合阶段 16 项回归全过，memory 模式，见 `docs/整合验收报告.md`）
- [x] `screenshots/` 6 张真实界面截图（登录 / 台账 / 出入库 / 环境 / 看板 / 越权 403），按 `docs/全链路演示脚本.md` 采集
- [x] P3 已合并 main（PR #2）；`application.yml` 冲突已在 `9a65b1c` 解决，`p2/p3/p4/p5.jdbc-*` 均为 `3306 / root / root`
- [x] 补 `InventoryServiceTest`（7 条，整合阶段完成）；TC-19 的**页面链路**仍需按 `docs/运行指南_手把手.md` 走一遍
- [x] P2 粮仓台账 + 品种完成（整合阶段补齐 `p2/` + 9 条单测，**待范曦蓓按 `docs/P2_验收操作卡.md` 确认**）
- [ ] P4 合并后待办：采集 P4 页面截图、把 `p4.storage=jdbc` 落库路径在装了 MySQL 的机器上实测、回填 Excel 用例
- [ ] 全链路**页面**走查并按新数据口径重拍截图（旧截图的粮仓名是「城东粮仓」，现基线为「城东一号仓」）
- [ ] Excel「测试用例」26 条有实际执行结果，「追踪矩阵」12 条已填
- [ ] 报告里「尚未完成编码」「未经代码验证」「按课程演示场景估算」等过期措辞已回改
- [ ] 全篇系统名、Vue 3、Spring Cloud、章节编号、图号统一
- [ ] `docs/一期范围清单.md` 与报告口径一致
- [x] 报告、看板、分工表、Excel、开工信息包与仓库 README 的署名口径一致（组长高兴 / 整合人陈硕）
