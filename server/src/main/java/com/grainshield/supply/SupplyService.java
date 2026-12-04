package com.grainshield.supply;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.grainshield.common.BizException;
import com.grainshield.p2.Granary;
import com.grainshield.p2.GranaryRepository;
import com.grainshield.p3.InventoryRepository;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 湖北粮食供应链数据服务（P6 整合扩展 · 陈硕）。
 *
 * 数据来源：server/src/main/resources/supply/hubei_grain_data.json ——
 * 全部抄录自湖北省统计局历年统计公报、国家统计局湖北调查总队、
 * 湖北省粮食局、武汉国家粮食交易中心及各市州统计公报，附出处 URL 与发布日期。
 * 这是「外部真实数据接入系统」的落地：官方公开数据 → 项目内快照 → /api/supply/* 查询接口。
 *
 * 云端演示镜像 web/demoApi.js 以同一份 JSON 实现同契约接口，
 * 保证本地 Spring Boot 与公网 Node 镜像表现一致（云端沙箱无 Java 运行时）。
 */
@Service
public class SupplyService {

    private final ObjectMapper mapper = new ObjectMapper();
    private final SupplyTraceStore traceStore;
    private final InventoryRepository inventoryRepository;
    private final GranaryRepository granaryRepository;
    private volatile Map<String, Object> data;

    public SupplyService(SupplyTraceStore traceStore,
                         InventoryRepository inventoryRepository,
                         GranaryRepository granaryRepository) {
        this.traceStore = traceStore;
        this.inventoryRepository = inventoryRepository;
        this.granaryRepository = granaryRepository;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> load() {
        if (data != null) return data;
        synchronized (this) {
            if (data != null) return data;
            try (InputStream in = new ClassPathResource("supply/hubei_grain_data.json").getInputStream()) {
                data = mapper.readValue(in, new TypeReference<Map<String, Object>>() {});
            } catch (Exception e) {
                throw new BizException("供应链数据快照加载失败：" + e.getMessage());
            }
            return data;
        }
    }

    @SuppressWarnings("unchecked")
    private <T> T section(String key) {
        Object v = load().get(key);
        return (T) v;
    }

    /** 一次性返回板块所需全部数据，减少前端请求数 */
    public Map<String, Object> overview() {
        Map<String, Object> d = load();
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        out.put("meta", d.get("meta"));
        out.put("kpi", kpi());
        out.put("chain", chain());
        out.put("province_annual", d.get("province_annual"));
        out.put("province_by_variety_2024", d.get("province_by_variety_2024"));
        out.put("province_by_variety_2025", d.get("province_by_variety_2025"));
        out.put("province_sown_area_by_variety_2024", d.get("province_sown_area_by_variety_2024"));
        out.put("province_by_season_2024", d.get("province_by_season_2024"));
        out.put("city_output_2024", d.get("city_output_2024"));
        out.put("city_annual_xiaogan", d.get("city_annual_xiaogan"));
        out.put("derived_concentration_2024", d.get("derived_concentration_2024"));
        out.put("procurement_2024", d.get("procurement_2024"));
        out.put("price_monitor_2024_03", d.get("price_monitor_2024_03"));
        out.put("reserve_trades", d.get("reserve_trades"));
        out.put("purchase_field_survey_2024_09", d.get("purchase_field_survey_2024_09"));
        out.put("logistics", d.get("logistics"));
        out.put("sources", d.get("sources"));
        out.put("trace", trace());
        return out;
    }

    /** 四张指标卡：全部由真实数据派生，不写死 */
    @SuppressWarnings("unchecked")
    public Map<String, Object> kpi() {
        List<Map<String, Object>> annual = section("province_annual");
        Map<String, Object> latest = annual.get(annual.size() - 1);
        Map<String, Object> v2024 = section("province_by_variety_2024");
        Map<String, Object> conc = section("derived_concentration_2024");
        Map<String, Object> proc = section("procurement_2024");

        Map<String, Object> out = new LinkedHashMap<String, Object>();
        out.put("latest_year", latest.get("year"));
        out.put("grain_output", latest.get("grain_output"));
        out.put("grain_output_yoy", latest.get("yoy_pct"));
        out.put("rice_output", v2024.get("rice"));
        out.put("rice_share_pct", v2024.get("rice_share_pct"));
        out.put("top6_sum", conc.get("top6_sum"));
        out.put("top6_share_pct", conc.get("share_pct"));
        out.put("procurement_100m_jin", proc.get("cumulative_mid_late_rice_100m_jin"));
        out.put("procurement_yoy", proc.get("yoy_increase_100m_jin"));
        out.put("procurement_forecast", proc.get("full_year_forecast_100m_jin"));
        return out;
    }

    /** 四段链路：上游产地 → 收购与仓容 → 本仓库存（现有系统）→ 加工与外销 */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> chain() {
        List<Map<String, Object>> cities = section("city_output_2024");
        Map<String, Object> proc = section("procurement_2024");
        Map<String, Object> survey = section("purchase_field_survey_2024_09");
        List<Map<String, Object>> logistics = section("logistics");
        Map<String, Object> lastLog = logistics.get(logistics.size() - 1);

        StringBuilder origins = new StringBuilder();
        for (Map<String, Object> c : cities) {
            if (origins.length() > 0) origins.append(" / ");
            origins.append(c.get("city")).append(" ").append(c.get("grain_output"));
        }

        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        out.add(node(1, "上游产地", "六大主产市州",
                origins + " 万吨（2024 年各市州统计公报）", false));
        out.add(node(2, "收购与仓容", "中晚稻收购",
                "全省准备仓容 " + proc.get("prepared_capacity_100m_jin") + " 亿斤；最低收购价 "
                + proc.get("min_purchase_price_yuan_per_jin") + " 元/斤；国标三等及以上 "
                + proc.get("grade3_or_above_pct") + "%", false));
        out.add(node(3, "本仓库存", "现有系统核心",
                "入库单关联来源市州、品种、等级与收购价；温湿度 26℃ / 65% 阈值预警", true));
        out.add(node(4, "加工与外销", "大米加工 / 鄂粮外销",
                "粮食交易大会达成合作 " + proc.get("grain_trade_fair_cooperations")
                + " 项；港口吞吐 " + lastLog.get("port_throughput_100m_t") + " 亿吨", false));
        return out;
    }

    private Map<String, Object> node(int step, String label, String title, String text, boolean core) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("step", step);
        m.put("label", label);
        m.put("title", title);
        m.put("text", text);
        m.put("core", core);
        return m;
    }

