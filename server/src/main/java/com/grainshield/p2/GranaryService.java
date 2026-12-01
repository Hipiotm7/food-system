package com.grainshield.p2;

import com.grainshield.common.BizException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * P2 粮仓台账 + 品种管理 · 范曦蓓（整合人陈硕按 p1/p4 样板补齐实现）
 *
 * 业务规则（对应一期范围清单 F-03 / F-09）：
 *   - 粮仓编号必填且全局唯一（新增 / 更新都校验，更新时排除自身）
 *   - 粮仓名称必填；仓容不能为负数
 *   - 有库存记录的粮仓禁止删除（防止库存 / 单据变成孤儿数据）
 *   - 品种名称必填且唯一（出入库登记的下拉数据源，改重名会造成两份单据口径漂移）
 *
 * 管理员专属的增删改由 common.AuthInterceptor 按 /api/granaries、/api/grain-types
 * 统一拦截（仓管员返回 403），本层不重复实现。
 */
@Service
public class GranaryService {

    private final GranaryRepository repository;

    public GranaryService(GranaryRepository repository) {
        this.repository = repository;
    }

    // ---------------- 粮仓台账 ----------------

    public List<Map<String, Object>> listGranaries(Map<String, Object> query) {
        String keyword = query == null ? null : str(query.get("keyword"));
        return repository.listGranaries(keyword);
    }

    public Map<String, Object> getGranary(long id) {
        Map<String, Object> granary = repository.findGranaryById(id);
        if (granary == null) {
            throw new BizException("粮仓不存在");
        }
        return granary;
    }

    public Map<String, Object> createGranary(Map<String, Object> body) {
        String code = str(body.get("granary_code"));
        String name = str(body.get("name"));
        if (code.isEmpty()) {
            throw new BizException("粮仓编号不能为空");
        }
        if (name.isEmpty()) {
            throw new BizException("粮仓名称不能为空");
        }
        if (repository.granaryCodeExists(code, null)) {
            throw new BizException("粮仓编号已存在：" + code);
        }
        BigDecimal capacity = num(body.get("capacity"));
        if (capacity.signum() < 0) {
            throw new BizException("仓容不能为负数");
        }
        return repository.insertGranary(code, name, str(body.get("address")),
                capacity, longOf(body.get("keeper_id")));
    }

    public Map<String, Object> updateGranary(long id, Map<String, Object> body) {
        Map<String, Object> exists = repository.findGranaryById(id);
        if (exists == null) {
            throw new BizException("粮仓不存在");
        }
        String code = body.containsKey("granary_code") ? str(body.get("granary_code")) : str(exists.get("granary_code"));
        String name = body.containsKey("name") ? str(body.get("name")) : str(exists.get("name"));
        if (code.isEmpty()) {
            throw new BizException("粮仓编号不能为空");
        }
        if (name.isEmpty()) {
            throw new BizException("粮仓名称不能为空");
        }
        if (repository.granaryCodeExists(code, id)) {
            throw new BizException("粮仓编号已存在：" + code);
        }
        if (body.containsKey("capacity")) {
            BigDecimal capacity = num(body.get("capacity"));
            if (capacity.signum() < 0) {
                throw new BizException("仓容不能为负数");
            }
        }
        // 只透传白名单字段，前端多传的键一律忽略
        Map<String, Object> patch = new HashMap<String, Object>();
        for (String key : new String[]{"granary_code", "name", "address", "capacity", "keeper_id"}) {
            if (body.containsKey(key)) {
                patch.put(key, key.equals("capacity") ? num(body.get(key)) : body.get(key));
            }
        }
        return repository.updateGranary(id, patch);
    }

    public void deleteGranary(long id) {
        Map<String, Object> exists = repository.findGranaryById(id);
        if (exists == null) {
            throw new BizException("粮仓不存在");
        }
        if (repository.hasInventory(id)) {
            throw new BizException("该粮仓存在库存记录，禁止删除");
        }
        repository.deleteGranary(id);
    }

    // ---------------- 品种基础资料（F-09） ----------------

    public List<Map<String, Object>> listGrainTypes() {
        return repository.listGrainTypes();
    }

    public Map<String, Object> createGrainType(Map<String, Object> body) {
        String name = str(body.get("grain_type_name"));
        if (name.isEmpty()) {
            throw new BizException("品种名称不能为空");
        }
        if (repository.grainTypeNameExists(name, null)) {
            throw new BizException("品种已存在：" + name);
        }
        return repository.insertGrainType(name);
    }

    public Map<String, Object> updateGrainType(long id, Map<String, Object> body) {
        String name = body == null ? "" : str(body.get("grain_type_name"));
        if (name.isEmpty()) {
            throw new BizException("品种名称不能为空");
        }
        if (repository.grainTypeNameExists(name, id)) {
            throw new BizException("品种已存在：" + name);
        }
        Map<String, Object> updated = repository.updateGrainType(id, name);
        if (updated == null) {
            throw new BizException("品种不存在");
        }
        return updated;
    }

    // ---------------- 工具 ----------------

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v).trim();
    }

    private static long longOf(Object v) {
        if (v == null) return 0L;
        if (v instanceof Number) return ((Number) v).longValue();
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static BigDecimal num(Object v) {
        if (v == null) return BigDecimal.ZERO;
        if (v instanceof BigDecimal) return (BigDecimal) v;
        if (v instanceof Number) return BigDecimal.valueOf(((Number) v).doubleValue());
        String s = String.valueOf(v).trim();
        if (s.isEmpty()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(s);
        } catch (NumberFormatException e) {
            throw new BizException("数量格式不合法：" + s);
        }
    }
}
