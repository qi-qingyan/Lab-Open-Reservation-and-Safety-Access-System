package com.lab.service;

import com.lab.entity.AuditLog;
import com.lab.entity.Reservation;
import com.lab.entity.UsageRecord;
import com.lab.entity.User;
import com.lab.mapper.AuditLogMapper;
import com.lab.mapper.LabMapper;
import com.lab.mapper.ReservationMapper;
import com.lab.mapper.UsageRecordMapper;
import com.lab.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ExportService {

    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ReservationMapper reservationMapper;
    private final UsageRecordMapper usageMapper;
    private final UserMapper userMapper;
    private final LabMapper labMapper;
    private final AuditLogMapper auditLogMapper;

    private Workbook newWorkbook(String sheetName, String[] headers) {
        Workbook wb = new XSSFWorkbook();
        Sheet sheet = wb.createSheet(sheetName);
        CellStyle head = wb.createCellStyle();
        Font font = wb.createFont();
        font.setBold(true);
        head.setFont(font);
        Row row = sheet.createRow(0);
        for (int i = 0; i < headers.length; i++) {
            Cell c = row.createCell(i);
            c.setCellValue(headers[i]);
            c.setCellStyle(head);
            sheet.setColumnWidth(i, 20 * 256);
        }
        return wb;
    }

    private void put(Row row, int idx, Object v) {
        Cell c = row.createCell(idx);
        if (v == null) {
            c.setCellValue("");
        } else if (v instanceof Number n) {
            c.setCellValue(n.doubleValue());
        } else {
            c.setCellValue(String.valueOf(v));
        }
    }

    private byte[] toBytes(Workbook wb) throws Exception {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            wb.write(out);
            wb.close();
            return out.toByteArray();
        }
    }

    /** 预约记录 */
    public byte[] reservations() throws Exception {
        String[] headers = {"ID", "申请人", "实验室", "日期", "开始", "结束", "用途", "状态", "审批人", "创建时间"};
        Workbook wb = newWorkbook("预约记录", headers);
        Sheet sheet = wb.getSheetAt(0);
        Map<Long, String> users = userNames();
        Map<Long, String> labs = labNames();

        List<Reservation> list = reservationMapper.selectList(null);
        int r = 1;
        for (Reservation res : list) {
            Row row = sheet.createRow(r++);
            put(row, 0, res.getId());
            put(row, 1, users.getOrDefault(res.getUserId(), String.valueOf(res.getUserId())));
            put(row, 2, labs.getOrDefault(res.getLabId(), String.valueOf(res.getLabId())));
            put(row, 3, res.getReserveDate());
            put(row, 4, res.getStartTime());
            put(row, 5, res.getEndTime());
            put(row, 6, res.getPurpose());
            put(row, 7, statusCn(res.getStatus()));
            put(row, 8, res.getApproverId() == null ? "" : users.getOrDefault(res.getApproverId(), ""));
            put(row, 9, res.getCreatedAt() == null ? "" : res.getCreatedAt().format(DTF));
        }
        return toBytes(wb);
    }

    /** 使用登记（机时） */
    public byte[] usage() throws Exception {
        String[] headers = {"ID", "学生", "实验室", "签到时间", "签退时间", "机时(分钟)", "是否超时"};
        Workbook wb = newWorkbook("使用登记", headers);
        Sheet sheet = wb.getSheetAt(0);
        Map<Long, String> users = userNames();
        Map<Long, String> labs = labNames();

        List<UsageRecord> list = usageMapper.selectList(null);
        int r = 1;
        for (UsageRecord u : list) {
            Row row = sheet.createRow(r++);
            put(row, 0, u.getId());
            put(row, 1, users.getOrDefault(u.getUserId(), String.valueOf(u.getUserId())));
            put(row, 2, labs.getOrDefault(u.getLabId(), String.valueOf(u.getLabId())));
            put(row, 3, u.getCheckinAt() == null ? "" : u.getCheckinAt().format(DTF));
            put(row, 4, u.getCheckoutAt() == null ? "" : u.getCheckoutAt().format(DTF));
            put(row, 5, u.getMinutes());
            put(row, 6, u.getOvertime() != null && u.getOvertime() == 1 ? "是" : "否");
        }
        return toBytes(wb);
    }

    /** 用户（含信用分） */
    public byte[] users() throws Exception {
        String[] headers = {"ID", "用户名", "姓名", "角色", "院系/班级", "信用分", "状态", "注册时间"};
        Workbook wb = newWorkbook("用户", headers);
        Sheet sheet = wb.getSheetAt(0);
        int r = 1;
        for (User u : userMapper.selectList(null)) {
            Row row = sheet.createRow(r++);
            put(row, 0, u.getId());
            put(row, 1, u.getUsername());
            put(row, 2, u.getRealName());
            put(row, 3, roleCn(u.getRole()));
            put(row, 4, u.getDept());
            put(row, 5, u.getCreditScore());
            put(row, 6, u.getStatus() != null && u.getStatus() == 1 ? "正常" : "停用");
            put(row, 7, u.getCreatedAt() == null ? "" : u.getCreatedAt().format(DTF));
        }
        return toBytes(wb);
    }

    /** 审计日志 */
    public byte[] audit() throws Exception {
        String[] headers = {"ID", "操作人", "动作", "对象", "详情", "时间"};
        Workbook wb = newWorkbook("审计日志", headers);
        Sheet sheet = wb.getSheetAt(0);
        int r = 1;
        for (AuditLog a : auditLogMapper.selectList(null)) {
            Row row = sheet.createRow(r++);
            put(row, 0, a.getId());
            put(row, 1, a.getActor());
            put(row, 2, a.getAction());
            put(row, 3, a.getTarget());
            put(row, 4, a.getDetail());
            put(row, 5, a.getAt() == null ? "" : a.getAt().format(DTF));
        }
        return toBytes(wb);
    }

    private Map<Long, String> userNames() {
        Map<Long, String> m = new HashMap<>();
        for (User u : userMapper.selectList(null)) {
            m.put(u.getId(), u.getRealName() + "(" + u.getUsername() + ")");
        }
        return m;
    }

    private Map<Long, String> labNames() {
        Map<Long, String> m = new HashMap<>();
        labMapper.selectList(null).forEach(l -> m.put(l.getId(), l.getName()));
        return m;
    }

    private String statusCn(String s) {
        return switch (s == null ? "" : s) {
            case "PENDING" -> "待审批";
            case "APPROVED" -> "已通过";
            case "REJECTED" -> "已驳回";
            case "CANCELLED" -> "已取消";
            case "FINISHED" -> "已结束";
            case "MISSED" -> "爽约";
            default -> s;
        };
    }

    private String roleCn(String role) {
        return switch (role == null ? "" : role) {
            case "STUDENT" -> "学生";
            case "TEACHER" -> "教师";
            case "ADMIN" -> "管理员";
            case "DEPT" -> "院系管理员";
            default -> role;
        };
    }
}