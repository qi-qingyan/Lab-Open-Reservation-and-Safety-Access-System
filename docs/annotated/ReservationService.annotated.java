package com.lab.service;

// ============================================================================
// 【注解版】ReservationService —— 预约模块的业务核心
// 读法：先看 create() 的 9 个校验步骤，再看 decide()/cancel() 的状态流转。
// 本文件仅用于阅读学习，不参与编译（放在 docs/annotated 下）。
// ============================================================================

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

@Service                       // 【注解】告诉 Spring：启动时创建这个类的单例对象，并交给容器管理
@RequiredArgsConstructor       // 【注解】Lombok：为所有 final 字段生成构造方法，Spring 用它完成「依赖注入」
public class ReservationService {

    // 【注解】这四个字段就是依赖，不用自己 new，Spring 启动时塞进来
    private final ReservationMapper reservationMapper;  // 操作 t_reservation 表
    private final LabMapper labMapper;                  // 操作 t_lab 表
    private final PermitService permitService;           // 查准入凭证
    private final CreditService creditService;           // 查/改信用分

    /**
     * 【注解】把 "14:00" 这种字符串转成分钟数（14*60=840）。
     * 为什么这么写？因为数据库里时间存的是字符串，比较大小必须先转成数字。
     */
    private static int minutes(String hhmm) {
        String[] p = hhmm.split(":");
        return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
    }

    /**
     * 【注解】创建预约 —— 整个系统业务规则最集中的方法。
     * 下面 9 步按顺序执行，任何一步不满足就抛 BizException，由全局异常处理器转成 JSON。
     */
    @Transactional  // 【注解】整个方法在一个事务里：要么全部成功，要么全部回滚
    public Reservation create(CurrentUser user, ReservationRequest req) {

        // ---- 校验 1：实验室是否存在且启用 ----
        Lab lab = labMapper.selectById(req.getLabId());
        if (lab == null || lab.getActive() == null || lab.getActive() == 0) {
            throw new BizException(404, "实验室不存在或已停用");
        }

        // ---- 校验 2：日期格式（解析失败说明不是 yyyy-MM-dd）----
        LocalDate day;
        try {
            day = LocalDate.parse(req.getDay());
        } catch (DateTimeParseException e) {
            throw new BizException(400, "日期格式应为 yyyy-MM-dd");
        }
        // ---- 校验 3：不能约过去、最多提前 30 天 ----
        if (day.isBefore(LocalDate.now())) {
            throw new BizException(400, "不能预约过去的日期");
        }
        if (day.isAfter(LocalDate.now().plusDays(30))) {
            throw new BizException(400, "最多只能预约 30 天内");
        }

        // ---- 校验 4：时间合法性（转成分钟再比大小）----
        int start = minutes(req.getStartTime());
        int end = minutes(req.getEndTime());
        if (start >= end) {
            throw new BizException(400, "开始时间必须早于结束时间");
        }
        if (end - start < 30) {
            throw new BizException(400, "单次预约至少 30 分钟");
        }

        // ---- 校验 5：必须落在实验室开放时段内 ----
        if (start < minutes(lab.getOpenFrom()) || end > minutes(lab.getOpenTo())) {
            throw new BizException(400, "超出实验室开放时间（" + lab.getOpenFrom() + "-" + lab.getOpenTo() + "）");
        }

        // ---- 校验 6：信用分门槛（< 60 分直接抛 403）----
        creditService.ensureCanReserve(user.id());

        // ---- 校验 7：安全准入（高危实验室必须先考试拿凭证）----
        // 这是本系统「先培训、后准入、再预约」的落点
        if (lab.getNeedExam() != null && lab.getNeedExam() == 1) {
            permitService.requireValid(user.id(), lab.getId());
        }

        // ---- 校验 8：时段冲突 ----
        // 先查出「同一实验室 + 同一天 + 未结束」的所有预约，再在内存里逐个判断是否重叠
        List<Reservation> same = reservationMapper.selectList(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getLabId, lab.getId())          // WHERE lab_id = ?
                .eq(Reservation::getReserveDate, req.getDay())   // AND reserve_date = ?
                .in(Reservation::getStatus, List.of("PENDING", "APPROVED"))); // AND status IN (...)
        for (Reservation r : same) {
            // 【核心算法】区间重叠：我的开始 < 你的结束，且 你的开始 < 我的结束
            boolean overlap = start < minutes(r.getEndTime()) && minutes(r.getStartTime()) < end;
            if (overlap) {
                if (r.getUserId().equals(user.id())) {
                    throw new BizException(409, "你在该时段已有预约");
                }
                throw new BizException(409, "该时段已被占用（" + r.getStartTime() + "-" + r.getEndTime() + "）");
            }
        }

