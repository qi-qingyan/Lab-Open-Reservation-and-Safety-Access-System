package com.lab.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_fault_report")
public class FaultReport {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long labId;
    private Long equipmentId;
    private Long userId;
    private String description;
    /** OPEN / HANDLING / FIXED */
    private String status;
    private String handleNote;
    private LocalDateTime createdAt;
    private LocalDateTime handledAt;
}