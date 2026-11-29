package com.lab.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_user")
public class User {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String password;
    private String realName;
    /** STUDENT / TEACHER / ADMIN / DEPT */
    private String role;
    private String dept;
    private Integer creditScore;
    /** 1 正常 0 停用 */
    private Integer status;
    @TableLogic
    private Integer deleted;
    private LocalDateTime createdAt;
}