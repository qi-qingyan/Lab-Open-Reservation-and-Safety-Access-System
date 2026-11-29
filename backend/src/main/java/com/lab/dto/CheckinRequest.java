package com.lab.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CheckinRequest {
    @NotNull(message = "预约 ID 不能为空")
    private Long reservationId;
}