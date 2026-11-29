package com.lab.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.common.BizException;
import com.lab.dto.FaultRequest;
import com.lab.entity.FaultReport;
import com.lab.mapper.FaultReportMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FaultService {

    private final FaultReportMapper faultMapper;

    public FaultReport create(Long userId, FaultRequest req) {
        FaultReport f = new FaultReport();
        f.setLabId(req.getLabId());
        f.setEquipmentId(req.getEquipmentId());
        f.setUserId(userId);
        f.setDescription(req.getDescription());
        f.setStatus("OPEN");
        f.setCreatedAt(LocalDateTime.now());
        faultMapper.insert(f);
        return f;
    }

    public List<FaultReport> list(String status) {
        LambdaQueryWrapper<FaultReport> q = new LambdaQueryWrapper<FaultReport>().orderByDesc(FaultReport::getId);
        if (status != null && !status.isBlank()) {
            q.eq(FaultReport::getStatus, status);
        }
        return faultMapper.selectList(q);
    }

    public void handle(Long id, String status, String note) {
        FaultReport f = faultMapper.selectById(id);
        if (f == null) {
            throw new BizException(404, "报修记录不存在");
        }
        f.setStatus(status);
        f.setHandleNote(note);
        f.setHandledAt(LocalDateTime.now());
        faultMapper.updateById(f);
    }
}