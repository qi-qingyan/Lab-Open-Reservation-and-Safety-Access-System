package com.lab.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.common.BizException;
import com.lab.common.Result;
import com.lab.entity.User;
import com.lab.mapper.UserMapper;
import com.lab.service.AuditService;
import com.lab.service.UserScopeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 注册审核：教师自助注册后进入「待审核」（status=2），
 * 由管理员在用户管理里通过或驳回，通过后才能登录。
 */
@RestController
@RequestMapping("/api/admin/audit")
@RequiredArgsConstructor
public class RegisterAuditController {

    private final UserMapper userMapper;
    private final AuditService auditService;
    private final UserScopeService userScopeService;

    /** 待审核账号列表（管理员） */
    @GetMapping("/pending")
    public Result<List<User>> pending() {
        Permission.admin();
        List<User> list = userMapper.selectList(new LambdaQueryWrapper<User>()
                .eq(User::getStatus, 2)
                .orderByAsc(User::getCreatedAt));
        list.forEach(u -> u.setPassword(null));
        return Result.ok(list);
    }

    /** 待审核数量（管理员，用于角标） */
    @GetMapping("/pending/count")
    public Result<Map<String, Object>> pendingCount() {
        Permission.admin();
        Long n = userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getStatus, 2));
        return Result.ok(Map.of("count", n == null ? 0 : n));
    }

    /** 审核通过 */
    @PostMapping("/{id}/approve")
    public Result<Void> approve(@PathVariable Long id) {
        var op = Permission.admin();
        User u = require(id);
        if (u.getStatus() != null && u.getStatus() != 2) {
            throw new BizException(409, "该账号当前状态不是待审核");
        }
        u.setStatus(1);
        userMapper.updateById(u);
        auditService.record("register_approve", String.valueOf(id),
                "通过注册审核：" + u.getRealName() + "（" + u.getUsername() + "，" + u.getRole() + "）");
        return Result.ok();
    }

    /** 驳回（标记为停用，可再次审核通过） */
    @PostMapping("/{id}/reject")
    public Result<Void> reject(@PathVariable Long id) {
        var op = Permission.admin();
        User u = require(id);
        u.setStatus(0);
        userMapper.updateById(u);
        auditService.record("register_reject", String.valueOf(id),
                "驳回注册：" + u.getRealName() + "（" + u.getUsername() + "）");
        return Result.ok();
    }

    private User require(Long id) {
        User u = userMapper.selectById(id);
        if (u == null) {
            throw new BizException(404, "账号不存在");
        }
        return u;
    }
}
