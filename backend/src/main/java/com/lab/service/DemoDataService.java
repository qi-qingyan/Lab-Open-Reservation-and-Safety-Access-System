package com.lab.service;

import com.lab.entity.Lab;
import com.lab.entity.Reservation;
import com.lab.entity.UsageRecord;
import com.lab.entity.User;
import com.lab.mapper.LabMapper;
import com.lab.mapper.ReservationMapper;
import com.lab.mapper.UsageRecordMapper;
import com.lab.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 演示数据生成：为答辩现场快速铺满「近 14 天趋势 / 各实验室预约量 / 机时统计」等图表。
 * 只写入预约与使用登记，不动用户与实验室配置。
 */
@Service
@RequiredArgsConstructor
public class DemoDataService {

    private final ReservationMapper reservationMapper;
    private final UsageRecordMapper usageMapper;
    private final LabMapper labMapper;
    private final UserMapper userMapper;

    private static final String[] PURPOSES = {
            "课程实验", "毕业设计调试", "学科竞赛训练", "课外创新项目", "网络配置练习", "算法验证"
    };
    private static final String[] SLOTS = {
            "08:00|10:00", "10:00|12:00", "14:00|16:00", "16:00|18:00", "19:00|21:00"
    };

    @Transactional
    public Map<String, Object> seed(int days) {
        List<Lab> labs = labMapper.selectList(null);
        List<User> users = userMapper.selectList(null).stream()
                .filter(u -> "STUDENT".equals(u.getRole()))
                .toList();
        if (labs.isEmpty() || users.isEmpty()) {
            return Map.of("created", 0, "message", "缺少实验室或学生账号");
        }

        Random random = new Random(20261130L);
        int created = 0;
        int usageCount = 0;
        int missed = 0;
        int cancelled = 0;

        for (int d = days; d >= 0; d--) {
            LocalDate day = LocalDate.now().minusDays(d);
            int perDay = 2 + random.nextInt(3);      // 每天 2~4 条
            for (int i = 0; i < perDay; i++) {
                Lab lab = labs.get(random.nextInt(labs.size()));
                User user = users.get(random.nextInt(users.size()));
                String[] slot = SLOTS[random.nextInt(SLOTS.length)].split("\\|");

                Reservation r = new Reservation();
                r.setUserId(user.getId());
                r.setLabId(lab.getId());
                r.setReserveDate(day.toString());
                r.setStartTime(slot[0]);
                r.setEndTime(slot[1]);
                r.setPurpose(PURPOSES[random.nextInt(PURPOSES.length)]);
                r.setCreatedAt(day.atTime(8, 0));

                boolean isPast = day.isBefore(LocalDate.now());
                int dice = random.nextInt(100);
                if (isPast) {
                    if (dice < 70) {
                        r.setStatus("FINISHED");
                    } else if (dice < 90) {
                        r.setStatus("MISSED");
                        missed++;
                    } else {
                        r.setStatus("CANCELLED");
                        cancelled++;
                    }
                } else {
                    r.setStatus(dice < 80 ? "APPROVED" : "PENDING");
                }
                r.setApproverId(user.getId());
                r.setApprovedAt(day.atTime(7, 30));
                reservationMapper.insert(r);
                created++;

                if ("FINISHED".equals(r.getStatus())) {
                    LocalTime start = LocalTime.parse(r.getStartTime());
                    LocalDateTime checkin = day.atTime(start).plusMinutes(random.nextInt(10));
                    int minutes = 60 + random.nextInt(90);
                    UsageRecord u = new UsageRecord();
                    u.setReservationId(r.getId());
                    u.setUserId(user.getId());
                    u.setLabId(lab.getId());
                    u.setCheckinAt(checkin);
                    u.setCheckoutAt(checkin.plusMinutes(minutes));
                    u.setMinutes(minutes);
                    u.setOvertime(random.nextInt(100) < 15 ? 1 : 0);
                    u.setStatus("CLOSED");
                    usageMapper.insert(u);
                    usageCount++;
                }
            }
        }

        List<String> notes = new ArrayList<>();
        notes.add("预约 " + created + " 条");
        notes.add("使用记录 " + usageCount + " 条");
        notes.add("爽约 " + missed + " 条");
        notes.add("取消 " + cancelled + " 条");
        return Map.of("created", created, "usage", usageCount, "missed", missed,
                "cancelled", cancelled, "summary", String.join("，", notes));
    }
}
