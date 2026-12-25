package com.lab.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.lab.entity.Reservation;
import com.lab.entity.UsageRecord;
import com.lab.mapper.ReservationMapper;
import com.lab.mapper.UsageRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** 爽约判定：已批准但过了结束时间仍未签到的预约，记为 MISSED 并扣信用分。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NoShowService {

    private final ReservationMapper reservationMapper;
    private final UsageRecordMapper usageMapper;
    private final CreditService creditService;
    private final PlatformTransactionManager transactionManager;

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
    public List<String> runOnce() {
        return judgeDetail();
    }

    public int judge() {
        return judgeDetail().size();
    }

    private List<String> judgeDetail() {
        LocalDateTime now = LocalDateTime.now();
        List<Reservation> approved = reservationMapper.selectList(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getStatus, "APPROVED")
                .le(Reservation::getReserveDate, now.toLocalDate().toString()));
        List<String> handled = new ArrayList<>();

        for (Reservation reservation : approved) {
            try {
                if (!isPastGracePeriod(reservation, now)) {
                    continue;
                }
                if (processOne(reservation.getId())) {
                    handled.add("预约#" + reservation.getId() + " 用户" + reservation.getUserId()
                            + " " + reservation.getReserveDate());
                }
            } catch (RuntimeException e) {
                log.warn("爽约判定失败 reservation={}", reservation.getId(), e);
            }
        }
        return handled;
    }

    private boolean isPastGracePeriod(Reservation reservation, LocalDateTime now) {
        LocalDateTime end = LocalDateTime.of(
                LocalDate.parse(reservation.getReserveDate()), LocalTime.parse(reservation.getEndTime()));
        return !now.isBefore(end.plusMinutes(Math.max(0, graceMinutes)));
    }

    /** 每条预约独立事务：状态迁移成功者才会扣分，失败时状态和信用日志一起回滚。 */
    private boolean processOne(Long reservationId) {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        Boolean processed = transaction.execute(status -> {
            Reservation reservation = reservationMapper.selectById(reservationId);
            if (reservation == null || !"APPROVED".equals(reservation.getStatus())) {
                return false;
            }

            Long usageCount = usageMapper.selectCount(new LambdaQueryWrapper<UsageRecord>()
                    .eq(UsageRecord::getReservationId, reservationId));
            if (usageCount != null && usageCount > 0) {
                return false;
            }

            int changed = reservationMapper.update(null, new LambdaUpdateWrapper<Reservation>()
                    .eq(Reservation::getId, reservationId)
                    .eq(Reservation::getStatus, "APPROVED")
                    .set(Reservation::getStatus, "MISSED"));
            if (changed != 1) {
                return false;
            }

            creditService.change(reservation.getUserId(), -missPenalty, "预约爽约，扣除信用分");
            return true;
        });

        if (Boolean.TRUE.equals(processed)) {
            log.info("判定爽约：预约 {} 扣 {} 分", reservationId, missPenalty);
            return true;
        }
        return false;
    }
}
