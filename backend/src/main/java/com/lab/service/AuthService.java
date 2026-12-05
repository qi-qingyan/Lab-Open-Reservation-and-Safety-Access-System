package com.lab.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.common.BizException;
import com.lab.dto.LoginRequest;
import com.lab.dto.LoginResponse;
import com.lab.dto.RegisterRequest;
import com.lab.entity.User;
import com.lab.mapper.UserMapper;
import com.lab.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public LoginResponse login(LoginRequest req) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, req.getUsername()));
        if (user == null || !encoder.matches(req.getPassword(), user.getPassword())) {
            throw new BizException(401, "用户名或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BizException(403, "账号已被停用，请联系管理员");
        }
        if (user.getStatus() != null && user.getStatus() == 2) {
            throw new BizException(403, "账号正在等待管理员审核，请耐心等待或联系管理员");
        }
        String token = jwtUtil.create(user.getId(), user.getUsername(), user.getRole());
        return new LoginResponse(token, user.getId(), user.getUsername(), user.getRealName(),
                user.getRole(), user.getDept(), user.getCreditScore());
    }

    public LoginResponse register(RegisterRequest req) {
        Long exists = userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername, req.getUsername()));
        if (exists != null && exists > 0) {
            throw new BizException(409, "用户名已存在");
        }
        String role = req.getRole() == null ? "STUDENT" : req.getRole().toUpperCase();
        if (!role.equals("STUDENT") && !role.equals("TEACHER")) {
            throw new BizException(400, "只能注册学生或教师账号");
        }
        User user = new User();
        user.setUsername(req.getUsername());
        user.setPassword(encoder.encode(req.getPassword()));
        user.setRealName(req.getRealName());
        user.setRole(role);
        user.setDept(req.getDept());
        user.setCreditScore(100);
        // 教师注册需要管理员审核：status 2 = 待审核；学生注册直接可用
        boolean needApproval = "TEACHER".equals(role);
        user.setStatus(needApproval ? 2 : 1);
        user.setDeleted(0);
        user.setCreatedAt(LocalDateTime.now());
        userMapper.insert(user);
        if (needApproval) {
            return LoginResponse.pending(user.getId(), user.getUsername(), user.getRealName(), role);
        }
        String token = jwtUtil.create(user.getId(), user.getUsername(), user.getRole());
        return new LoginResponse(token, user.getId(), user.getUsername(), user.getRealName(),
                user.getRole(), user.getDept(), user.getCreditScore());
    }
}