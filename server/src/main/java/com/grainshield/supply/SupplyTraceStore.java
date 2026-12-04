package com.grainshield.supply;

import com.grainshield.common.BizException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 供应链溯源附加信息（P6 整合扩展 · 陈硕）。
 *
 * 设计取舍：为了「零改动」现有 P3 出入库接口与 63 个既有单元测试，
 * 这里不修改 InventoryRepository.commitInbound 的签名，也不改 db/schema.sql，
 * 而是按入库单号独立登记上游/下游信息，查询时与真实入库单 join。
 *
 * storage=memory 时数据随进程存活（重启清空，与项目其余演示数据一致）；
 * 云端演示镜像在 demoApi.js 中以同样字段实现并持久化到 .gs_state.json。
 */
@Component
public class SupplyTraceStore {

    private final Map<String, Map<String, Object>> traces = new ConcurrentHashMap<String, Map<String, Object>>();

    /** 登记 / 覆盖一张入库单的溯源信息 */
    public synchronized Map<String, Object> attach(Map<String, Object> body) {
        String orderNo = str(body.get("order_no"));
        if (orderNo.isEmpty()) {
            throw new BizException("单据号不能为空");
        }
        Map<String, Object> row = new LinkedHashMap<String, Object>();
        row.put("order_no", orderNo);
        row.put("origin_city", str(body.get("origin_city")));
        row.put("grade", str(body.get("grade")));
        row.put("purchase_price", body.get("purchase_price") == null ? "" : String.valueOf(body.get("purchase_price")));
        row.put("destination", str(body.get("destination")));
        traces.put(orderNo, row);
        return new LinkedHashMap<String, Object>(row);
    }

    public Map<String, Object> get(String orderNo) {
        Map<String, Object> row = traces.get(orderNo);
        return row == null ? null : new LinkedHashMap<String, Object>(row);
    }

    public List<Map<String, Object>> list() {
        return new ArrayList<Map<String, Object>>(traces.values());
    }

    public int count() { return traces.size(); }

    private static String str(Object v) { return v == null ? "" : String.valueOf(v); }
}
