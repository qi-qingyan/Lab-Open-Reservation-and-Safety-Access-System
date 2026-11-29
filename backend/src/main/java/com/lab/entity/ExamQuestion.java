package com.lab.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("t_exam_question")
public class ExamQuestion {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String question;
    /** JSON 数组：[{"key":"A","text":"..."}] */
    private String options;
    /** 正确选项 key */
    private String answer;
    private Integer riskLevel;
}