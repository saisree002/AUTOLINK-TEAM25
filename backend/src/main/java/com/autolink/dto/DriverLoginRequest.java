package com.autolink.dto;

import lombok.Data;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

@Data
public class DriverLoginRequest {
    @NotBlank
    @Size(max = 100, message = "Name is too long")
    private String name;

    @NotBlank
    @Pattern(regexp = "^[6-9][0-9]{9}$", message = "Enter a valid 10-digit mobile number")
    private String phone;

    @NotBlank
    @Pattern(regexp = "^[A-Za-z0-9\\- ]{4,20}$", message = "Enter a valid vehicle number")
    private String vehicleNumber;

    @NotBlank
    @Size(max = 255, message = "Starting point is too long")
    private String routeOrigin;

    @NotBlank
    @Size(max = 255, message = "Ending point is too long")
    private String routeDestination;

    // Optional, ordered list of villages the route passes through between
    // routeOrigin and routeDestination (e.g. ["Village A", "Village B",
    // "Village C"] for Kadapa -> A -> B -> C -> Pulivendula). This is what
    // makes real village-level matching possible - without it, a route only
    // has two points and passengers boarding mid-route can't be matched by
    // name. Can be left empty for a simple two-point route.
    @Size(max = 30, message = "Too many stops on one route")
    private List<@Size(max = 255, message = "A stop name is too long") String> viaStops;

    @Size(max = 500, message = "Photo URL is too long")
    private String photoUrl;

    @Min(value = 1, message = "Total seats must be at least 1")
    @Max(value = 20, message = "Total seats seems unrealistic")
    private Integer totalSeats;
}
