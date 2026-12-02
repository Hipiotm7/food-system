package com.grainshield.p2;

import com.grainshield.common.BizException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * P2 品种基础资料业务 · 范曦蓓
 * 规则：名称必填、名称唯一（新增与改名都校验），品种一旦被出入库引用不做物理删除。
 */
@Service
public class GrainTypeService {

    private final GrainTypeRepository repository;

    public GrainTypeService(GrainTypeRepository repository) {
        this.repository = repository;
    }

    public List<GrainType> list() {
        return repository.findAll();
    }

    public GrainType create(String grainTypeName) {
        String name = requireName(grainTypeName);
        if (repository.existsName(name, null)) {
            throw new BizException("品种已存在：" + name);
        }
        return repository.insert(name);
    }

    public GrainType update(long id, String grainTypeName) {
        GrainType exists = repository.findById(id);
        if (exists == null) {
            throw new BizException("品种不存在");
        }
        String name = requireName(grainTypeName);
        if (repository.existsName(name, id)) {
            throw new BizException("品种已存在：" + name);
        }
        return repository.update(id, name);
    }

    private static String requireName(String grainTypeName) {
        String name = grainTypeName == null ? "" : grainTypeName.trim();
        if (name.isEmpty()) {
            throw new BizException("品种名称不能为空");
        }
        return name;
    }
}
