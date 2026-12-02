# -*- coding: utf-8 -*-
"""
整合后全链路接口回归（20 组）：以范曦蓓真实 P2 实现 + 统一 DemoDataStore 为准，
并覆盖 PR #4（阈值下发）与整合阶段补充的三项健壮性校验。

用法（Windows / macOS / Linux 通用，只需 Python 3 + 运行中的后端）：
    cd server && mvn spring-boot:run          # 终端 A，等出现 Grain Shield backend ready
    python scripts/regression_check.py        # 终端 B，在仓库根目录执行

注意：本项目鉴权失败时 HTTP 状态码仍是 200，业务码在响应体 code 里（401/403/400），
      脚本按 code 判断，不要只看 HTTP status。
      环境数据的 recorded_at 必须是 "yyyy-MM-dd HH:mm:ss"（空格、不带 T），否则按契约返回 400。
脚本会写入演示数据（建仓 / 入库 / 录环境 / 备份），跑完重启后端即可恢复基线。
"""
import json
import urllib.request
import urllib.error

BASE = "http://localhost:8080"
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
print("Grain Shield 整合后全链路接口回归（memory 模式 / 20 组 / 范曦蓓 P2 实现）")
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

print("=" * 70)
ok = sum(1 for _, c, _ in results if c)
print("总计 %d/%d 通过" % (ok, len(results)))
for name, c, detail in results:
    if not c:
        print("  未通过：" + name + " | " + detail)
print("=" * 70)
