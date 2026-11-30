package com.lab.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.common.BizException;
import com.lab.common.Result;
import com.lab.entity.User;
import com.lab.mapper.UserMapper;
import com.lab.service.AuditService;
import com.lab.service.CreditService;
import com.lab.service.NoShowService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserMapper userMapper;
    private final CreditService creditService;
    private final NoShowService noShowService;
    private final AuditService auditService;

    @GetMapping("/users")
    public Result<List<User>> users() {
        Permission.admin();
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
    /** 手动触发爽约判定（答辩演示用） */
    @PostMapping("/noshow/run")
    public Result<Map<String, Object>> runNoShow() {
        Permission.admin();
        var handled = noShowService.runOnce();
        auditService.record("noshow_run", "batch", "处理 " + handled.size() + " 条");
        return Result.ok(Map.of("handled", handled.size(), "detail", handled));
    }
}