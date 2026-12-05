package com.lab.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.common.BizException;
import com.lab.common.Result;
import com.lab.dto.UserSaveRequest;
import com.lab.entity.Reservation;
import com.lab.entity.User;
import com.lab.mapper.ReservationMapper;
import com.lab.mapper.UserMapper;
import com.lab.service.AuditService;
import com.lab.service.CreditService;
import com.lab.service.DemoDataService;
import com.lab.service.ImportService;
import com.lab.service.NoShowService;
import com.lab.service.UserRestoreService;
import com.lab.service.UserScopeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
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
    private final ReservationMapper reservationMapper;
    private final UserRestoreService userRestoreService;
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

    /** 回收站列表（管理员） */
    @GetMapping("/users/deleted")
    public Result<List<Map<String, Object>>> deletedUsers() {
        Permission.admin();
        return Result.ok(userRestoreService.listDeleted());
    }

    /** 从回收站恢复（管理员） */
    @PostMapping("/users/deleted/{id}/restore")
    public Result<Void> restoreDeleted(@PathVariable Long id) {
        Permission.admin();
        boolean ok = userRestoreService.restoreById(id);
        if (!ok) {
            throw new BizException(404, "账号不存在或未被删除");
        }
        auditService.record("user_restore", String.valueOf(id), "从回收站恢复账号");
        return Result.ok();
    }

    /** 恢复被删除的账号（管理员）：逻辑删除的账号无法直接重新创建，这里把它复活 */
    @PostMapping("/users/restore")
    public Result<Map<String, Object>> restoreUser(@RequestBody Map<String, String> body) {
        Permission.admin();
        Map<String, Object> r = userRestoreService.restore(
                body.get("username"), body.get("password"), body.get("realName"), body.get("dept"));
        auditService.record("user_restore", String.valueOf(r.get("username")),
                "恢复账号 " + r.get("username") + "（" + (Boolean.TRUE.equals(r.get("restored")) ? "取消删除" : "新建") + "）");
        return Result.ok(r);
    }

    /** 新增学生（教师：自动归入本班且只能是学生；管理员：可指定班级与角色） */
    @PostMapping("/users")
    public Result<Map<String, Object>> createUser(@Valid @RequestBody UserSaveRequest req) {
        var op = Permission.staff();
        String username = req.getUsername().trim();
        if (userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername, username)) > 0) {
            throw new BizException(409, "学号（用户名）已存在");
        }

        boolean admin = userScopeService.isAdmin(op);
        String role = admin ? normalizeRole(req.getRole()) : "STUDENT";
        String dept = admin ? req.getDept() : userScopeService.teacherDept(op);
        if (!admin && (dept == null || dept.isBlank())) {
            throw new BizException(400, "你的账号还没设置班级，请先让管理员设置后再添加学生");
        }

        User u = new User();
        u.setUsername(username);
        u.setPassword(encoder.encode(isBlank(req.getPassword()) ? DEFAULT_PASSWORD : req.getPassword().trim()));
        u.setRealName(req.getRealName().trim());
        u.setRole(role);
        u.setDept(isBlank(dept) ? null : dept.trim());
        u.setCreditScore(100);
        u.setStatus(1);
        u.setDeleted(0);
        u.setCreatedAt(java.time.LocalDateTime.now());
        userMapper.insert(u);

        auditService.record("user_create", String.valueOf(u.getId()),
                "新增 " + u.getRealName() + "（" + u.getUsername() + "，" + u.getRole() + "）");
        return Result.ok(Map.of("id", u.getId(), "username", u.getUsername(),
                "defaultPassword", DEFAULT_PASSWORD));
    }

    /** 编辑学生：学号（用户名）、姓名、班级（管理员可改），密码留空则不修改 */
    @PutMapping("/users/{id}")
    public Result<Void> updateUser(@PathVariable Long id, @Valid @RequestBody UserSaveRequest req) {
        var op = Permission.staff();
        User target = userMapper.selectById(id);
        userScopeService.assertCanManage(op, target);

        String username = req.getUsername().trim();
        if (!username.equals(target.getUsername())) {
            Long dup = userMapper.selectCount(new LambdaQueryWrapper<User>()
                    .eq(User::getUsername, username).ne(User::getId, id));
            if (dup != null && dup > 0) {
                throw new BizException(409, "学号（用户名）已被占用");
            }
        }
        String before = target.getRealName() + "（" + target.getUsername() + "）";
        target.setUsername(username);
        target.setRealName(req.getRealName().trim());

        boolean admin = userScopeService.isAdmin(op);
        if (admin) {
            if (!isBlank(req.getDept())) {
                target.setDept(req.getDept().trim());
            }
            if (!isBlank(req.getRole())) {
                target.setRole(normalizeRole(req.getRole()));
            }
        }
        if (!isBlank(req.getPassword())) {
            if (req.getPassword().trim().length() < 6) {
                throw new BizException(400, "密码至少 6 位");
            }
            target.setPassword(encoder.encode(req.getPassword().trim()));
        }
        userMapper.updateById(target);

        auditService.record("user_update", String.valueOf(id),
                before + " → " + target.getRealName() + "（" + target.getUsername() + "）");
        return Result.ok();
    }

    /** 删除学生（逻辑删除）。存在进行中的预约时禁止删除 */
    @DeleteMapping("/users/{id}")
    public Result<Void> deleteUser(@PathVariable Long id) {
        var op = Permission.staff();
        User target = userMapper.selectById(id);
        userScopeService.assertCanManage(op, target);

        if (target.getId().equals(op.id())) {
            throw new BizException(400, "不能删除自己的账号");
        }
        if ("ADMIN".equals(target.getRole()) || "DEPT".equals(target.getRole())) {
            throw new BizException(403, "管理员账号不允许删除");
        }
        Long active = reservationMapper.selectCount(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getUserId, id)
                .in(Reservation::getStatus, List.of("PENDING", "APPROVED")));
        if (active != null && active > 0) {
            throw new BizException(409, "该学生还有 " + active + " 条进行中的预约，请先取消后再删除");
        }

        userMapper.deleteById(id);
        auditService.record("user_delete", String.valueOf(id),
                "删除 " + target.getRealName() + "（" + target.getUsername() + "）");
        return Result.ok();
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

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private String normalizeRole(String role) {
        if (isBlank(role)) {
            return "STUDENT";
        }
        String r = role.trim().toUpperCase();
        if (!List.of("STUDENT", "TEACHER", "ADMIN", "DEPT").contains(r)) {
            throw new BizException(400, "角色不合法");
        }
        return r;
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
