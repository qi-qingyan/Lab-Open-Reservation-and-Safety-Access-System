package com.lab.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.common.BizException;
import com.lab.common.Result;
import com.lab.entity.Lab;
import com.lab.mapper.LabMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/labs")
@RequiredArgsConstructor
public class LabController {

    private final LabMapper labMapper;

    @GetMapping
    public Result<List<Lab>> list() {
        return Result.ok(labMapper.selectList(new LambdaQueryWrapper<Lab>().orderByAsc(Lab::getId)));
    }

    @PostMapping
    public Result<Lab> create(@RequestBody Lab lab) {
        Permission.admin();
        if (lab.getName() == null || lab.getName().isBlank()) {
            throw new BizException(400, "实验室名称不能为空");
        }
        if (lab.getOpenFrom() == null) {
            lab.setOpenFrom("08:00");
        }
        if (lab.getOpenTo() == null) {
            lab.setOpenTo("22:00");
        }
        if (lab.getCapacity() == null) {
            lab.setCapacity(20);
        }
        if (lab.getRiskLevel() == null) {
            lab.setRiskLevel(1);
        }
        if (lab.getNeedExam() == null) {
            lab.setNeedExam(0);
        }
        lab.setActive(1);
        lab.setDeleted(0);
        labMapper.insert(lab);
        return Result.ok(lab);
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody Lab patch) {
        Permission.admin();
        Lab lab = labMapper.selectById(id);
        if (lab == null) {
            throw new BizException(404, "实验室不存在");
        }
        patch.setId(id);
        labMapper.updateById(patch);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        Permission.admin();
        labMapper.deleteById(id);
        return Result.ok();
    }
}