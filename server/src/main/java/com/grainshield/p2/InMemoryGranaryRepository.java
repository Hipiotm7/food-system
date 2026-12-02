package com.grainshield.p2;

import com.grainshield.common.DemoDataStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * P2 粮仓台账 · 范曦蓓（交付）／整合人陈硕（数据源统一）
 *
 * 内存实现（默认，grainshield.p2.storage=memory）：委托 common/DemoDataStore，
 * 即内存模式下 P2/P3/P4/P5 共用的唯一数据仓，基线严格对齐 db/demo_data.sql。
 *
 * 【整合说明】原实现读写 P6 的 MockStore，注释里写「P3/P4/P5 看到的数据完全一致」，
 * 但当时 P4/P5 的内存实现各自持有独立快照（P5 粮仓甚至叫「城东一号仓」），
 * 实际并不联动：README 也记录了「看板跨模块断点」。整合后把依赖换成 DemoDataStore，
 * 建仓 → P3 可立即入库 → P5 看板计数 +1 全链路打通，业务规则与接口签名均未改动。
 *
 * 接真实数据库时把 storage 切成 jdbc 即可，本类会退出容器。
 */
@Repository
@ConditionalOnProperty(name = "grainshield.p2.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryGranaryRepository implements GranaryRepository {

    private final DemoDataStore store;

    public InMemoryGranaryRepository(DemoDataStore store) {
        this.store = store;
    }

    @Override
    public List<Granary> findAll(String keyword, String granaryCode, String name) {
        List<Granary> out = new ArrayList<>();
        for (Map<String, Object> row : store.listGranaries(keyword)) {
            Granary g = map(row);
            if (contains(g.getGranaryCode(), granaryCode) && contains(g.getName(), name)) {
                out.add(g);
            }
        }
        return out;
    }

    @Override
    public Granary findById(long id) {
        Map<String, Object> row = store.findGranary(id);
        return row == null ? null : map(row);
    }

    @Override
    public Granary insert(Granary granary) {
        return map(store.insertGranary(
                granary.getGranaryCode(), granary.getName(), granary.getAddress(),
                granary.getCapacity(), granary.getKeeperId()));
    }

    @Override
    public Granary update(long id, Granary granary) {
        Map<String, Object> patch = new LinkedHashMap<>();
        patch.put("granary_code", granary.getGranaryCode());
        patch.put("name", granary.getName());
        patch.put("address", granary.getAddress());
        patch.put("capacity", granary.getCapacity());
        patch.put("keeper_id", granary.getKeeperId());
        return map(store.updateGranary(id, patch));
    }

    @Override
    public void delete(long id) {
        store.deleteGranary(id);
    }

    @Override
    public boolean existsCode(String granaryCode, Long excludeId) {
        return store.granaryCodeExists(granaryCode, excludeId);
    }

    @Override
    public double stockOf(long granaryId) {
        double sum = 0D;
        for (Map<String, Object> row : store.listInventoryByGranary(granaryId)) {
            Object qty = row.get("quantity");
            if (qty instanceof Number) {
                sum += ((Number) qty).doubleValue();
            }
        }
        return sum;
    }

    private static boolean contains(String value, String filter) {
        if (filter == null || filter.trim().isEmpty()) {
            return true;
        }
        return value != null && value.contains(filter.trim());
    }

    private static Granary map(Map<String, Object> row) {
        Granary g = new Granary();
        g.setId(asLong(row.get("id")));
        g.setGranaryCode(asString(row.get("granary_code")));
        g.setName(asString(row.get("name")));
        g.setAddress(asString(row.get("address")));
        g.setCapacity(asDecimal(row.get("capacity")));
        // DemoDataStore 对空缺的 keeper_id 落 0；JDBC 实现是 NULL，这里归一成 null 保持一致
        Long keeperId = asLong(row.get("keeper_id"));
        g.setKeeperId(keeperId == null || keeperId == 0L ? null : keeperId);
        g.setCreatedAt(asString(row.get("created_at")));
        return g;
    }

    private static Long asLong(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : null;
    }

    private static BigDecimal asDecimal(Object value) {
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        if (value instanceof Number) {
            return BigDecimal.valueOf(((Number) value).doubleValue());
        }
        return value == null ? null : new BigDecimal(String.valueOf(value));
    }

    private static String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
