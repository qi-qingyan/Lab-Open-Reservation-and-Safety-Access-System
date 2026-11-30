package com.lab.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class StatsService {

    private final JdbcTemplate jdbc;

    public Map<String, Object> overview() {
        String today = LocalDate.now().toString();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("todayReservations", jdbc.queryForObject(
                "select count(*) from t_reservation where reserve_date = ?", Integer.class, today));
        m.put("pending", jdbc.queryForObject(
                "select count(*) from t_reservation where status = 'PENDING'", Integer.class));
        m.put("ongoing", jdbc.queryForObject(
                "select count(*) from t_usage_record where status = 'OPEN'", Integer.class));
        m.put("openFaults", jdbc.queryForObject(
                "select count(*) from t_fault_report where status <> 'FIXED'", Integer.class));
        m.put("labs", jdbc.queryForObject(
                "select count(*) from t_lab where active = 1", Integer.class));
        m.put("users", jdbc.queryForObject(
                "select count(*) from t_user where deleted = 0", Integer.class));
        m.put("totalHours", jdbc.queryForObject(
                "select coalesce(sum(minutes),0)/60 from t_usage_record where status = 'CLOSED'", Integer.class));
        return m;
    }

    /** 各实验室预约量 / 通过量 / 使用机时 */
    public List<Map<String, Object>> labUsage() {
        return jdbc.queryForList("""
                select l.name as name,
                       count(r.id) as total,
                       coalesce(sum(case when r.status = 'APPROVED' then 1 else 0 end), 0) as approved,
                       coalesce(sum(case when r.status = 'FINISHED' then 1 else 0 end), 0) as finished
                from t_lab l
                left join t_reservation r on r.lab_id = l.id
                where l.deleted = 0
                group by l.id, l.name
                order by total desc
                """);
    }

    /** 近 14 天预约趋势（别名避开 H2 的 DAY 关键字） */
    public List<Map<String, Object>> trend() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select reserve_date as rdate,
                       count(*) as total,
                       coalesce(sum(case when status = 'APPROVED' then 1 else 0 end), 0) as approved
                from t_reservation
                where reserve_date >= ?
                group by reserve_date
                order by reserve_date
                """, LocalDate.now().minusDays(13).toString());
        List<Map<String, Object>> out = new java.util.ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new java.util.LinkedHashMap<>();
            item.put("day", row.get("rdate"));
            item.put("total", row.get("total"));
            item.put("approved", row.get("approved"));
            out.add(item);
        }
        return out;
    }

    /** 近 6 个月机时（分钟）：在 Java 侧聚合，避免数据库方言差异 */
    public List<Map<String, Object>> monthlyHours() {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select checkin_at, minutes from t_usage_record where status = 'CLOSED'");
        java.util.TreeMap<String, Integer> byMonth = new java.util.TreeMap<>();
        for (Map<String, Object> row : rows) {
            Object at = row.get("checkin_at");
            if (at == null) {
                continue;
            }
            String month = at.toString().substring(0, 7);
            int mins = row.get("minutes") == null ? 0 : ((Number) row.get("minutes")).intValue();
            byMonth.merge(month, mins, Integer::sum);
        }
        List<Map<String, Object>> out = new java.util.ArrayList<>();
        byMonth.forEach((m, v) -> out.add(Map.of("month", m, "minutes", v)));
        return out;
    }
}