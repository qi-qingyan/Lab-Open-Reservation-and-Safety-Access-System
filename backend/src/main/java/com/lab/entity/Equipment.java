package com.lab.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("t_equipment")
public class Equipment {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long labId;
    private String name;
    private String model;
    private Integer totalQty;
    /** NORMAL / REPAIR / SCRAP */
    private String status;
}