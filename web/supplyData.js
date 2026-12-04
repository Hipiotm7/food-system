// 湖北粮食供应链真实数据快照（自动生成，勿手改）
// 权威源: server/src/main/resources/supply/hubei_grain_data.json
export const HUBEI_SUPPLY = {
  "meta": {
    "region": "湖北省",
    "topic": "粮食供应链 · 产地 / 收购 / 仓储 / 价格 / 流转",
    "compiled_at": "2026-12-03",
    "principle": "全部数值抄录自官方公开原文，未做任何推算或编造；每个数字附出处 URL 与发布机构。",
    "units_note": "产量统一为万吨；1亿斤 = 5万吨；面积千公顷；价格为元/吨（零售另注）",
    "scope_note": "省级序列采用 2021—2025 五年（与《湖北省2025年统计公报》口径一致）；市级为 2024 年各市州统计公报；收购与价格为 2024 年省粮食局 / 武汉国家粮食交易中心公开数据。"
  },
  "province_annual": [
    {
      "year": 2021,
      "grain_output": 2764.33,
      "yoy_pct": 1.4,
      "sown_area_kha": 4685.98,
      "source": "S1"
    },
    {
      "year": 2022,
      "grain_output": 2741.15,
      "yoy_pct": -0.8,
      "sown_area_kha": 4688.96,
      "source": "S2"
    },
    {
      "year": 2023,
      "grain_output": 2777.04,
      "yoy_pct": 1.3,
      "sown_area_kha": 4706.97,
      "yield_kg_per_ha": 5899.85,
      "source": "S3"
    },
    {
      "year": 2024,
      "grain_output": 2785.34,
      "yoy_pct": 0.3,
      "sown_area_kha": 4722.61,
      "yield_kg_per_mu": 393.19,
      "in_100m_jin": 557.07,
      "source": "S4 / S5"
    },
    {
      "year": 2025,
      "grain_output": 2791.16,
      "yoy_pct": 0.2,
      "sown_area_kha": 4708.43,
      "source": "S6"
    }
  ],
  "province_by_variety_2024": {
    "unit": "万吨",
    "grain_total": 2785.34,
    "cereal_total": 2624.9,
    "rice": 1889.25,
    "wheat": 410.47,
    "corn": 315.24,
    "soybean": 42.92,
    "rice_share_pct": 67.83,
    "source": "S4"
  },
  "province_by_variety_2025": {
    "unit": "万吨",
    "grain_total": 2791.16,
    "cereal_total": 2628.39,
    "rice": 1892.19,
    "wheat": 414.83,
    "corn": 311.43,
    "soybean": 44.65,
    "source": "S6"
  },
  "province_sown_area_by_variety_2024": {
    "unit": "千公顷",
    "total": 4722.61,
    "rice": 2276.55,
    "wheat": 1043.54,
    "corn": 765.46,
    "soybean": 243.95,
    "source": "S4"
  },
  "province_by_season_2024": {
    "unit": "万吨",
    "summer_grain": 490.53,
    "early_rice": 78.01,
    "autumn_grain": 2216.8,
    "source": "S5"
  },
  "city_output_2024": [
    {
      "city": "襄阳市",
      "grain_output": 473.6,
      "yoy_pct": 0.1,
      "sown_area_kha": 794.1,
      "note": "小麦、玉米产量全省第一；粮食总产94.7亿斤，称『百亿斤粮仓』",
      "source": "C1 / C1b"
    },
    {
      "city": "荆州市",
      "grain_output": 457.56,
      "yoy_pct": 0.1,
      "sown_area_kha": 714.07,
      "source": "C2"
    },
    {
      "city": "荆门市",
      "grain_output": 296.35,
      "yoy_pct": 1.0,
      "sown_area_kha": 472.23,
      "yield_kg_per_mu": 418.37,
      "note": "总产增量全省第一；规上大米产量292.04万吨",
      "source": "C3 / C3b"
    },
    {
      "city": "黄冈市",
      "grain_output": 276.5,
      "yoy_pct": 0.4,
      "sown_area_kha": 400.25,
      "source": "C4"
    },
    {
      "city": "孝感市",
      "grain_output": 239.5,
      "yoy_pct": 0.4,
      "sown_area_kha": 356.64,
      "note": "连续10年稳定在230万吨以上",
      "source": "C5"
    },
    {
      "city": "随州市",
      "grain_output": 147.55,
      "yoy_pct": 0.1,
      "sown_area_kha": 211.91,
      "source": "C6"
    }
  ],
  "city_annual_xiaogan": [
    {
      "year": 2020,
      "grain_output": 232.71
    },
    {
      "year": 2021,
      "grain_output": 236.14
    },
    {
      "year": 2022,
      "grain_output": 234.8
    },
    {
      "year": 2023,
      "grain_output": 238.68
    },
    {
      "year": 2024,
      "grain_output": 239.5
    }
  ],
  "city_annual_xiaogan_source": "C5（孝感市2024年统计公报图2 原始序列）",
  "derived_concentration_2024": {
    "top6_sum": 1891.06,
    "province_total": 2785.34,
    "share_pct": 67.89,
    "note": "六大主产市州合计占全省粮食产量约 67.9%，属派生计算（由 S4 与 C1-C6 相加得出），展示时需标注『按各市州公报加总』"
  },
  "procurement_2024": {
    "as_of": "2024-10-31",
    "cumulative_mid_late_rice_100m_jin": 144.48,
    "yoy_increase_100m_jin": 7.56,
    "of_which_new_crop_100m_jin": 77.78,
    "new_crop_yoy_increase_100m_jin": 3.34,
    "full_year_forecast_100m_jin": 200,
    "progress": "已完成收购计划七成以上",
    "prepared_capacity_100m_jin": 218,
    "adb_loan_yi_yuan": 60,
    "working_capital_loan_yi_yuan": 15,
    "credit_guarantee_fund_yi_yuan": 5.3,
    "min_purchase_price_yuan_per_jin": 1.29,
    "quality_samples": 1358,
    "grade3_or_above_pct": 98,
    "grain_trade_fair_cooperations": 79,
    "fair": "第六届中国粮食交易大会（2024年10月，湖北承办）",
    "source": "P1",
    "note": "收购价保持在1.29元/斤最低收购价以上；『产购储加销』全链条表述可直接用于供应链板块"
  },
  "price_monitor_2024_03": {
    "unit": "元/吨（国标三等）",
    "as_of": "2024年3月第2周",
    "raw_grain": {
      "wheat": 2771,
      "mid_late_indica_rice": 2787,
      "early_indica_rice": 2767,
      "rapeseed": 6060
    },
    "processed_wholesale": {
      "early_indica_milled_rice": 4199,
      "mid_late_indica_milled_rice": 4124,
      "soybean_oil": 8220,
      "rapeseed_oil": 10700
    },
    "supermarket_retail": {
      "unit": "元/百斤（粮）、元/5L（油）",
      "mid_late_indica_milled_rice": 297,
      "japonica_rice": 314,
      "rapeseed_oil_5L": 82.0,
      "soybean_oil_5L": 58.0
    },
    "source": "P2",
    "note": "原粮→成品→零售三段价差，可作为供应链『价格传导』分析素材"
  },
  "reserve_trades": [
    {
      "week": "2024-03-04~03-08",
      "plan_ton": 42358,
      "deal_ton": 21957,
      "deal_rate_pct": 51.84,
      "rice_avg_price": 2599,
      "wheat_avg_price": 2769,
      "source": "P2"
    },
    {
      "week": "2024-08-26~08-30",
      "deal_ton": 35283,
      "deal_rate_pct": 53.98,
      "rice_2021_avg": 2452,
      "rice_2022_avg": 2400,
      "rice_2023_avg": 2780,
      "purchase_2024_mid_late_rice_avg": 2650,
      "source": "P3"
    },
    {
      "week": "2024-09-14~09-20",
      "deal_ton": 28789,
      "deal_rate_pct": 50.26,
      "purchase_2024_mid_late_rice_ton": 19550,
      "purchase_deal_rate_pct": 100,
      "purchase_avg_price": 2656,
      "source": "P4"
    }
  ],
  "purchase_field_survey_2024_09": {
    "area": "荆州、松滋、宜昌、荆门京山/沙洋",
    "milling_yield_pct": "64~67",
    "moisture_pct": "28~30",
    "state_reserve_price_yuan_per_jin": "1.32~1.34",
    "sinograin_price_yuan_per_jin": "1.31~1.325",
    "daily_arrival_ton": "300~500",
    "source": "P5 / P3",
    "note": "『以收购本地粮源为主』与入库单产地字段天然对应"
  },
  "logistics": [
    {
      "year": 2024,
      "freight_turnover_100m_tkm": 9082.39,
      "yoy_pct": 5.7,
      "port_throughput_100m_t": 7.53,
      "port_yoy_pct": 8.6,
      "highway_km": 310770,
      "expressway_km": 8124,
      "source": "S4"
    },
    {
      "year": 2025,
      "freight_turnover_100m_tkm": 9305.34,
      "yoy_pct": 2.5,
      "port_throughput_100m_t": 8.08,
      "port_yoy_pct": 7.3,
      "highway_km": 312113,
      "expressway_km": 8487,
      "source": "S6"
    }
  ],
  "sources": [
    {
      "id": "S1",
      "org": "湖北省统计局",
      "title": "湖北省2021年国民经济和社会发展统计公报",
      "date": "2022-03-07",
      "url": "https://tjj.hubei.gov.cn/tjsj/tjgb/ndtjgb/qstjgb/202203/t20220307_4025264.shtml"
    },
    {
      "id": "S2",
      "org": "湖北省统计局",
      "title": "湖北省2022年国民经济和社会发展统计公报",
      "date": "2023-03-16",
      "url": "https://tjj.hubei.gov.cn/tjsj/tjgb/ndtjgb/qstjgb/202303/t20230316_4587528.shtml"
    },
    {
      "id": "S3",
      "org": "湖北省农业农村厅 / 国家统计局湖北调查总队",
      "title": "2023年湖北粮食生产喜获丰收",
      "date": "2024-01-15",
      "url": "https://nyt.hubei.gov.cn/bmdt/yw/mtksn/202401/t20240115_5045726.shtml"
    },
    {
      "id": "S4",
      "org": "湖北省统计局 / 国家统计局湖北调查总队",
      "title": "湖北省2024年国民经济和社会发展统计公报",
      "date": "2025-03-24",
      "url": "https://tjj.hubei.gov.cn/tjsj/tjgb/ndtjgb/qstjgb/202503/t20250321_5585085.shtml"
    },
    {
      "id": "S5",
      "org": "湖北省统计局",
      "title": "2024年全省农业经济形势稳中向好",
      "date": "2025-01-26",
      "url": "https://tjj.hubei.gov.cn/tjsj/tjfx/qstjfx/202501/t20250126_5520660.shtml"
    },
    {
      "id": "S6",
      "org": "湖北省人民政府 / 湖北省统计局",
      "title": "湖北省2025年国民经济和社会发展统计公报",
      "date": "2026-03-18",
      "url": "https://hubei.gov.cn/hbfb/sj/tjgb/202603/t20260318_5894552.shtml"
    },
    {
      "id": "C1",
      "org": "襄阳市人民政府",
      "title": "襄阳市2024年国民经济和社会发展统计公报",
      "date": "2025-04-16",
      "url": "http://wap.xiangyang.gov.cn/zw/tjsj/202504/t20250416_3795033.shtml"
    },
    {
      "id": "C1b",
      "org": "襄阳市农业农村局",
      "title": "湖北襄阳：『百亿斤粮仓』夯实粮食安全基石",
      "date": "2025-12-05",
      "url": "http://nyncj.xiangyang.gov.cn/zxzx/gzdt/202512/t20251205_3920693.shtml"
    },
    {
      "id": "C2",
      "org": "荆州市 / 荆州新闻网",
      "title": "荆州市2024年国民经济和社会发展统计公报",
      "date": "2025-03-28",
      "url": "http://news.jznews.com.cn/system/2025/03/28/030098638.shtml"
    },
    {
      "id": "C3",
      "org": "湖北省统计局（市州公报）",
      "title": "荆门市2024年国民经济和社会发展统计公报",
      "date": "2025-04-22",
      "url": "https://tjj.hubei.gov.cn/tjsj/tjgb/ndtjgb/sztjgb/202504/P020250422584989427392.pdf"
    },
    {
      "id": "C3b",
      "org": "湖北日报 / 荆门市农业农村局",
      "title": "荆门市粮食实现『三增』 粮食总产增量全省第一",
      "date": "2025-01-07",
      "url": "https://news.hubeidaily.net/pc/c_3590415.html"
    },
    {
      "id": "C4",
      "org": "湖北省统计局（市州公报）",
      "title": "黄冈市2024年国民经济和社会发展统计公报",
      "date": "2025-05-29",
      "url": "https://tjj.hubei.gov.cn/tjsj/tjgb/ndtjgb/sztjgb/202504/P020250529321932117116.doc"
    },
    {
      "id": "C5",
      "org": "孝感市统计局",
      "title": "2024年孝感市国民经济和社会发展统计公报",
      "date": "2025-04",
      "url": "https://tjj.xiaogan.gov.cn/u_xxgk/cms/xgstjj/202504/24154957nsln.pdf"
    },
    {
      "id": "C6",
      "org": "随州市人民政府",
      "title": "随州市2024年国民经济和社会发展统计公报",
      "date": "2025-04-02",
      "url": "http://www.suizhou.gov.cn/zwgk/xxgk/tjxx/tjgb/202504/t20250402_1318856.shtml"
    },
    {
      "id": "P1",
      "org": "湖北省粮食局 / 湖北日报",
      "title": "收购进度快于上年 湖北省中晚稻收购已达七成",
      "date": "2024-11-06",
      "url": "https://lsj.hubei.gov.cn/dtyw/mtbd/202411/t20241106_5401740.shtml"
    },
    {
      "id": "P2",
      "org": "湖北省粮食局",
      "title": "稻价小幅上行 麦价延续弱势（湖北省粮油市场平均价格监测表）",
      "date": "2024-03-12",
      "url": "https://lsj.hubei.gov.cn/fbjd/xxgkml/sjfb/lyxq/202403/t20240312_5117435.shtml"
    },
    {
      "id": "P3",
      "org": "武汉国家粮食交易中心 / 湖北粮网",
      "title": "交易周报第490期",
      "date": "2024-09-03",
      "url": "http://www.hbgrain.com/xxfw/jyfxbg_new/202409/t20240903_78602.shtml"
    },
    {
      "id": "P4",
      "org": "武汉国家粮食交易中心 / 湖北粮网",
      "title": "交易周报第493期",
      "date": "2024-09-20",
      "url": "http://www.hbgrain.com/xxfw/jyfxbg_new/202409/t20240920_78752.shtml"
    },
    {
      "id": "P5",
      "org": "武汉国家粮食交易中心 / 湖北粮网",
      "title": "2024年荆州、宜昌等地中晚籼稻市场形势调研报告",
      "date": "2024-09-10",
      "url": "http://hbgrain.com/xxfw/lyxx/202409/t20240910_78675.shtml"
    }
  ]
}
