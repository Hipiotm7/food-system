# -*- coding: utf-8 -*-
"""
整合后全链路接口回归（28 组）：以范曦蓓真实 P2 实现 + 统一 DemoDataStore 为准，
并覆盖 PR #4（阈值下发）、整合阶段补充的健壮性校验、「启用 / 改密码」按钮所依赖的
P1 用户管理链路，以及老师课堂补充要求 F-11 湖北粮食供应链的 /api/supply/* 接口与溯源联动。

用法（Windows / macOS / Linux 通用，只需 Python 3 + 运行中的后端）：
    cd server && mvn spring-boot:run          # 终端 A，等出现 Grain Shield backend ready
    python scripts/regression_check.py        # 终端 B，在仓库根目录执行

    # 也可指向另一端口的临时后端，避免打扰正在演示的 8080：
    GS_BASE=http://localhost:8081 python scripts/regression_check.py

注意：本项目鉴权失败时 HTTP 状态码仍是 200，业务码在响应体 code 里（401/403/400），
      脚本按 code 判断，不要只看 HTTP status。
      环境数据的 recorded_at 必须是 "yyyy-MM-dd HH:mm:ss"（空格、不带 T），否则按契约返回 400。
脚本会写入演示数据（建仓 / 入库 / 录环境 / 备份 / 临时用户），跑完重启后端即可恢复基线。
"""
import json
import os
import urllib.request
import urllib.error

BASE = os.environ.get("GS_BASE", "http://localhost:8080").rstrip("/")
token = None
results = []


