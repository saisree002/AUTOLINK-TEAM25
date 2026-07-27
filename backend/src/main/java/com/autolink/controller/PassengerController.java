package com.autolink.controller;

import com.autolink.dto.*;
import com.autolink.entity.WaitingRequest;
import com.autolink.service.PassengerService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/passenger")
@RequiredArgsConstructor
@Validated
public class PassengerController {

    private final PassengerService passengerService;

    // Passenger shares that they are waiting (no booking, just a live signal)
    @PostMapping("/waiting-request")
    public ResponseEntity<ApiResponse> createWaitingRequest(@Valid @RequestBody WaitingRequestDto dto) {
        WaitingRequest request = passengerService.createWaitingRequest(dto);
        return ResponseEntity.ok(new ApiResponse(true, "Waiting request created", request));
    }

    // Drivers whose route genuinely matches this waiting request's pickup ->
    // destination villages, in order, with room and not yet past the
    // pickup village (poll every 5s from frontend). Matching is done against
    // the specific request (not raw lat/lng) so real route-based rules apply.
    @GetMapping("/nearby-autos")
    public ResponseEntity<List<NearbyAutoResponse>> getNearbyAutos(
            @RequestParam @NotNull Long requestId) {
        return ResponseEntity.ok(passengerService.getNearbyAutos(requestId));
    }

    // Route names currently in use by active (on-route) drivers - passengers
    // pick from this live list to avoid typo-mismatches with what a driver typed.
    @GetMapping("/routes")
    public ResponseEntity<List<String>> getActiveRoutes() {
        return ResponseEntity.ok(passengerService.getActiveRouteNames());
    }

    // Distinct village names on any currently active driver's route - used
    // to power pickup/destination autocomplete so what a passenger types
    // will actually line up with a stop on some driver's route.
    @GetMapping("/villages")
    public ResponseEntity<List<String>> getActiveVillages() {
        return ResponseEntity.ok(passengerService.getActiveVillageNames());
    }

    // Passenger presses "Boarded" after getting into a specific auto
    @PostMapping("/waiting-request/{requestId}/board")
    public ResponseEntity<ApiResponse> confirmBoarding(
            @PathVariable Long requestId,
            @Valid @RequestBody BoardRequestDto dto) {
        passengerService.confirmBoarding(requestId, dto.getDriverId());
        return ResponseEntity.ok(new ApiResponse(true, "Boarding confirmed"));
    }

    @GetMapping("/history/{userId}")
    public ResponseEntity<List<WaitingRequest>> getHistory(@PathVariable Long userId) {
        return ResponseEntity.ok(passengerService.getUserRequestHistory(userId));
    }

    // Passenger cancels their own active waiting request
    @PostMapping("/waiting-request/{requestId}/cancel")
    public ResponseEntity<ApiResponse> cancelWaitingRequest(
            @PathVariable Long requestId,
            @Valid @RequestBody CancelRequestDto dto) {
        passengerService.cancelWaitingRequest(requestId, dto.getUserId());
        return ResponseEntity.ok(new ApiResponse(true, "Waiting request cancelled"));
    }

    // Passenger marks that they've reached their destination - this is what
    // actually ends the ride from their side and triggers the rating prompt.
    @PostMapping("/waiting-request/{requestId}/arrived")
    public ResponseEntity<ApiResponse> markArrived(
            @PathVariable Long requestId,
            @Valid @RequestBody CancelRequestDto dto) {
        passengerService.markArrived(requestId, dto.getUserId());
        return ResponseEntity.ok(new ApiResponse(true, "Marked as arrived"));
    }

    // Is there a completed-but-unrated ride waiting for this passenger to
    // rate? Backend-authoritative check (not a localStorage flag), called
    // on app load so the rating prompt survives device switches / browser
    // data being cleared.
    @GetMapping("/{userId}/pending-rating")
    public ResponseEntity<WaitingRequest> getPendingRating(@PathVariable Long userId) {
        WaitingRequest pending = passengerService.getPendingRating(userId);
        return pending != null ? ResponseEntity.ok(pending) : ResponseEntity.noContent().build();
    }

    // Passenger rates the driver after their ride is completed
    @PostMapping("/waiting-request/{requestId}/rate-driver")
    public ResponseEntity<ApiResponse> rateDriver(
            @PathVariable Long requestId,
            @Valid @RequestBody RatingDto dto) {
        passengerService.rateDriver(requestId, dto.getRaterId(), dto);
        return ResponseEntity.ok(new ApiResponse(true, "Thanks for your feedback!"));
    }
}
