package com.lab.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.common.BizException;
import com.lab.dto.ReservationRequest;
import com.lab.entity.Lab;
import com.lab.entity.Reservation;
import com.lab.mapper.LabMapper;
import com.lab.mapper.ReservationMapper;
import com.lab.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReservationService {

    private final ReservationMapper reservationMapper;
    private final LabMapper labMapper;
    private final PermitService permitService;
    private final CreditService creditService;

    private static int minutes(String hhmm) {
        String[] p = hhmm.split(":");
        return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
    }

    @Transactional
    public Reservation create(CurrentUser user, ReservationRequest req) {
        Lab lab = labMapper.selectById(req.getLabId());
        if (lab == null || lab.getActive() == null || lab.getActive() == 0) {
            throw new BizException(404, "实验室不存在或已停用");
        }
        LocalDate day;
        try {
            day = LocalDate.parse(req.getDay());
        } catch (DateTimeParseException e) {
            throw new BizException(400, "日期格式应为 yyyy-MM-dd");
        }
        if (day.isBefore(LocalDate.now())) {
            throw new BizException(400, "不能预约过去的日期");
        }
        if (day.isAfter(LocalDate.now().plusDays(30))) {
            throw new BizException(400, "最多只能预约 30 天内");
        }
        int start = minutes(req.getStartTime());
        int end = minutes(req.getEndTime());
        if (start >= end) {
            throw new BizException(400, "开始时间必须早于结束时间");
        }
        if (end - start < 30) {
            throw new BizException(400, "单次预约至少 30 分钟");
        }
        if (start < minutes(lab.getOpenFrom()) || end > minutes(lab.getOpenTo())) {
            throw new BizException(400, "超出实验室开放时间（" + lab.getOpenFrom() + "-" + lab.getOpenTo() + "）");
        }

        creditService.ensureCanReserve(user.id());

        // 安全准入：需要考试的实验室必须先取得准入凭证
        if (lab.getNeedExam() != null && lab.getNeedExam() == 1) {
            permitService.requireValid(user.id(), lab.getId());
        }

        // 时段冲突
        List<Reservation> same = reservationMapper.selectList(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getLabId, lab.getId())
                .eq(Reservation::getReserveDate, req.getDay())
                .in(Reservation::getStatus, List.of("PENDING", "APPROVED")));
        for (Reservation r : same) {
            boolean overlap = start < minutes(r.getEndTime()) && minutes(r.getStartTime()) < end;
            if (overlap) {
                if (r.getUserId().equals(user.id())) {
                    throw new BizException(409, "你在该时段已有预约");
                }
                throw new BizException(409, "该时段已被占用（" + r.getStartTime() + "-" + r.getEndTime() + "）");
            }
        }

        // 容量：同一时段已批准人数
        long approved = same.stream()
                .filter(r -> "APPROVED".equals(r.getStatus()))
                .filter(r -> start < minutes(r.getEndTime()) && minutes(r.getStartTime()) < end)
                .count();
        if (lab.getCapacity() != null && approved >= lab.getCapacity()) {
            throw new BizException(409, "该时段人数已满");
        }

        Reservation r = new Reservation();
        r.setUserId(user.id());
        r.setLabId(lab.getId());
        r.setEquipmentId(req.getEquipmentId());
        r.setReserveDate(req.getDay());
        r.setStartTime(req.getStartTime());
        r.setEndTime(req.getEndTime());
        r.setPurpose(req.getPurpose());
        r.setStatus("PENDING");
        r.setCreatedAt(LocalDateTime.now());
        reservationMapper.insert(r);
        return r;
    }

    public List<Reservation> mine(Long userId) {
        return reservationMapper.selectList(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getUserId, userId)
                .orderByDesc(Reservation::getId));
    }

    public List<Reservation> pending() {
        return reservationMapper.selectList(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getStatus, "PENDING")
                .orderByAsc(Reservation::getReserveDate));
    }

    public List<Reservation> all() {
        return reservationMapper.selectList(new LambdaQueryWrapper<Reservation>()
                .orderByDesc(Reservation::getId)
                .last("limit 200"));
    }

    @Transactional
    public void decide(Long id, String action, CurrentUser approver) {
        Reservation r = reservationMapper.selectById(id);
        if (r == null) {
            throw new BizException(404, "预约不存在");
        }
        if (!"PENDING".equals(r.getStatus())) {
            throw new BizException(409, "该预约当前状态为 " + r.getStatus() + "，不能重复审批");
        }
        if (r.getUserId().equals(approver.id())) {
            throw new BizException(403, "不能审批自己的预约");
        }
        r.setStatus("approve".equalsIgnoreCase(action) ? "APPROVED" : "REJECTED");
        r.setApproverId(approver.id());
        r.setApprovedAt(LocalDateTime.now());
        reservationMapper.updateById(r);
    }

    @Transactional
    public void cancel(Long id, CurrentUser user) {
        Reservation r = reservationMapper.selectById(id);
        if (r == null) {
            throw new BizException(404, "预约不存在");
        }
        if (!"STUDENT".equals(user.role()) && !r.getUserId().equals(user.id())) {
            throw new BizException(403, "只能取消自己的预约");
        }
        if (List.of("CANCELLED", "FINISHED", "MISSED").contains(r.getStatus())) {
            throw new BizException(409, "该预约已结束，无法取消");
        }
        r.setStatus("CANCELLED");
        reservationMapper.updateById(r);
    }
}