def call(method, path, body=None, auth=True, raw=False):
    headers = {"Content-Type": "application/json"}
    if auth and token:
        headers["Authorization"] = token
    data = None
    if body is not None:
        data = json.dumps(body, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            payload = resp.read()
            http = resp.status
    except urllib.error.HTTPError as e:
        payload = e.read()
        http = e.code
    if raw:
        return http, payload
    try:
        return http, json.loads(payload.decode("utf-8"))
    except Exception:
        return http, {"parse_error": payload.decode("utf-8", "replace")[:200]}


def check(name, cond, detail=""):
    results.append((name, bool(cond), detail))
    print(("  PASS  " if cond else "  FAIL  ") + name + ("  | " + detail if detail else ""))


def code_of(res):
    return res.get("code") if isinstance(res, dict) else None


def data_of(res):
    return res.get("data") if isinstance(res, dict) else None


print("=" * 70)
print("Grain Shield 整合后全链路接口回归（memory 模式 / 28 组 / 含 F-11 湖北供应链）")
print("=" * 70)

# 1 未登录
h, r = call("GET", "/api/roles", auth=False)
check("01 未登录 GET /api/roles", code_of(r) == 401,
      "HTTP=%s body.code=%s" % (h, code_of(r)))

# 2 登录
h, r = call("POST", "/api/auth/login", {"username": "admin", "password": "123456"}, auth=False)
token = (data_of(r) or {}).get("token") if code_of(r) == 200 else None
check("02 admin 登录签发 token", code_of(r) == 200 and bool(token),
      "code=%s token=%s" % (code_of(r), (token or "")[:12] + "..."))

# 3 基线
h, g = call("GET", "/api/granaries")
h2, t = call("GET", "/api/grain-types")
gl, tl = data_of(g) or [], data_of(t) or []
check("03 基线 3 仓 / 3 品种（demo_data 口径）",
      len(gl) == 3 and len(tl) == 3 and gl[0].get("name") == "城东一号仓",
      "仓=%s 品种=%s 首仓=%s" % (len(gl), len(tl), gl[0].get("name") if gl else "-"))

# 4 建仓 + 看板联动
h, c = call("POST", "/api/granaries", {
    "granary_code": "G-004", "name": "南郊粮仓", "address": "南郊路 1 号",
    "capacity": 2000, "keeper_id": 2})
new_id = (data_of(c) or {}).get("id") if code_of(c) == 200 else None
h2, s = call("GET", "/api/dashboard/summary")
sd = data_of(s) or {}
check("04 P2 建仓 G-004 → P5 看板 granary_count 3→4",
      code_of(c) == 200 and new_id == 4 and sd.get("granary_count") == 4,
      "id=%s 看板仓数=%s 库存=%s 环境=%s 告警=%s 预警=%s" % (
          new_id, sd.get("granary_count"), sd.get("inventory_total"),
          sd.get("env_record_count"), sd.get("env_alarm_count"), sd.get("warning_count")))

# 5 建品种
h, gt = call("POST", "/api/grain-types", {"grain_type_name": "大豆"})
check("05 新增品种 大豆（P2 真实 Service）", code_of(gt) == 200,
      "code=%s name=%s" % (code_of(gt), (data_of(gt) or {}).get("grain_type_name")))

# 6 入库
h, ib = call("POST", "/api/inbound",
             {"granary_id": new_id, "grain_type": "大豆", "quantity": 100})
h2, inv = call("GET", "/api/inventory/%s" % new_id)
rows = data_of(inv) or []
check("06 新建仓立即可入库 100 吨 + 单据生成 + 库存可查",
      code_of(ib) == 200 and bool((data_of(ib) or {}).get("order_no"))
      and any(x.get("grain_type") == "大豆" for x in rows),
      "order_no=%s 库存行=%s" % ((data_of(ib) or {}).get("order_no"), len(rows)))

# 7 阈值触发预警
h, th = call("PUT", "/api/inventory/threshold",
             {"granary_id": new_id, "grain_type": "大豆", "min_quantity": 200})
h2, w = call("GET", "/api/warnings")
wl = data_of(w) or []
check("07 设阈值 200 → 预警 1→2，明细含 G-004",
      code_of(th) == 200 and len(wl) == 2
      and any(x.get("granary_code") == "G-004" for x in wl),
      "预警数=%s 含G-004=%s" % (len(wl), any(x.get("granary_code") == "G-004" for x in wl)))

# 8 补货预警解除
h, ib2 = call("POST", "/api/inbound",
              {"granary_id": new_id, "grain_type": "大豆", "quantity": 100})
h2, w2 = call("GET", "/api/warnings")
check("08 补货 100 达阈值 → 预警回落 1",
      code_of(ib2) == 200 and len(data_of(w2) or []) == 1,
      "预警数=%s" % len(data_of(w2) or []))

# 9 出库拦截
h, ob = call("POST", "/api/outbound",
             {"granary_id": new_id, "grain_type": "大豆", "quantity": 99999})
check("09 出库 99999 吨 → 400 库存不足",
      code_of(ob) == 400 and "库存不足" in str((ob or {}).get("message", "")),
      "code=%s msg=%s" % (code_of(ob), (ob or {}).get("message")))

# 10 环境录入 + 告警（先验证错误时间格式按契约返回 400，再用正确格式录入）
h, bad_ev = call("POST", "/api/env-data", {
    "granary_id": 1, "temperature": 38, "humidity": 85,
    "pest_level": "none", "recorded_at": "2026-12-02T10:00:00"})
h0, ev = call("POST", "/api/env-data", {
    "granary_id": 1, "temperature": 38, "humidity": 85,
    "pest_level": "none", "recorded_at": "2026-12-02 10:00:00"})
h2, al = call("GET", "/api/env-data/alarms?temp_limit=26&humidity_limit=65")
check("10 环境录入 38℃/85% → 告警 2→3；错误时间格式返回 400 而非 500",
      code_of(ev) == 200 and len(data_of(al) or []) == 3 and code_of(bad_ev) == 400,
      "错格式code=%s 录入code=%s 告警数=%s" % (
          code_of(bad_ev), code_of(ev), len(data_of(al) or [])))

# 11 看板终态
h, s2 = call("GET", "/api/dashboard/summary")
d = data_of(s2) or {}
check("11 看板终态全联动：仓4 / 库存4250 / 环境21 / 告警3 / 预警1",
      d.get("granary_count") == 4 and abs(float(d.get("inventory_total", 0)) - 4250) < 0.01
      and d.get("env_record_count") == 21 and d.get("env_alarm_count") == 3
      and d.get("warning_count") == 1,
      "仓=%s 库存=%s 环境=%s 告警=%s 预警=%s" % (
          d.get("granary_count"), d.get("inventory_total"), d.get("env_record_count"),
          d.get("env_alarm_count"), d.get("warning_count")))

# 12 CSV
h, csv = call("GET", "/api/dashboard/export", raw=True)
check("12 CSV 导出带 BOM + 中文表头",
      csv.startswith(b"\xef\xbb\xbf") and "粮仓" in csv.decode("utf-8", "replace"),
      "bytes=%s 前缀=%s" % (len(csv), csv[:3]))

# 13 备份
h, bk = call("POST", "/api/backup", {})
h2, lg = call("GET", "/api/backup/logs")
check("13 手动备份落盘 + 备份日志 +1",
      code_of(bk) == 200 and len(data_of(lg) or []) >= 1,
      "code=%s file=%s size=%s 日志=%s" % (
          code_of(bk), (data_of(bk) or {}).get("file_path"),
          (data_of(bk) or {}).get("size"), len(data_of(lg) or [])))

# 14 有库存禁删（范曦蓓 Service 的真实文案）
h, de = call("DELETE", "/api/granaries/2")
check("14 删除有库存的 G-002 → 400 禁止删除",
      code_of(de) == 400 and "禁止删除" in str((de or {}).get("message", "")),
      "code=%s msg=%s" % (code_of(de), (de or {}).get("message")))

# 15 keeper 越权
keeper_token = token
h, kl = call("POST", "/api/auth/login", {"username": "keeper", "password": "123456"}, auth=False)
keeper_token = (data_of(kl) or {}).get("token")
saved = token
token = keeper_token
h, kp = call("POST", "/api/granaries", {"granary_code": "G-999", "name": "越权测试仓"})
h2, kg = call("GET", "/api/granaries")
token = saved
check("15 keeper 建仓 403 / 查询放行 200",
      code_of(kp) == 403 and code_of(kg) == 200,
      "建仓code=%s 查询code=%s" % (code_of(kp), code_of(kg)))

# 16 更新粮仓
h, up = call("PUT", "/api/granaries/%s" % new_id,
             {"granary_code": "G-004", "name": "南郊粮仓（改）", "capacity": 2500})
check("16 admin 更新粮仓 → 200 且改名生效",
      code_of(up) == 200 and (data_of(up) or {}).get("name") == "南郊粮仓（改）",
      "code=%s name=%s" % (code_of(up), (data_of(up) or {}).get("name")))

# 17 阈值随汇总下发（PR #4 / 王润泽）：前端趋势表与后端告警必须同源
h, s3 = call("GET", "/api/dashboard/summary")
d3 = data_of(s3) or {}
check("17 看板下发 temperature_max=26 / humidity_max=65（阈值同源，不再写死 35/80）",
      abs(float(d3.get("temperature_max", 0)) - 26.0) < 0.01
      and abs(float(d3.get("humidity_max", 0)) - 65.0) < 0.01,
      "temp_max=%s humidity_max=%s" % (d3.get("temperature_max"), d3.get("humidity_max")))

# 18 幽灵阈值行：给不存在的仓设阈值必须被拦，且预警列表不出现 granary_code "-"
h, th_bad = call("PUT", "/api/inventory/threshold",
                 {"granary_id": 99999, "grain_type": "稻谷", "min_quantity": 200})
h2, w3 = call("GET", "/api/warnings")
w3l = data_of(w3) or []
check("18 给不存在仓 99999 设阈值 → 400，预警列表无幽灵行",
      code_of(th_bad) == 400
      and not any(x.get("granary_id") == 99999 or x.get("granary_code") == "-" for x in w3l),
      "code=%s msg=%s 预警数=%s" % (code_of(th_bad), (th_bad or {}).get("message"), len(w3l)))

# 19 环境录入同样要校验粮仓存在（整合阶段新增）
h, ev_bad = call("POST", "/api/env-data", {
    "granary_id": 99999, "temperature": 30, "humidity": 70,
    "pest_level": "none", "recorded_at": "2026-12-02 12:00:00"})
check("19 给不存在仓 99999 录环境数据 → 400 粮仓不存在",
      code_of(ev_bad) == 400 and "粮仓不存在" in str((ev_bad or {}).get("message", "")),
      "code=%s msg=%s" % (code_of(ev_bad), (ev_bad or {}).get("message")))

# 20 新建仓在 P4 也可用（跨包联动），看板环境数实时 +1
h, ev_new = call("POST", "/api/env-data", {
    "granary_id": new_id, "temperature": 30, "humidity": 70,
    "pest_level": "none", "recorded_at": "2026-12-02 13:00:00"})
h2, s4 = call("GET", "/api/dashboard/summary")
d4 = data_of(s4) or {}
check("20 新建仓 G-004 可录环境数据 → 看板环境数 21→22、告警 3→4",
      code_of(ev_new) == 200 and d4.get("env_record_count") == 22
      and d4.get("env_alarm_count") == 4,
      "录入code=%s 环境=%s 告警=%s" % (code_of(ev_new), d4.get("env_record_count"),
                                    d4.get("env_alarm_count")))

# 21 改密码：前端「改密码」按钮调用链 PUT /api/users/{id} {"password": "..."}
#    旧密码必须失效、新密码必须能登录、列表不得回传密码字段
h, cu = call("POST", "/api/users", {
    "username": "ui_probe", "real_name": "接口校验临时账号", "role_code": "keeper"})
probe_id = (data_of(cu) or {}).get("id") if code_of(cu) == 200 else None
h2, pw = call("PUT", "/api/users/%s" % probe_id, {"password": "Probe@2026"})
h3, old_login = call("POST", "/api/auth/login",
                     {"username": "ui_probe", "password": "123456"}, auth=False)
h4, new_login = call("POST", "/api/auth/login",
                     {"username": "ui_probe", "password": "Probe@2026"}, auth=False)
h5, ul = call("GET", "/api/users")
ulist = data_of(ul) or []
check("21 改密码：旧密码 123456 失效 / 新密码可登录 / 列表不回传密码",
      code_of(cu) == 200 and code_of(pw) == 200
      and code_of(old_login) == 400 and code_of(new_login) == 200
      and not any("password" in x for x in ulist),
      "建号code=%s 改密code=%s 旧密码登录code=%s 新密码登录code=%s 列表=%s人" % (
          code_of(cu), code_of(pw), code_of(old_login), code_of(new_login), len(ulist)))

# 22 停用 → 登录被拦；启用 PUT /api/users/{id} {"status": 1} → 恢复登录
h, dis = call("DELETE", "/api/users/%s" % probe_id)
h2, blocked = call("POST", "/api/auth/login",
                   {"username": "ui_probe", "password": "Probe@2026"}, auth=False)
h3, en = call("PUT", "/api/users/%s" % probe_id, {"status": 1})
h4, back = call("POST", "/api/auth/login",
                {"username": "ui_probe", "password": "Probe@2026"}, auth=False)
check("22 停用拦登录 / 启用恢复登录（PUT /users/{id} {status:1}）",
      code_of(dis) == 200 and code_of(blocked) == 400
      and code_of(en) == 200 and (data_of(en) or {}).get("status") == 1
      and code_of(back) == 200,
      "停用code=%s 停用后登录code=%s 启用code=%s 启用后登录code=%s" % (
          code_of(dis), code_of(blocked), code_of(en), code_of(back)))

# 23 收尾：临时账号停用，基线三账号保持启用，避免污染演示环境
h, tidy = call("DELETE", "/api/users/%s" % probe_id)
h2, ul2 = call("GET", "/api/users")
ul2l = data_of(ul2) or []
baseline = {"admin", "keeper", "keeper2"}
base_ok = sum(1 for x in ul2l if x.get("username") in baseline and x.get("status") == 1)
probe_status = next((x.get("status") for x in ul2l if x.get("username") == "ui_probe"), None)
check("23 校验账号收尾停用，admin/keeper/keeper2 三个基线账号未被改动",
      code_of(tidy) == 200 and base_ok == 3 and probe_status == 0,
      "基线启用数=%s 临时账号status=%s" % (base_ok, probe_status))

# ---- 24~28：F-11 湖北粮食供应链（老师课堂补充要求） ----
# 24 overview 一次性取数
h, ov = call("GET", "/api/supply/overview")
od = data_of(ov) or {}
check("24 供应链 overview 200 且含 KPI/4段链路/19条出处/批次溯源/最新年2025",
      code_of(ov) == 200 and isinstance(od.get("kpi"), dict)
      and len(od.get("chain") or []) == 4
      and len(od.get("sources") or []) == 19
      and isinstance(od.get("trace"), list)
      and od.get("kpi", {}).get("latest_year") == 2025,
      "code=%s 链路=%s 出处=%s 溯源行=%s 最新年=%s" % (
          code_of(ov), len(od.get("chain") or []), len(od.get("sources") or []),
          len(od.get("trace") or []), od.get("kpi", {}).get("latest_year")))

# 25 细分查询接口全部可用；cities 供入库页来源市州下拉
supply_paths = ["/api/supply/kpi", "/api/supply/chain", "/api/supply/annual",
                "/api/supply/cities", "/api/supply/varieties", "/api/supply/varieties?year=2025",
                "/api/supply/procurement", "/api/supply/prices", "/api/supply/trades",
                "/api/supply/logistics", "/api/supply/sources", "/api/supply/trace"]
supply_codes = []
for sp in supply_paths:
    _, sr = call("GET", sp)
    supply_codes.append((sp, code_of(sr)))
_, city_res = call("GET", "/api/supply/cities")
city_rows = data_of(city_res) or []
check("25 供应链 12 个细分接口全 200，cities 返回六大主产市州",
      all(c == 200 for _, c in supply_codes) and len(city_rows) == 6,
      "失败项=%s 市州数=%s" % ([p for p, c in supply_codes if c != 200], len(city_rows)))

# 26 溯源登记与联动：用系统内真实入库单，不改 /api/inbound 契约
_, ib_list = call("GET", "/api/inbound")
ib_rows = data_of(ib_list) or []
trace_order = ib_rows[0].get("order_no") if ib_rows else None
h, at = call("POST", "/api/supply/trace", {
    "order_no": trace_order, "origin_city": "襄阳市", "grade": "国标三等",
    "purchase_price": "1.29", "destination": "本仓储存"})
h2, tr = call("GET", "/api/supply/trace")
tr_rows = data_of(tr) or []
tr_row = next((x for x in tr_rows if x.get("order_no") == trace_order), {})
h3, bad_tr = call("POST", "/api/supply/trace",
                  {"order_no": "NOT-EXIST-000", "origin_city": "荆州市"})
check("26 溯源登记 200 / GET 联动 traced=true / 不存在单号被拦 400",
      code_of(at) == 200 and tr_row.get("traced") is True
      and tr_row.get("origin_city") == "襄阳市" and tr_row.get("grade") == "国标三等"
      and code_of(bad_tr) == 400,
      "登记code=%s 联动=%s 来源=%s 幽灵单code=%s" % (
          code_of(at), tr_row.get("traced"), tr_row.get("origin_city"), code_of(bad_tr)))

# 27 与仓库打通：溯源表 join 的必须是真实入库单
h, ov2 = call("GET", "/api/supply/overview")
ov2_trace = (data_of(ov2) or {}).get("trace") or []
ib_order_set = set(r.get("order_no") for r in ib_rows)
check("27 批次溯源与真实入库单 join（overview.trace 单号全部存在于 /api/inbound）",
      code_of(ov2) == 200 and len(ov2_trace) > 0
      and all(x.get("order_no") in ib_order_set for x in ov2_trace),
      "溯源行=%s 入库单=%s" % (len(ov2_trace), len(ib_rows)))

# 28 供应链 CSV 导出
h, scsv = call("GET", "/api/supply/export", raw=True)
s_text = scsv.decode("utf-8", "replace")
check("28 供应链 CSV 带 BOM + 含年度序列/市州/批次溯源/数据来源清单",
      scsv.startswith(b"\xef\xbb\xbf")
      and all(k in s_text for k in ["全省粮食产量年度序列", "六大主产市州",
                                    "本仓批次溯源", "数据来源清单"]),
      "bytes=%s 前缀=%s" % (len(scsv), scsv[:3]))

print("=" * 70)
ok = sum(1 for _, c, _ in results if c)
print("总计 %d/%d 通过" % (ok, len(results)))
for name, c, detail in results:
    if not c:
        print("  未通过：" + name + " | " + detail)
print("=" * 70)
