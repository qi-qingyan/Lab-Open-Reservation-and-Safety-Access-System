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
        // Serialize reservation checks per lab so concurrent requests cannot both pass the overlap check.
        Lab lab = labMapper.selectByIdForUpdate(req.getLabId());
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
        String act = action == null ? "" : action.trim();
        if (!"approve".equalsIgnoreCase(act) && !"reject".equalsIgnoreCase(act)) {
            throw new BizException(400, "action 只能是 approve 或 reject");
        }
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
        if ("approve".equalsIgnoreCase(act)) {
            // Same lock order as create(): the lab row is the serialization point for conflicts.
            Lab lab = labMapper.selectByIdForUpdate(r.getLabId());
            if (lab == null) {
                throw new BizException(404, "实验室不存在或已删除");
            }
            if (lab.getActive() == null || lab.getActive() == 0) {
                throw new BizException(409, "实验室已停用，无法批准");
            }
            // 当前读（FOR UPDATE）避免 MySQL 可重复读快照漏看持锁期间并发提交的预约。
            List<Reservation> same = reservationMapper.selectActiveOverlappingForUpdate(
                    r.getLabId(), r.getReserveDate(), r.getId());
            boolean overlaps = same.stream().anyMatch(other ->
                    minutes(r.getStartTime()) < minutes(other.getEndTime())
                            && minutes(other.getStartTime()) < minutes(r.getEndTime()));
            if (overlaps) {
                throw new BizException(409, "该时段已被占用，无法批准");
            }
        }

        String nextStatus = "approve".equalsIgnoreCase(act) ? "APPROVED" : "REJECTED";
        int updated = reservationMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Reservation>()
                .eq(Reservation::getId, id)
                .eq(Reservation::getStatus, "PENDING")
                .set(Reservation::getStatus, nextStatus)
                .set(Reservation::getApproverId, approver.id())
                .set(Reservation::getApprovedAt, LocalDateTime.now()));
        if (updated != 1) {
            throw new BizException(409, "预约状态已变化，请刷新后重试");
        }
    }

    @Transactional
    public void cancel(Long id, CurrentUser user) {
        Reservation r = reservationMapper.selectById(id);
        if (r == null) {
            throw new BizException(404, "预约不存在");
        }
        boolean owner = r.getUserId().equals(user.id());
        boolean admin = "ADMIN".equals(user.role());
        if (!owner && !admin) {
            throw new BizException(403, "只能取消自己的预约");
        }
        int updated = reservationMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Reservation>()
                .eq(Reservation::getId, id)
                .in(Reservation::getStatus, List.of("PENDING", "APPROVED"))
                .set(Reservation::getStatus, "CANCELLED"));
        if (updated != 1) {
            throw new BizException(409, "该预约当前状态无法取消");
        }
    }
}
