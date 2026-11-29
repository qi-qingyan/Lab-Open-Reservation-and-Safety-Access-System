package com.lab.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 安全准入凭证：考试通过后签发，绑定实验室与有效期 */
@Data
@TableName("t_access_permit")
public class AccessPermit {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long labId;
    private String permitNo;
    /** VALID / EXPIRED / REVOKED */
    private String status;
    private LocalDateTime expireAt;
    private LocalDateTime createdAt;
}