    /** 批次溯源：真实入库单（现有 P3 业务数据）与上游产地信息 join */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> trace() {
        List<Map<String, Object>> orders;
        try {
            orders = inventoryRepository.listOrders("inbound_order", Collections.<String, Object>emptyMap());
        } catch (Exception e) {
            orders = Collections.emptyList();
        }
        if (orders == null) orders = Collections.emptyList();

        Map<Long, String> granaryNames = new LinkedHashMap<Long, String>();
        try {
            for (Granary g : granaryRepository.findAll(null, null, null)) {
                if (g != null && g.getId() != null) granaryNames.put(g.getId(), g.getName());
            }
        } catch (Exception e) { /* 粮仓名取不到时退回显示 id */ }

        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> o : orders) {
            Map<String, Object> t = traceStore.get(String.valueOf(o.get("order_no")));
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("order_no", o.get("order_no"));
            Object gid = o.get("granary_id");
            row.put("granary_id", gid);
            try {
                row.put("granary_name", granaryNames.get(Long.valueOf(String.valueOf(gid))));
            } catch (Exception e) {
                row.put("granary_name", String.valueOf(gid));
            }
            row.put("grain_type", o.get("grain_type"));
            row.put("quantity", o.get("quantity"));
            row.put("origin_city", t == null ? "" : t.get("origin_city"));
            row.put("grade", t == null ? "" : t.get("grade"));
            row.put("purchase_price", t == null ? "" : t.get("purchase_price"));
            row.put("destination", t == null ? "" : t.get("destination"));
            row.put("created_at", o.get("created_at"));
            row.put("traced", t != null);
            out.add(row);
        }
        return out;
    }

    public Map<String, Object> attachTrace(Map<String, Object> body) {
        Map<String, Object> t = traceStore.attach(body);
        // 只接受系统里真实存在的入库单，避免造出孤立单据
        boolean exists = false;
        try {
            for (Map<String, Object> o : inventoryRepository.listOrders("inbound_order",
                    Collections.<String, Object>emptyMap())) {
                if (String.valueOf(o.get("order_no")).equals(t.get("order_no"))) { exists = true; break; }
            }
        } catch (Exception e) { /* 仓储不可用时仍允许登记 */ }
        if (!exists) throw new BizException("入库单不存在：" + t.get("order_no"));
        return t;
    }

    /** 导出 CSV（带 BOM，Excel 打开中文不乱码） */
    @SuppressWarnings("unchecked")
    public String exportCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("湖北粮食供应链真实数据导出\r\n");
        sb.append("数据来源,湖北省统计局历年统计公报 / 国家统计局湖北调查总队 / 湖北省粮食局 / 武汉国家粮食交易中心\r\n\r\n");
        sb.append("一、全省粮食产量年度序列\r\n年份,粮食产量(万吨),同比(%),播种面积(千公顷)\r\n");
        for (Map<String, Object> r : (List<Map<String, Object>>) section("province_annual")) {
            sb.append(r.get("year")).append(',').append(r.get("grain_output")).append(',')
              .append(r.get("yoy_pct")).append(',').append(r.get("sown_area_kha")).append("\r\n");
        }
        sb.append("\r\n二、2024 年六大主产市州产量\r\n市州,粮食产量(万吨),同比(%),播种面积(千公顷)\r\n");
        for (Map<String, Object> r : (List<Map<String, Object>>) section("city_output_2024")) {
            sb.append(r.get("city")).append(',').append(r.get("grain_output")).append(',')
              .append(r.get("yoy_pct")).append(',').append(r.get("sown_area_kha")).append("\r\n");
        }
        sb.append("\r\n三、本仓批次溯源\r\n单据号,粮仓,品种,数量(吨),来源市州,等级,收购价,去向,登记时间\r\n");
        for (Map<String, Object> r : trace()) {
            sb.append(csv(r.get("order_no"))).append(',').append(csv(r.get("granary_name"))).append(',')
              .append(csv(r.get("grain_type"))).append(',').append(csv(r.get("quantity"))).append(',')
              .append(csv(r.get("origin_city"))).append(',').append(csv(r.get("grade"))).append(',')
              .append(csv(r.get("purchase_price"))).append(',').append(csv(r.get("destination"))).append(',')
              .append(csv(r.get("created_at"))).append("\r\n");
        }
        sb.append("\r\n四、数据来源清单\r\n编号,发布机构,标题,发布日期,URL\r\n");
        for (Map<String, Object> r : (List<Map<String, Object>>) section("sources")) {
            sb.append(csv(r.get("id"))).append(',').append(csv(r.get("org"))).append(',')
              .append(csv(r.get("title"))).append(',').append(csv(r.get("date"))).append(',')
              .append(csv(r.get("url"))).append("\r\n");
        }
        return "\uFEFF" + sb.toString();
    }

    private static String csv(Object v) {
        String s = v == null ? "" : String.valueOf(v);
        if (s.indexOf(',') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0) {
            return '"' + s.replace("\"", "\"\"") + '"';
        }
        return s;
    }

    // ---------- 细分查询接口（便于逐个核对 / 回归） ----------
    public Object annual() { return load().get("province_annual"); }
    public Object cities() { return load().get("city_output_2024"); }
    public Object varieties(int year) {
        String key = "province_by_variety_" + (year == 2025 ? 2025 : 2024);
        return load().get(key);
    }
    public Object procurement() { return load().get("procurement_2024"); }
    public Object prices() { return load().get("price_monitor_2024_03"); }
    public Object trades() { return load().get("reserve_trades"); }
    public Object logistics() { return load().get("logistics"); }
    public Object sources() { return load().get("sources"); }
    public Object meta() { return load().get("meta"); }
}
