package com.lab.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.common.BizException;
import com.lab.entity.Reservation;
import com.lab.entity.UsageRecord;
import com.lab.mapper.ReservationMapper;
import com.lab.mapper.UsageRecordMapper;
import com.lab.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UsageService {

    private final UsageRecordMapper usageMapper;
    private final ReservationMapper reservationMapper;
    private final CreditService creditService;

    @Value("${lab.credit.overtime-penalty:5}")
    private int overtimePenalty;

    @Transactional
    public UsageRecord checkin(Long reservationId, CurrentUser user) {
        Reservation r = reservationMapper.selectById(reservationId);
        if (r == null) {
            throw new BizException(404, "预约不存在");
        }
        if (!"APPROVED".equals(r.getStatus())) {
            throw new BizException(409, "只有已批准的预约才能签到");
        }
        if (!r.getUserId().equals(user.id())) {
            throw new BizException(403, "只能为自己签到");
        }
        Long open = usageMapper.selectCount(new LambdaQueryWrapper<UsageRecord>()
                .eq(UsageRecord::getReservationId, reservationId)
                .eq(UsageRecord::getStatus, "OPEN"));
        if (open != null && open > 0) {
            throw new BizException(409, "已签到，请勿重复签到");
        }
        UsageRecord u = new UsageRecord();
        u.setReservationId(reservationId);
        u.setUserId(user.id());
        u.setLabId(r.getLabId());
        u.setCheckinAt(LocalDateTime.now());
        u.setStatus("OPEN");
        u.setOvertime(0);
        usageMapper.insert(u);
        return u;
    }

    @Transactional
    public UsageRecord checkout(Long reservationId, CurrentUser user) {
        UsageRecord u = usageMapper.selectOne(new LambdaQueryWrapper<UsageRecord>()
                .eq(UsageRecord::getReservationId, reservationId)
                .eq(UsageRecord::getStatus, "OPEN")
                .last("limit 1"));
        if (u == null) {
            throw new BizException(404, "没有进行中的使用记录");
        }
        if (!u.getUserId().equals(user.id())) {
            throw new BizException(403, "只能签退自己的记录");
        }
        LocalDateTime now = LocalDateTime.now();
        u.setCheckoutAt(now);
        long mins = Duration.between(u.getCheckinAt(), now).toMinutes();
        u.setMinutes((int) mins);
        u.setStatus("CLOSED");

        Reservation r = reservationMapper.selectById(reservationId);
        boolean overtime = false;
        if (r != null) {
            int endMin = Integer.parseInt(r.getEndTime().split(":")[0]) * 60 + Integer.parseInt(r.getEndTime().split(":")[1]);
            int nowMin = now.getHour() * 60 + now.getMinute();
            if (r.getReserveDate().equals(now.toLocalDate().toString()) && nowMin > endMin) {
                overtime = true;
                u.setOvertime(1);
                creditService.change(u.getUserId(), -overtimePenalty, "超时签退，扣除信用分");
            }
            r.setStatus("FINISHED");
            reservationMapper.updateById(r);
        }
        usageMapper.updateById(u);
        return u;
    }

    public List<UsageRecord> mine(Long userId) {
        return usageMapper.selectList(new LambdaQueryWrapper<UsageRecord>()
                .eq(UsageRecord::getUserId, userId)
                .orderByDesc(UsageRecord::getId));
    }
}