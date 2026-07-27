package com.autolink.dto;

import lombok.Data;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Data
public class WaitingRequestDto {
    @NotNull
    private Long userId;

    @NotBlank
    @Size(max = 255, message = "Pickup landmark is too long")
    private String pickupLandmark;

    // Optional - matching now happens by exact village name against the
    // driver's ordered stop list (RouteMatchingService), so passengers don't
    // need to specify a route at all. If left blank, a label is
    // auto-generated for display from pickupLandmark + destination.
    @Size(max = 255)
    private String routeName;

    @DecimalMin(value = "-90.0") @DecimalMax(value = "90.0")
    private Double pickupLat;

    @DecimalMin(value = "-180.0") @DecimalMax(value = "180.0")
    private Double pickupLng;

    @NotBlank
    @Size(max = 255, message = "Destination is too long")
    private String destination;

    @NotNull
    @Min(value = 1, message = "At least 1 person must be waiting")
    @Max(value = 6, message = "Maximum 6 people per request")
    private Integer passengerCount;

    // Optional: set when booking on behalf of someone else (e.g. parents
    // without a smartphone). If omitted, the request is for the account holder.
    @Size(max = 100, message = "Rider name is too long")
    private String riderName;

    @Pattern(regexp = "^$|^[6-9][0-9]{9}$", message = "Enter a valid 10-digit mobile number")
    private String riderPhone;
}
