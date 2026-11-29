package com.lab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequest {
    @NotBlank
    @Pattern(regexp = "^[A-Za-z0-9_]{3,32}$", message = "用户名需为 3~32 位字母、数字或下划线")
    private String username;
    @NotBlank
    @Size(min = 6, max = 32, message = "密码长度 6~32 位")
    private String password;
    @NotBlank(message = "姓名不能为空")
    private String realName;
    private String role = "STUDENT";
    private String dept;
}