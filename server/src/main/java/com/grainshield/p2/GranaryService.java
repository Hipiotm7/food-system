package com.grainshield.p2;

import com.grainshield.common.BizException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * P2 粮仓台账业务 · 范曦蓓
 *
 * 规则（对应 openapi.yaml 的说明与验收脚本）：
 *   1. 编号、名称必填；编号唯一（新增和修改都校验，且修改时排除自身）；
 *   2. 删除前校验该仓库存，已有库存则拒绝，避免把 P3 的库存数据变成孤儿数据。
 */
@Service
public class GranaryService {

    private final GranaryRepository repository;

    public GranaryService(GranaryRepository repository) {
        this.repository = repository;
    }

    public List<Granary> list(String keyword, String granaryCode, String name) {
        return repository.findAll(trimToNull(keyword), trimToNull(granaryCode), trimToNull(name));
    }

    public Granary get(long id) {
        Granary granary = repository.findById(id);
        if (granary == null) {
            throw new BizException("粮仓不存在");
        }
        return granary;
    }

    public Granary create(Granary input) {
        normalize(input);
        if (repository.existsCode(input.getGranaryCode(), null)) {
            throw new BizException("粮仓编号已存在：" + input.getGranaryCode());
        }
        return repository.insert(input);
    }

    public Granary update(long id, Granary input) {
        get(id);
        normalize(input);
        input.setId(id);
        if (repository.existsCode(input.getGranaryCode(), id)) {
            throw new BizException("粮仓编号已存在：" + input.getGranaryCode());
        }
        return repository.update(id, input);
    }

    public void delete(long id) {
        Granary exists = get(id);
        double stock = repository.stockOf(id);
        if (stock > 0D) {
            String amount = BigDecimal.valueOf(stock).stripTrailingZeros().toPlainString();
            throw new BizException("该粮仓已有库存 " + amount + " 吨，禁止删除");
        }
        repository.delete(exists.getId());
    }

    private void normalize(Granary input) {
        String code = input.getGranaryCode() == null ? "" : input.getGranaryCode().trim();
        if (code.isEmpty()) {
            throw new BizException("粮仓编号不能为空");
        }
        String name = input.getName() == null ? "" : input.getName().trim();
        if (name.isEmpty()) {
            throw new BizException("粮仓名称不能为空");
        }
        input.setGranaryCode(code);
        input.setName(name);
        input.setAddress(trimToNull(input.getAddress()));
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
