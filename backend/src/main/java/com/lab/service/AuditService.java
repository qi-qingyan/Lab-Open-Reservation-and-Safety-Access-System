package com.lab.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.entity.AuditLog;
import com.lab.mapper.AuditLogMapper;
import com.lab.security.CurrentUser;
import com.lab.security.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogMapper auditLogMapper;

    /** 记录一条审计日志（自动带当前登录用户） */
    public void record(String action, String target, String detail) {
        CurrentUser u = UserContext.get();
        write(u == null ? null : u.id(), u == null ? "system" : u.username(), action, target, detail);
    }

    public void recordAs(String actor, String action, String target, String detail) {
        write(null, actor, action, target, detail);
    }

    private void write(Long userId, String actor, String action, String target, String detail) {
        try {
            AuditLog log = new AuditLog();
            log.setUserId(userId);
            log.setActor(actor == null ? "system" : actor);
            log.setAction(action);
            log.setTarget(target == null ? "" : target);
            log.setDetail(detail == null ? "" : detail);
            log.setAt(LocalDateTime.now());
            auditLogMapper.insert(log);
        } catch (Exception e) {
            // 审计失败不影响主流程
            log.warn("写审计日志失败: {}", action, e);
        }
    }

    public List<AuditLog> list(int limit, String action) {
        LambdaQueryWrapper<AuditLog> q = new LambdaQueryWrapper<AuditLog>()
                .orderByDesc(AuditLog::getId)
                .last("limit " + Math.max(1, Math.min(limit, 500)));
        if (action != null && !action.isBlank()) {
            q.eq(AuditLog::getAction, action);
        }
        return auditLogMapper.selectList(q);
    }
}