        // ---- 校验 9：容量上限 ----
        // 只统计「已批准」的，因为待审批还没真正占用容量
        long approved = same.stream()
                .filter(r -> "APPROVED".equals(r.getStatus()))
                .filter(r -> start < minutes(r.getEndTime()) && minutes(r.getStartTime()) < end)
                .count();
        if (lab.getCapacity() != null && approved >= lab.getCapacity()) {
            throw new BizException(409, "该时段人数已满");
        }

        // ---- 全部通过，落库（状态 PENDING，等老师审批）----
        Reservation r = new Reservation();
        r.setUserId(user.id());
        r.setLabId(lab.getId());
        r.setEquipmentId(req.getEquipmentId());
        r.setReserveDate(req.getDay());
        r.setStartTime(req.getStartTime());
        r.setEndTime(req.getEndTime());
        r.setPurpose(req.getPurpose());
        r.setStatus("PENDING");              // 【状态机起点】
        r.setCreatedAt(LocalDateTime.now());
        reservationMapper.insert(r);         // INSERT INTO t_reservation ...
        return r;                            // 返回给 Controller → 再包成 Result
    }

    /** 【注解】我的预约：按用户过滤，按 id 倒序（最新的在前） */
    public List<Reservation> mine(Long userId) {
        return reservationMapper.selectList(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getUserId, userId)
                .orderByDesc(Reservation::getId));
    }

    /** 【注解】待审批列表：教师/管理员用，按日期正序（最近的先审） */
    public List<Reservation> pending() {
        return reservationMapper.selectList(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getStatus, "PENDING")
                .orderByAsc(Reservation::getReserveDate));
    }

    /** 【注解】全部预约：管理端展示，限制 200 条防卡顿（.last 用于拼 SQL 尾部） */
    public List<Reservation> all() {
        return reservationMapper.selectList(new LambdaQueryWrapper<Reservation>()
                .orderByDesc(Reservation::getId)
                .last("limit 200"));
    }

    /**
     * 【注解】审批：状态机 PENDING → APPROVED / REJECTED。
     * 三个校验：存在性 → 只有 PENDING 能审 → 不能审自己的。
     */
    @Transactional
    public void decide(Long id, String action, CurrentUser approver) {
        Reservation r = reservationMapper.selectById(id);
        if (r == null) {
            throw new BizException(404, "预约不存在");
        }
        // 【注解】防止重复审批：已经 APPROVED 的再点一次会 409
        if (!"PENDING".equals(r.getStatus())) {
            throw new BizException(409, "该预约当前状态为 " + r.getStatus() + "，不能重复审批");
        }
        // 【注解】防止自批（学生不能审自己的，老师也不能审自己的）
        if (r.getUserId().equals(approver.id())) {
            throw new BizException(403, "不能审批自己的预约");
        }
        r.setStatus("approve".equalsIgnoreCase(action) ? "APPROVED" : "REJECTED");
        r.setApproverId(approver.id());
        r.setApprovedAt(LocalDateTime.now());
        reservationMapper.updateById(r);
    }

    /**
     * 【注解】取消预约。
     * 权限：学生只能取消自己的；教师/管理员可以取消任何人的。
     * 状态：已结束（CANCELLED/FINISHED/MISSED）的不能取消。
     */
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

// ============================================================================
// 【自己练习的三个小改动，做完就算读懂了】
// 1. 把「至少 30 分钟」改成「至少 15 分钟」；
// 2. 增加「同一学生同一天最多 2 条预约」的限制；
// 3. 让「教师审批自己班级学生的预约」直接通过（跳过 PENDING）。
// ============================================================================
