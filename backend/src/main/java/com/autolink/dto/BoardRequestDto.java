package com.autolink.dto;

import lombok.Data;
import jakarta.validation.constraints.NotNull;

@Data
public class BoardRequestDto {
    @NotNull
    private Long driverId;
}
