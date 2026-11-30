# Grain Shield 一期 · 基层小型粮仓基础管理系统

> 课程设计《信息系统分析与设计》小组作业 · 6 个功能包 · 5 人分领（高兴兼 P6 与 P1）· **高兴负责整合**
> 本工程是**可运行骨架 + 冻结契约**：不连 MySQL 也能跑通全链路，每人在此之上把 mock 换成真实数据库实现。

---

## 一、现在就启动（高兴先做这一步）

### 后端（二选一）

**方式 A：IntelliJ IDEA（推荐，不用装 Maven）**
`File → Open → 选择 server/pom.xml → 作为项目打开` → 等待依赖下载完 →
右键 `GrainShieldApplication.java` → `Run`。控制台出现 `Grain Shield backend ready` 即成功。

**方式 B：命令行**（需 Maven 3.6+，本机目前没装）

```bash
cd server
mvn spring-boot:run
```

启动后验证：浏览器打开 <http://localhost:8080/api/roles> —— 未登录应返回
`{"code":401,"message":"未登录或登录已过期","data":null}`。
**没有 `/api/health` 接口**，别用旧文档里那个地址验证。

> JDK 推荐 **17**（最稳）；JDK 8/11/21 也能用。若用 JDK 25 启动报 `InaccessibleObjectException`，
> 在 VM options 加 `--add-opens java.base/java.lang=ALL-UNNAMED`。

### 前端（Node 18+）

```bash
cd web
npm install
npm run dev
```

打开 <http://localhost:5173> → 应看到登录页。Vite 已把 `/api/**` 代理到 8080，
**不需要配跨域、不需要改 baseURL**。

### 演示账号（与 `common/MockStore.java` 内置数据一致）

| 账号 | 密码 | 角色 | 能做什么 |
|---|---|---|---|
| `admin` | `123456` | admin 管理员 | 全部，含基础资料增删改、阈值设置、用户管理、备份 |
| `keeper` | `123456` | keeper 仓管员 | 查询、出入库登记、环境录入（增删改会被后端 403 拦下） |
| `keeper2` | `123456` | keeper 仓管员 | 同上 |

登录后 token 放在 `localStorage.gs_token`，后续请求自动带 `Authorization` 头。

### 接真实数据库（各组员接手时再做，现在不用）

```bash
mysql -u root -p -e "CREATE DATABASE grain_shield DEFAULT CHARSET utf8mb4;"
mysql -u root -p grain_shield < db/schema.sql
mysql -u root -p grain_shield < db/demo_data.sql
```

顺序固定 `schema.sql` → `demo_data.sql`。在 `pom.xml` 补 JDBC/MyBatis + MySQL 驱动依赖，
再放开 `application.yml` 里的 `spring.datasource` 注释。

---

## 二、目录结构（真实文件，别照旧文档找）

```
grain-shield/
├── openapi.yaml                  # 契约 v1.0：33 个接口操作，唯一事实源
├── README.md
├── docs/
│   ├── 一期范围清单.md           # 必做 5 项 + 加分 2 项 + 二期不做
│   ├── 分支与合并规范.md
│   └── 全链路演示脚本.md         # 5 张截图 + 录屏的采集顺序
├── db/
│   ├── schema.sql                # 建表（含 grain_type、inventory.min_quantity）
│   └── demo_data.sql
├── server/                       # Spring Boot 2.7，零数据库依赖即可启动
│   ├── pom.xml
│   └── src/main/
│       ├── resources/application.yml
│       └── java/com/grainshield/
│           ├── GrainShieldApplication.java
│           ├── common/            # P6 公共件：Result / 异常 / 拦截 / MockStore
│           └── controller/        # 5 个 Controller，按功能包分文件
├── web/                          # Vue 3 + Vite
│   ├── package.json  vite.config.js  index.html
│   └── src/
│       ├── api/index.js           # 全站唯一请求封装（禁止各页面自己写 fetch）
│       ├── router/index.js
│       ├── layouts/MainLayout.vue
│       ├── styles.css             # 全站唯一样式
│       └── views/                 # 9 个页面，按功能包分区
└── screenshots/                  # 放 5 张原型截图
```

---

## 三、五个人的文件边界（越界就会合并冲突）

