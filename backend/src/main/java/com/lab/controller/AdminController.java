package com.lab.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.common.BizException;
import com.lab.common.Result;
import com.lab.entity.User;
import com.lab.mapper.UserMapper;
import com.lab.service.AuditService;
import com.lab.service.CreditService;
import com.lab.service.DemoDataService;
import com.lab.service.ImportService;
import com.lab.service.UserScopeService;
import com.lab.service.NoShowService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    /** 重置后的默认密码 */
    private static final String DEFAULT_PASSWORD = "123456";

    private final UserMapper userMapper;
    private final CreditService creditService;
    private final NoShowService noShowService;
    private final AuditService auditService;
    private final DemoDataService demoDataService;
    private final ImportService importService;
    private final UserScopeService userScopeService;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    /** 用户列表：管理员看全部；教师只看本班学生 + 自己；支持按姓名/用户名/班级搜索 */
    @GetMapping("/users")
    public Result<Map<String, Object>> users(@RequestParam(required = false) String keyword) {
        var op = Permission.staff();
        List<User> list = userScopeService.visibleUsers(op, keyword);
        Map<String, Object> data = new java.util.LinkedHashMap<>();
        data.put("list", list);
        data.put("scope", userScopeService.isAdmin(op) ? "ALL" : "CLASS");
        data.put("scopeName", userScopeService.isAdmin(op) ? "全部用户" : "本班学生");
        data.put("teacherDept", userScopeService.teacherDept(op));
        return Result.ok(data);
    }

    @PostMapping("/users/{id}/status")
    public Result<Void> setStatus(@PathVariable Long id, @RequestBody Map<String, Integer> body) {
        var op = Permission.staff();
        User u = userMapper.selectById(id);
        userScopeService.assertCanManage(op, u);
        u.setStatus(body.getOrDefault("status", 1));
        userMapper.updateById(u);
        auditService.record("user_status", String.valueOf(id), "状态改为 " + u.getStatus());
        return Result.ok();
    }

    @PostMapping("/users/{id}/credit")
    public Result<Map<String, Object>> adjustCredit(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        var op = Permission.staff();
        userScopeService.assertCanManage(op, userMapper.selectById(id));
        int delta = Integer.parseInt(String.valueOf(body.getOrDefault("delta", 0)));
        String reason = String.valueOf(body.getOrDefault("reason", "管理员调整"));
        int score = creditService.change(id, delta, reason);
        auditService.record("credit_adjust", String.valueOf(id), "delta=" + delta + " reason=" + reason);
        return Result.ok(Map.of("creditScore", score));
    }

    /**
     * 重置他人密码为 123456。
     * 管理员可重置学生/教师；教师只能重置本班学生。
     */
    @PostMapping("/users/{id}/reset-password")
    public Result<Map<String, Object>> resetPassword(@PathVariable Long id) {
        var op = Permission.staff();
        User target = userMapper.selectById(id);
        userScopeService.assertCanManage(op, target);
        if ("ADMIN".equals(target.getRole()) || "DEPT".equals(target.getRole())) {
            throw new BizException(403, "管理员账号不支持被重置，请使用修改密码");
        }
        target.setPassword(encoder.encode(DEFAULT_PASSWORD));
        userMapper.updateById(target);
        auditService.record("password_reset", String.valueOf(id),
                "重置 " + target.getUsername() + " 的密码为默认值");
        return Result.ok(Map.of("username", target.getUsername(), "defaultPassword", DEFAULT_PASSWORD));
    }

    /**
     * 规划学生院系班级（教师/管理员）。
     * 教师只能改本班学生；管理员可改所有学生与教师账号。
     */
    @PostMapping("/users/{id}/dept")
    public Result<Void> updateDept(@PathVariable Long id, @RequestBody Map<String, String> body) {
        var operator = Permission.staff();
        User target = userMapper.selectById(id);
        userScopeService.assertCanManage(operator, target);
        String dept = body.getOrDefault("dept", "").trim();
        if (dept.length() > 60) {
            throw new BizException(400, "院系班级名称过长（最多 60 字）");
        }
        String before = target.getDept() == null ? "" : target.getDept();
        target.setDept(dept.isEmpty() ? null : dept);
        userMapper.updateById(target);
        auditService.record("dept_update", String.valueOf(id),
                "院系班级：" + before + " → " + dept + "（操作人 " + operator.username() + "）");
        return Result.ok();
    }

    /** 批量规划班级（教师/管理员）：把选中的学生统一设为同一院系班级 */
    @PostMapping("/users/dept-batch")
    public Result<Map<String, Object>> updateDeptBatch(@RequestBody Map<String, Object> body) {
        var operator = Permission.staff();
        String dept = String.valueOf(body.getOrDefault("dept", "")).trim();
        if (dept.isEmpty()) {
            throw new BizException(400, "院系班级不能为空");
        }
        Object rawIds = body.get("userIds");
        if (!(rawIds instanceof List<?> ids) || ids.isEmpty()) {
            throw new BizException(400, "请选择要设置的学生");
        }
        List<Long> updated = new ArrayList<>();
        for (Object o : ids) {
            Long uid;
            try {
                uid = Long.valueOf(String.valueOf(o));
            } catch (NumberFormatException e) {
                continue;
            }
            User target = userMapper.selectById(uid);
            if (target == null || "ADMIN".equals(target.getRole()) || "DEPT".equals(target.getRole())) {
                continue;
            }
            target.setDept(dept);
            userMapper.updateById(target);
            updated.add(uid);
        }
        auditService.record("dept_batch", dept, "批量设置 " + updated.size() + " 人的院系班级（操作人 " + operator.username() + "）");
        return Result.ok(Map.of("updated", updated.size(), "dept", dept));
    }

    /** 下载批量导入模板（教师/管理员） */
    @GetMapping("/users/import/template")
    public ResponseEntity<byte[]> importTemplate() {
        Permission.staff();
        byte[] data = importService.template();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''"
                        + java.net.URLEncoder.encode("学生导入模板.xlsx", java.nio.charset.StandardCharsets.UTF_8))
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(data);
    }

    /** 批量导入学生/教师账号（教师/管理员） */
    @PostMapping("/users/import")
    public Result<Map<String, Object>> importUsers(@RequestParam("file") MultipartFile file,
                                                   @RequestParam(required = false, defaultValue = "STUDENT") String defaultRole) {
        var operator = Permission.staff();
        Map<String, Object> result = importService.importUsers(file, defaultRole);
        auditService.record("user_import", String.valueOf(file.getOriginalFilename()),
                "导入账号：" + result.get("message") + "（操作人 " + operator.username() + "）");
        return Result.ok(result);
    }

    /** 一键生成演示数据（答辩现场铺满图表，仅管理员） */
    @PostMapping("/demo/seed")
    public Result<Map<String, Object>> seedDemo(@RequestBody(required = false) Map<String, Object> body) {
        Permission.admin();
        int days = 14;
        if (body != null && body.get("days") != null) {
            days = Math.max(1, Math.min(30, Integer.parseInt(String.valueOf(body.get("days")))));
        }
        Map<String, Object> result = demoDataService.seed(days);
        auditService.record("demo_seed", "batch", String.valueOf(result.get("summary")));
        return Result.ok(result);
    }

    /** 手动触发爽约判定（答辩演示用） */
    @PostMapping("/noshow/run")
    public Result<Map<String, Object>> runNoShow() {
        Permission.admin();
        var handled = noShowService.runOnce();
        auditService.record("noshow_run", "batch", "处理 " + handled.size() + " 条");
        return Result.ok(Map.of("handled", handled.size(), "detail", handled));
    }
}
