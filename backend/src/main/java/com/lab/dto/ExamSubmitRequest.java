package com.lab.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Map;

@Data
public class ExamSubmitRequest {
    @NotNull(message = "实验室不能为空")
    private Long labId;
    /** questionId -> 选项 key（A/B/C/D） */
    private Map<String, String> answers;
}