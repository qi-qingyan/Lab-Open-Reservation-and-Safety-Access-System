package com.lab.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.common.Result;
import com.lab.dto.LoginRequest;
import com.lab.dto.LoginResponse;
import com.lab.dto.RegisterRequest;
import com.lab.entity.User;
import com.lab.mapper.UserMapper;
import com.lab.security.CurrentUser;
import com.lab.security.UserContext;
import com.lab.service.AuthService;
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

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest req) {
        return Result.ok(authService.login(req));
    }

    @PostMapping("/register")
    public Result<LoginResponse> register(@Valid @RequestBody RegisterRequest req) {
        return Result.ok(authService.register(req));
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