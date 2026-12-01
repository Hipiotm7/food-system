package com.grainshield.p2;

import com.grainshield.common.MockStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * P2 粮仓台账 · 范曦蓓
 *
 * 内存实现（默认，grainshield.p2.storage=memory）：仍然读写 P6 的 MockStore，
 * 这样没有 MySQL 也能演示全链路，而且 P3 出入库、P4 环境录入、P5 看板看到的
 * 粮仓数据与台账页完全一致，不会出现「两套内存数据」。
 * 接真实数据库时把 storage 切成 jdbc 即可，本类会退出容器。
 */
@Repository
@ConditionalOnProperty(name = "grainshield.p2.storage", havingValue = "memory", matchIfMissing = true)
public class InMemoryGranaryRepository implements GranaryRepository {

    private final MockStore store;

    public InMemoryGranaryRepository(MockStore store) {
        this.store = store;
    }

    @Override
    public List<Granary> findAll(String keyword, String granaryCode, String name) {
        Map<String, Object> q = new LinkedHashMap<>();
        q.put("keyword", keyword == null ? "" : keyword);
        List<Granary> out = new ArrayList<>();
        for (Map<String, Object> row : store.listGranaries(q)) {
            Granary g = map(row);
            if (contains(g.getGranaryCode(), granaryCode) && contains(g.getName(), name)) {
                out.add(g);
            }
        }
        return out;
    }

    @Override
    public Granary findById(long id) {
        Map<String, Object> row = rawById(id);
        return row == null ? null : map(row);
    }

    @Override
    public Granary insert(Granary granary) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("granary_code", granary.getGranaryCode());
        body.put("name", granary.getName());
        body.put("address", granary.getAddress());
        body.put("capacity", granary.getCapacity());
        body.put("keeper_id", granary.getKeeperId());
        return map(store.createGranary(body));
    }

    @Override
    public Granary update(long id, Granary granary) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("granary_code", granary.getGranaryCode());
        body.put("name", granary.getName());
        body.put("address", granary.getAddress());
        body.put("capacity", granary.getCapacity());
        body.put("keeper_id", granary.getKeeperId());
        return map(store.updateGranary((int) id, body));
    }

    @Override
    public void delete(long id) {
        store.deleteGranary((int) id);
    }

    @Override
    public boolean existsCode(String granaryCode, Long excludeId) {
        for (Map<String, Object> row : store.listGranaries(new LinkedHashMap<>())) {
            Granary g = map(row);
            if (g.getGranaryCode() != null
                    && g.getGranaryCode().equals(granaryCode)
                    && (excludeId == null || !excludeId.equals(g.getId()))) {
                return true;
            }
        }
        return false;
    }

    @Override
    public double stockOf(long granaryId) {
        double sum = 0D;
        for (Map<String, Object> row : store.getInventoryByGranary((int) granaryId)) {
            Object qty = row.get("quantity");
            if (qty instanceof Number) {
                sum += ((Number) qty).doubleValue();
            }
        }
        return sum;
    }

    private Map<String, Object> rawById(long id) {
        for (Map<String, Object> row : store.listGranaries(new LinkedHashMap<>())) {
            Object value = row.get("id");
            if (value instanceof Number && ((Number) value).longValue() == id) {
                return row;
            }
        }
        return null;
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
        // MockStore 对空缺的 keeper_id 会落 0；JDBC 实现是 NULL，这里归一成 null 保持一致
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
