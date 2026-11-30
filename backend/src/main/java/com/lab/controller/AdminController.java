package com.lab.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.common.BizException;
import com.lab.common.Result;
import com.lab.entity.User;
import com.lab.mapper.UserMapper;
import com.lab.service.AuditService;
import com.lab.service.CreditService;
import com.lab.service.DemoDataService;
import com.lab.service.NoShowService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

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
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @GetMapping("/users")
    public Result<List<User>> users() {
        // 教师也需要看到学生列表以便规划班级，敏感操作仍然只允许管理员
        Permission.staff();
        List<User> list = userMapper.selectList(new LambdaQueryWrapper<User>().orderByAsc(User::getId));
        list.forEach(u -> u.setPassword(null));
        return Result.ok(list);
    }

    @PostMapping("/users/{id}/status")
    public Result<Void> setStatus(@PathVariable Long id, @RequestBody Map<String, Integer> body) {
        Permission.admin();
        User u = userMapper.selectById(id);
        if (u == null) {
            throw new BizException(404, "用户不存在");
        }
        u.setStatus(body.getOrDefault("status", 1));
        userMapper.updateById(u);
        auditService.record("user_status", String.valueOf(id), "状态改为 " + u.getStatus());
        return Result.ok();
    }

    @PostMapping("/users/{id}/credit")
    public Result<Map<String, Object>> adjustCredit(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Permission.admin();
        int delta = Integer.parseInt(String.valueOf(body.getOrDefault("delta", 0)));
        String reason = String.valueOf(body.getOrDefault("reason", "管理员调整"));
        int score = creditService.change(id, delta, reason);
        auditService.record("credit_adjust", String.valueOf(id), "delta=" + delta + " reason=" + reason);
        return Result.ok(Map.of("creditScore", score));
    }

    /**
     * 重置他人密码为 123456（仅管理员）。
     * 目标账号必须是学生/教师，管理员账号需走修改密码流程，避免互相改密。
     */
    @PostMapping("/users/{id}/reset-password")
    public Result<Map<String, Object>> resetPassword(@PathVariable Long id) {
        Permission.admin();
        User target = userMapper.selectById(id);
        if (target == null) {
            throw new BizException(404, "用户不存在");
        }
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
     * 只能改学生与教师的院系，管理员账号需管理员权限才可修改。
     */
    @PostMapping("/users/{id}/dept")
    public Result<Void> updateDept(@PathVariable Long id, @RequestBody Map<String, String> body) {
        var operator = Permission.staff();
        User target = userMapper.selectById(id);
        if (target == null) {
            throw new BizException(404, "用户不存在");
        }
        if ("ADMIN".equals(target.getRole()) || "DEPT".equals(target.getRole())) {
            // 只有管理员能调整管理员账号的院系
            Permission.admin();
        }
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
