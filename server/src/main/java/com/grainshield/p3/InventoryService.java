package com.grainshield.p3;

import com.grainshield.common.BizException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * P3 出入库与库存 · 阮宇翔
 *
 * 业务逻辑层。行为严格对齐骨架里的 MockStore：
 *   - 入库数量 <= 0 拦截；出库数量 <= 0 拦截
 *   - 出库库存不足拦截，错误消息格式保持一致
 *   - 预警 min_quantity > 0 且 quantity < min_quantity（等于阈值不预警，补货自动解除）
 * 写操作全部加 @Transactional，保证「单据生成」与「库存变动」同成功同回滚。
 */
@Service
public class InventoryService {

    private static final DateTimeFormatter ORDER_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    @Autowired
    private InventoryRepository repo;

    // ---------------- 入库 ----------------

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createInbound(Map<String, Object> body, Map<String, Object> operator) {
        BigDecimal qty = num(body.get("quantity"));
        if (qty.signum() <= 0) {
            throw new BizException("入库数量必须大于 0");
        }
        String grainType = str(body.get("grain_type"));
        long granaryId = integer(body.get("granary_id"));
        if (!repo.granaryExists(granaryId)) {
            throw new BizException("粮仓不存在");
        }
        if (grainType.isEmpty()) {
            throw new BizException("品种不能为空");
        }

        repo.ensureInventory(granaryId, grainType);
        repo.addQuantity(granaryId, grainType, qty);
        long id = repo.insertInbound(orderNo("RK"), granaryId, grainType, qty, operatorId(operator));
        return repo.findInbound(id);
    }

    public Map<String, Object> getInbound(int id) {
        Map<String, Object> order = repo.findInbound(id);
        if (order == null) {
            throw new BizException("入库单不存在");
        }
        return order;
    }

    public List<Map<String, Object>> listInbound(Map<String, Object> query) {
        return repo.listOrders("inbound_order", query);
    }

    // ---------------- 出库 ----------------

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createOutbound(Map<String, Object> body, Map<String, Object> operator) {
        BigDecimal qty = num(body.get("quantity"));
        if (qty.signum() <= 0) {
            throw new BizException("出库数量必须大于 0");
        }
        String grainType = str(body.get("grain_type"));
        long granaryId = integer(body.get("granary_id"));
        if (grainType.isEmpty()) {
            throw new BizException("品种不能为空");
        }
        if (granaryId <= 0) {
            throw new BizException("粮仓不能为空");
        }

        BigDecimal current = repo.currentQuantity(granaryId, grainType);
        if (current.compareTo(qty) < 0) {
            throw new BizException("库存不足：当前 " + plain(current) + " 吨，本次出库 " + plain(qty) + " 吨");
        }
        // 条件更新失败说明并发下已被别人扣走，同样按库存不足处理，事务回滚
        if (!repo.deductQuantity(granaryId, grainType, qty)) {
            throw new BizException("库存不足，请重试");
        }
        long id = repo.insertOutbound(orderNo("CK"), granaryId, grainType, qty, operatorId(operator));
        return repo.findOutbound(id);
    }

    public List<Map<String, Object>> listOutbound(Map<String, Object> query) {
        return repo.listOrders("outbound_order", query);
    }

    // ---------------- 库存 ----------------

    public List<Map<String, Object>> listInventory() {
        return repo.listInventory();
    }

    public List<Map<String, Object>> getInventoryByGranary(int granaryId) {
        return repo.listInventoryByGranary(granaryId);
    }

    // ---------------- 库存预警（老师必做） ----------------

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> setThreshold(Map<String, Object> body) {
        BigDecimal min = num(body.get("min_quantity"));
        if (min.signum() < 0) {
            throw new BizException("预警阈值不能为负数");
        }
        long granaryId = integer(body.get("granary_id"));
        String grainType = str(body.get("grain_type"));
        if (granaryId <= 0) {
            throw new BizException("粮仓不能为空");
        }
        if (grainType.isEmpty()) {
            throw new BizException("品种不能为空");
        }

        repo.ensureInventory(granaryId, grainType);
        repo.updateThreshold(granaryId, grainType, min);
        return repo.findInventoryRow(granaryId, grainType);
    }

    /** 预警列表由 SQL 动态计算，补货达标即自动解除，不存预警表 */
    public List<Map<String, Object>> listWarnings() {
        return repo.listWarnings();
    }

    // ---------------- 工具 ----------------

    /** 单据编号：时间戳 + 3 位随机数，避免并发下撞唯一索引 */
    private static String orderNo(String prefix) {
        return prefix + LocalDateTime.now().format(ORDER_TIME)
                + String.format("%03d", ThreadLocalRandom.current().nextInt(1000));
    }

    private static long operatorId(Map<String, Object> operator) {
        return operator == null ? 0L : integer(operator.get("id"));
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

    private static long integer(Object v) {
        if (v == null) return 0L;
        if (v instanceof Number) return ((Number) v).longValue();
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v).trim();
    }

    private static String plain(BigDecimal v) {
        return v.stripTrailingZeros().toPlainString();
    }
}
