package com.lab.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.common.BizException;
import com.lab.entity.AccessLog;
import com.lab.entity.AccessPermit;
import com.lab.entity.Lab;
import com.lab.entity.Reservation;
import com.lab.entity.UsageRecord;
import com.lab.entity.User;
import com.lab.mapper.AccessLogMapper;
import com.lab.mapper.LabMapper;
import com.lab.mapper.ReservationMapper;
import com.lab.mapper.UsageRecordMapper;
import com.lab.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/**
 * 门禁扫码核验：凭证有效 → 找到当天有效预约 → 自动签到放行。
 */
@Service
@RequiredArgsConstructor
public class GateService {

    private final AccessPermitService permitLookup;
    private final ReservationMapper reservationMapper;
    private final UsageRecordMapper usageMapper;
    private final AccessLogMapper accessLogMapper;
    private final UserMapper userMapper;
    private final LabMapper labMapper;

    @Value("${lab.gate.key:LAB-GATE-DEMO-KEY}")
    private String gateKey;

    /** 提前多少分钟可刷卡进入 */
    private static final int EARLY_MINUTES = 15;
    /** 结束后多少分钟内仍可刷卡 */
    private static final int GRACE_MINUTES = 30;

    @Transactional
    public Map<String, Object> scan(String permitNo, String providedKey, String gateName) {
        if (providedKey == null || !providedKey.equals(gateKey)) {
            throw new BizException(403, "门禁设备密钥无效");
        }
        if (permitNo == null || permitNo.isBlank()) {
            throw new BizException(400, "凭证号不能为空");
        }

        AccessPermit permit = permitLookup.findByNo(permitNo.trim());
        if (permit == null) {
            return deny(null, null, permitNo, "凭证不存在", gateName);
        }
        if (!"VALID".equals(permit.getStatus()) || permit.getExpireAt().isBefore(LocalDateTime.now())) {
            return deny(permit.getUserId(), permit.getLabId(), permitNo, "凭证已过期或已失效", gateName);
        }

        String today = LocalDateTime.now().toLocalDate().toString();
        List<Reservation> resList = reservationMapper.selectList(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getUserId, permit.getUserId())
                .eq(Reservation::getLabId, permit.getLabId())
                .eq(Reservation::getReserveDate, today)
                .eq(Reservation::getStatus, "APPROVED")
                .orderByAsc(Reservation::getStartTime));

        LocalTime now = LocalTime.now();
        Reservation hit = null;
        for (Reservation r : resList) {
            LocalTime start = LocalTime.parse(r.getStartTime()).minusMinutes(EARLY_MINUTES);
            LocalTime end = LocalTime.parse(r.getEndTime()).plusMinutes(GRACE_MINUTES);
            if (!now.isBefore(start) && !now.isAfter(end)) {
                hit = r;
                break;
            }
        }
        if (hit == null) {
            return deny(permit.getUserId(), permit.getLabId(), permitNo, "当前时段没有已批准的预约", gateName);
        }

        UsageRecord open = usageMapper.selectOne(new LambdaQueryWrapper<UsageRecord>()
                .eq(UsageRecord::getReservationId, hit.getId())
                .eq(UsageRecord::getStatus, "OPEN")
                .last("limit 1"));
        if (open != null) {
            return deny(permit.getUserId(), permit.getLabId(), permitNo, "已签到，请勿重复刷卡", gateName);
        }
        Long done = usageMapper.selectCount(new LambdaQueryWrapper<UsageRecord>()
                .eq(UsageRecord::getReservationId, hit.getId()));
        if (done != null && done > 0) {
            return deny(permit.getUserId(), permit.getLabId(), permitNo, "该预约已使用完毕", gateName);
        }

        UsageRecord u = new UsageRecord();
        u.setReservationId(hit.getId());
        u.setUserId(permit.getUserId());
        u.setLabId(permit.getLabId());
        u.setCheckinAt(LocalDateTime.now());
        u.setStatus("OPEN");
        u.setOvertime(0);
        usageMapper.insert(u);

        AccessLog log = new AccessLog();
        log.setPermitNo(permitNo);
        log.setUserId(permit.getUserId());
        log.setLabId(permit.getLabId());
        log.setReservationId(hit.getId());
        log.setAction("ENTER");
        log.setAllowed(1);
        log.setReason("放行并自动签到");
        log.setGateKey(gateName);
        log.setAt(LocalDateTime.now());
        accessLogMapper.insert(log);

        User user = userMapper.selectById(permit.getUserId());
        Lab lab = labMapper.selectById(permit.getLabId());
        return Map.of(
                "allowed", true,
                "reason", "放行并自动签到",
                "userName", user == null ? "" : user.getRealName(),
                "labName", lab == null ? "" : lab.getName(),
                "reservationId", hit.getId(),
                "slot", hit.getStartTime() + "-" + hit.getEndTime(),
                "usageId", u.getId());
    }

    private Map<String, Object> deny(Long userId, Long labId, String permitNo, String reason, String gateName) {
        AccessLog log = new AccessLog();
        log.setPermitNo(permitNo);
        log.setUserId(userId);
        log.setLabId(labId);
        log.setAction("DENY");
        log.setAllowed(0);
        log.setReason(reason);
        log.setGateKey(gateName);
        log.setAt(LocalDateTime.now());
        accessLogMapper.insert(log);
        return Map.of("allowed", false, "reason", reason);
    }

    public List<AccessLog> recentLogs(int limit) {
        return accessLogMapper.selectList(new LambdaQueryWrapper<AccessLog>()
                .orderByDesc(AccessLog::getId)
                .last("limit " + Math.max(1, Math.min(limit, 200))));
    }
}