package com.lab.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 登录 / 注册返回体；教师注册时为待审核状态（token 为空） */
@Data
@NoArgsConstructor
public class LoginResponse {
    private String token;
    private Long id;
    private String username;
    private String realName;
    private String role;
    private String dept;
    private Integer creditScore;

    /** 是否需要管理员审核（教师注册） */
    private Boolean needApproval;

    /** 提示信息 */
    private String message;

    public LoginResponse(String token, Long id, String username, String realName,
                         String role, String dept, Integer creditScore) {
        this.token = token;
        this.id = id;
        this.username = username;
        this.realName = realName;
        this.role = role;
        this.dept = dept;
        this.creditScore = creditScore;
    }

    public static LoginResponse pending(Long id, String username, String realName, String role) {
        LoginResponse r = new LoginResponse();
        r.id = id;
        r.username = username;
        r.realName = realName;
        r.role = role;
        r.needApproval = true;
        r.message = "注册成功，教师账号需要管理员审核后才能登录";
        return r;
    }
}
