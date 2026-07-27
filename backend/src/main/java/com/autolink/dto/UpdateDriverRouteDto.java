package com.autolink.dto;

import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Lets a driver switch their route from the dashboard (e.g. after picking
 * one from the Route Demand list) without going through the full login
 * form again. Same origin/via-stops/destination shape as
 * DriverLoginRequest, since it feeds the same route-rebuilding logic in
 * AuthService.
 */
@Data
public class UpdateDriverRouteDto {
    @NotBlank
    @Size(max = 255, message = "Starting point is too long")
    private String routeOrigin;

    @NotBlank
    @Size(max = 255, message = "Ending point is too long")
    private String routeDestination;

    @Size(max = 30, message = "Too many stops on one route")
    private List<@Size(max = 255, message = "A stop name is too long") String> viaStops;
}
