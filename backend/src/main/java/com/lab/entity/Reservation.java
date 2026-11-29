package com.lab.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_reservation")
public class Reservation {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long labId;
    private Long equipmentId;
    private String reserveDate;
    private String startTime;
    private String endTime;
    private String purpose;
    /** PENDING / APPROVED / REJECTED / CANCELLED / FINISHED / MISSED */
    private String status;
    private Long approverId;
    private LocalDateTime approvedAt;
    private LocalDateTime createdAt;
}