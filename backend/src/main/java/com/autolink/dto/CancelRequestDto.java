package com.autolink.dto;

import lombok.Data;
import jakarta.validation.constraints.NotNull;

@Data
public class CancelRequestDto {
    @NotNull
    private Long userId;
}
