package com.autolink.controller;

import com.autolink.dto.*;
import com.autolink.entity.Driver;
import com.autolink.service.AuthService;
import com.autolink.service.DriverService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/driver")
@RequiredArgsConstructor
public class DriverController {

    private final DriverService driverService;
    private final AuthService authService;

    @PostMapping("/{driverId}/start-route")
    public ResponseEntity<ApiResponse> startRoute(@PathVariable Long driverId) {
        Driver driver = driverService.startRoute(driverId);
        return ResponseEntity.ok(new ApiResponse(true, "Route started", driver));
    }

    @PostMapping("/{driverId}/end-route")
    public ResponseEntity<ApiResponse> endRoute(@PathVariable Long driverId) {
        Driver driver = driverService.endRoute(driverId);
        return ResponseEntity.ok(new ApiResponse(true, "Route ended", driver));
    }

    @GetMapping("/{driverId}")
    public ResponseEntity<ApiResponse> getDriver(@PathVariable Long driverId) {
        Driver driver = driverService.getDriver(driverId);
        return ResponseEntity.ok(new ApiResponse(true, "Driver loaded", driver));
    }

    // Driver app calls this every 5-10 sec with live GPS coords
    @PutMapping("/{driverId}/location")
    public ResponseEntity<ApiResponse> updateLocation(
            @PathVariable Long driverId,
            @Valid @RequestBody LocationUpdateDto dto) {
        Driver driver = driverService.updateLocation(driverId, dto.getLat(), dto.getLng());
        return ResponseEntity.ok(new ApiResponse(true, "Location updated", driver));
    }

    @PutMapping("/{driverId}/seats")
    public ResponseEntity<ApiResponse> updateSeats(
            @PathVariable Long driverId,
            @Valid @RequestBody SeatUpdateDto dto) {
        Driver driver = driverService.updateSeats(driverId, dto.getAvailableSeats());
        return ResponseEntity.ok(new ApiResponse(true, "Seats updated", driver));
    }

    // Driver sees all currently waiting passengers, closest first
    @GetMapping("/{driverId}/waiting-passengers")
    public ResponseEntity<List<NearbyPassengerResponse>> getWaitingPassengers(@PathVariable Long driverId) {
        return ResponseEntity.ok(driverService.getWaitingPassengers(driverId));
    }

    // Recently boarded passengers this driver picked up - shown so the driver can rate them
    @GetMapping("/{driverId}/recent-boardings")
    public ResponseEntity<List<com.autolink.entity.WaitingRequest>> getRecentBoardings(@PathVariable Long driverId) {
        return ResponseEntity.ok(driverService.getRecentBoardings(driverId));
    }

    // Driver rates a passenger after a completed ride
    @PostMapping("/{driverId}/waiting-request/{requestId}/rate-passenger")
    public ResponseEntity<ApiResponse> ratePassenger(
            @PathVariable Long driverId,
            @PathVariable Long requestId,
            @Valid @RequestBody RatingDto dto) {
        driverService.ratePassenger(requestId, driverId, dto);
        return ResponseEntity.ok(new ApiResponse(true, "Thanks for your feedback!"));
    }

    // ===== Smart Route Recommendation =====

    // Passenger demand across every currently active pickup->destination
    // pair, highest demand first - lets a free driver pick the most useful
    // route before starting their trip. Read-only, doesn't touch any
    // booking/matching state.
    @GetMapping("/route-demand")
    public ResponseEntity<List<RouteDemandResponse>> getRouteDemand() {
        return ResponseEntity.ok(driverService.getRouteDemand());
    }

    // Driver picks a route from the demand list (or edits it manually) and
    // it becomes their active route - same effect as changing route at
    // login, without re-submitting the whole login form. Existing trip
    // start/end, GPS, matching, and seat flows are unchanged after this.
    @PutMapping("/{driverId}/route")
    public ResponseEntity<ApiResponse> updateRoute(
            @PathVariable Long driverId,
            @Valid @RequestBody UpdateDriverRouteDto dto) {
        Driver driver = authService.updateDriverRoute(driverId, dto.getRouteOrigin(), dto.getRouteDestination(), dto.getViaStops());
        return ResponseEntity.ok(new ApiResponse(true, "Route updated", driver));
    }
}
