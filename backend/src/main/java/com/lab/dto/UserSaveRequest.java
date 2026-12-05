package com.lab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/** 新增 / 编辑单个用户（学生） */
@Data
public class UserSaveRequest {

    @NotBlank(message = "学号不能为空")
    @Pattern(regexp = "^[A-Za-z0-9_]{3,32}$", message = "学号需为 3~32 位字母、数字或下划线")
    private String username;

    @NotBlank(message = "姓名不能为空")
    private String realName;

    /** 院系班级；教师操作时会被强制改为自己所在班级 */
    private String dept;

    /** 仅管理员可指定角色，教师新增一律为学生 */
    private String role;

    /** 留空则不修改（新增时留空默认 123456） */
    private String password;
}
