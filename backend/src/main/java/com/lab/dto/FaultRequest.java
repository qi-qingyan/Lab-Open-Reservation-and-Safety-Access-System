package com.lab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class FaultRequest {
    @NotNull(message = "实验室不能为空")
    private Long labId;
    private Long equipmentId;
    @NotBlank(message = "故障描述不能为空")
    private String description;
}