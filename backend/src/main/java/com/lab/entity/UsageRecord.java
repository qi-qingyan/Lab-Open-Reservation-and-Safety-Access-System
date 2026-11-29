package com.lab.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 使用登记：签到 / 签退 / 机时统计 */
@Data
@TableName("t_usage_record")
public class UsageRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reservationId;
    private Long userId;
    private Long labId;
    private LocalDateTime checkinAt;
    private LocalDateTime checkoutAt;
    private Integer minutes;
    private Integer overtime;
    /** OPEN / CLOSED */
    private String status;
}