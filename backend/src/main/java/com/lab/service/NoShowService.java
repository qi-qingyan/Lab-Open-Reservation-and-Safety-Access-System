package com.lab.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.entity.Reservation;
import com.lab.entity.UsageRecord;
import com.lab.mapper.ReservationMapper;
import com.lab.mapper.UsageRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** 爽约判定：已批准但过了结束时间仍未签到的预约，记为 MISSED 并扣信用分 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NoShowService {

    private final ReservationMapper reservationMapper;
    private final UsageRecordMapper usageMapper;
    private final CreditService creditService;

    @Value("${lab.credit.miss-penalty:10}")
    private int missPenalty;

    /** 结束时间后多少分钟判定爽约 */
    @Value("${lab.credit.noshow-grace-minutes:30}")
    private int graceMinutes;

    /** 每 10 分钟自动扫描一次 */
    @Scheduled(initialDelay = 60_000, fixedDelay = 600_000)
    public void scheduledRun() {
        int n = judge();
        if (n > 0) {
            log.info("爽约判定：本次处理 {} 条", n);
        }
    }

    /** 手动触发（管理员接口/答辩演示用） */
    @Transactional
    public List<String> runOnce() {
        return judgeDetail();
    }

    @Transactional
    public int judge() {
        return judgeDetail().size();
    }

    private List<String> judgeDetail() {
        List<String> handled = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        List<Reservation> approved = reservationMapper.selectList(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getStatus, "APPROVED"));

        for (Reservation r : approved) {
            try {
                LocalDateTime end = LocalDateTime.of(
                        java.time.LocalDate.parse(r.getReserveDate()),
                        LocalTime.parse(r.getEndTime()));
                if (now.isBefore(end.plusMinutes(graceMinutes))) {
                    continue;
                }
                Long used = usageMapper.selectCount(new LambdaQueryWrapper<UsageRecord>()
                        .eq(UsageRecord::getReservationId, r.getId()));
                if (used != null && used > 0) {
                    continue;
                }
                r.setStatus("MISSED");
                reservationMapper.updateById(r);
                creditService.change(r.getUserId(), -missPenalty, "预约爽约，扣除信用分");
                handled.add("预约#" + r.getId() + " 用户" + r.getUserId() + " " + r.getReserveDate());
                log.info("判定爽约：预约 {} 用户 {} 扣 {} 分", r.getId(), r.getUserId(), missPenalty);
            } catch (Exception e) {
                log.warn("爽约判定失败 reservation={}", r.getId(), e);
            }
        }
        return handled;
    }
}