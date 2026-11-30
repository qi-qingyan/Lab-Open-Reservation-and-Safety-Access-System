package com.lab.controller;

import com.lab.common.Result;
import com.lab.dto.LoginRequest;
import com.lab.dto.LoginResponse;
import com.lab.dto.RegisterRequest;
import com.lab.entity.User;
import com.lab.mapper.UserMapper;
import com.lab.security.CurrentUser;
import com.lab.security.UserContext;
import com.lab.service.AuditService;
import com.lab.service.AuthService;
import com.lab.service.ChangePasswordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final UserMapper userMapper;
    private final ChangePasswordService changePasswordService;
    private final AuditService auditService;

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest req) {
        LoginResponse resp = authService.login(req);
        auditService.recordAs(req.getUsername(), "login", req.getUsername(), "登录成功");
        return Result.ok(resp);
    }

    @PostMapping("/register")
    public Result<LoginResponse> register(@Valid @RequestBody RegisterRequest req) {
        LoginResponse resp = authService.register(req);
        auditService.recordAs(req.getUsername(), "register", req.getUsername(), "注册账号");
        return Result.ok(resp);
    }

    /** 修改密码：需要提供原密码 */
    @PostMapping("/password")
    public Result<Void> changePassword(@RequestBody Map<String, String> body) {
        CurrentUser u = UserContext.require();
        changePasswordService.change(u.id(), body.get("oldPassword"), body.get("newPassword"));
        auditService.record("password_change", u.username(), "修改登录密码");
        return Result.ok();
    }

    @GetMapping("/me")
    public Result<Map<String, Object>> me() {
        CurrentUser u = UserContext.require();
        User user = userMapper.selectById(u.id());
        return Result.ok(Map.of(
                "id", user.getId(),
                "username", user.getUsername(),
                "realName", user.getRealName(),
                "role", user.getRole(),
                "dept", user.getDept() == null ? "" : user.getDept(),
                "creditScore", user.getCreditScore()));
    }
}
