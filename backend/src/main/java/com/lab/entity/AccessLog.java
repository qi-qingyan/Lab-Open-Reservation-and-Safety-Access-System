package com.lab.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 门禁刷卡记录（扫码核验） */
@Data
@TableName("t_access_log")
public class AccessLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String permitNo;
    private Long userId;
    private Long labId;
    private Long reservationId;
    /** ENTER / EXIT / DENY */
    private String action;
    /** 1 放行 0 拒绝 */
    private Integer allowed;
    private String reason;
    private String gateKey;
    private LocalDateTime at;
}