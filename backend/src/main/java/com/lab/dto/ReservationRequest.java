package com.lab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ReservationRequest {
    @NotNull(message = "实验室不能为空")
    private Long labId;
    private Long equipmentId;
    @NotBlank(message = "日期不能为空")
    private String day;
    @NotBlank(message = "开始时间不能为空")
    private String startTime;
    @NotBlank(message = "结束时间不能为空")
    private String endTime;
    private String purpose;
}