| 成员 | 功能包 | 主要改这些文件 | 不动 |
|---|---|---|---|
| **高兴** | P6 底座 + 整合 | `openapi.yaml`、`README.md`、`docs/`、`common/**`、`web/src/api/`、`router/`、`layouts/`、`styles.css` | 各功能包 Controller / 页面 |
| 高兴（兼） | P1 登录与权限 | `AuthController.java`、`common/AuthInterceptor.java`、`sys_user`/`sys_role` 表、`views/Login.vue`、`views/System.vue` 用户部分 | 别人的表和接口 |
| 范曦蓓 | P2 粮仓台账 + 品种 | `GranaryController.java`、`granary`/`grain_type` 表、`views/Granary.vue`、`views/GrainType.vue` | 同上 |
| 阮宇翔 | P3 出入库 / 库存 / 预警 | `InboundController.java`、`inbound`/`outbound`/`inventory` 表、`views/Inbound.vue`、`Outbound.vue`、`Inventory.vue` | 同上 |
| 柳萤 | P4 环境数据 + 超限告警 | `EnvDataController.java`、`env_data` 表、`views/EnvData.vue` | 同上 |
| 王润泽 | P5 看板 / 导出 / 备份 | `DashboardController.java`、`backup_log` 表、`views/Dashboard.vue`、`System.vue` 备份部分、`screenshots/` | 同上 |

**每人一条独立分支，只提 PR，不直接 push main。main 只有高兴能合并。**

---

## 四、Git 分支规范

```
main                    受保护，只有高兴能合并
feat/p6-base            高兴（骨架、契约、公共件）
feat/p1-auth            高兴
feat/p2-granary         范曦蓓
feat/p3-inout           阮宇翔
feat/p4-env             柳萤
feat/p5-dashboard       王润泽
```

```bash
git clone <仓库地址>
cd grain-shield
git checkout -b feat/p2-granary origin/main   # 以范曦蓓为例

git add . && git commit -m "feat(p2): 粮仓台账 CRUD"
git push -u origin feat/p2-granary
# 在 Git 平台提 Pull Request → 高兴 review → 合并进 main
```

合并顺序是**接口依赖**，不是排班：`p6 → p1 → p2 → p3/p4/p5 并行 → 整合`。
被别人的接口卡住时，按 `openapi.yaml` 的字段用 mock 数据先跑，不要干等、不要自己编字段名。

---

## 五、契约三条铁律

1. **字段名三处同名**：`db/schema.sql` 列名 = `openapi.yaml` 字段 = 前端表单字段名，全链路 `snake_case`。禁止 Java 里写 `granaryCode` 再映射回去。
2. **统一返回体**：`{ "code": 200, "message": "success", "data": ... }`。**是 `message` 不是 `msg`**。code 语义固定：200 成功 / 400 参数错 / 401 未登录 / 403 无权限 / 500 服务异常。
3. **改契约先找高兴**：任何字段增删改必须先改 `openapi.yaml` 并在群里同步，禁止口头约定。

---

## 六、骨架已经做了什么 / 各组员要替换什么

**P6 已做（启动即可演示）**

- 统一返回体、全局异常、跨域、`Authorization` 鉴权拦截器（管理员接口挡 403）
- 内存 `MockStore` 预置 3 仓 / 3 品种 / 4 条库存（含 1 条低库存预警）/ 环境记录（含 1 条超限告警）
- 33 个接口全部可用：登录权限、粮仓与品种 CRUD、出入库（含数量无效 / 库存不足拦截）、库存联动、阈值设置与库存预警、环境录入 / 批量导入 / 超限告警、看板汇总、CSV 导出、备份日志
- 9 个 Vue 页面全部可操作，能跑通全链路并采集截图

**各组员接手后替换（文件里都标了 `TODO(Px-姓名)`）**

- 把 `MockStore` 的调用换成自己的 Service + Mapper + MySQL，加上 `@Transactional`
- 补自己那块的单元测试 / 测试记录，写进 Excel「测试用例」
- 密码加密、真实备份落盘、图表美化（有余力再做）

**范围外，一律不做**：气象 API、交通路网、IoT 传感器、车载 GPS、供应链网络风险预警、GIS、韧性评估、智能调度、Redis、灰度升级、增量备份。这些只写进报告的「二期愿景」。
注意区分：老师要的**「库存预警」= 库存低于阈值**，与二期愿景的「供应链网络风险预警」是两回事，文档中不要混写。

---

## 七、验收前必做

- [ ] 全链路跑通：登录 → 建粮仓 → 建品种 → 入库 → 库存增加 → 出库至低于阈值触发预警 → 补货达到阈值预警解除 → 环境录入 → 超限告警 → 首页看板 → 导出 CSV
- [ ] `screenshots/` 有 5 张真实界面截图（登录 / 台账 / 出入库 / 环境 / 看板），按 `docs/全链路演示脚本.md` 采集
- [ ] Excel「测试用例」26 条有实际执行结果，「追踪矩阵」12 条已填
- [ ] 报告里「尚未完成编码」「未经代码验证」「按课程演示场景估算」等过期措辞已回改
- [ ] 全篇系统名、Vue 3、Spring Cloud、章节编号、图号统一
- [ ] `docs/一期范围清单.md` 与报告口径一致
