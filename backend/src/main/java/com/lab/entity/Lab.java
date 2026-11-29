package com.lab.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("t_lab")
public class Lab {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String location;
    private Integer capacity;
    private String openFrom;
    private String openTo;
    /** 1 普通 2 中危 3 高危 */
    private Integer riskLevel;
    /** 预约前是否需要通过安全考试 */
    private Integer needExam;
    private Integer active;
    @TableLogic
    private Integer deleted;
}