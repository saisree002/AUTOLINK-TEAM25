package com.autolink.dto;

import lombok.Data;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;

@Data
public class SeatUpdateDto {
    @NotNull
    @Min(0)
    @Max(value = 20, message = "Seat count seems unrealistic")
    private Integer availableSeats;
}
