package com.autolink.service;

import com.autolink.dto.NearbyAutoResponse;
import com.autolink.dto.RatingDto;
import com.autolink.dto.TrackingResponse;
import com.autolink.dto.WaitingRequestDto;
import com.autolink.entity.Driver;
import com.autolink.entity.RouteStop;
import com.autolink.entity.User;
import com.autolink.entity.WaitingRequest;
import com.autolink.repository.DriverRepository;
import com.autolink.repository.RouteStopRepository;
import com.autolink.repository.UserRepository;
import com.autolink.repository.WaitingRequestRepository;
import com.autolink.util.DistanceUtil;
import com.autolink.util.StatusConstants;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PassengerService {

    private static final Logger log = LoggerFactory.getLogger(PassengerService.class);

    private final WaitingRequestRepository waitingRequestRepository;
    private final UserRepository userRepository;
    private final DriverRepository driverRepository;
    private final RouteStopRepository routeStopRepository;
    private final GeocodingService geocodingService;

    /**
     * Route names currently in use by active drivers. Routes are free text
     * typed by drivers (not a fixed list), so this is how passengers get a
     * pickable list instead of typing a route name that has to match exactly.
     */
    @Transactional(readOnly = true)
    public List<String> getActiveRouteNames() {
        return driverRepository.findDistinctActiveRouteNames(
                LocalDateTime.now().minusMinutes(StatusConstants.DRIVER_STALE_THRESHOLD_MINUTES));
    }

    /**
     * Distinct village/stop names currently reachable on any active
     * driver's route - powers the pickup/destination autocomplete on the
     * passenger form, so what a passenger picks will actually line up with
     * a village on some driver's route_stops list (exact-name matching is
     * what RouteMatchingService uses).
     */
    @Transactional(readOnly = true)
    public List<String> getActiveVillageNames() {
        return routeStopRepository.findDistinctActiveVillageNames(
                LocalDateTime.now().minusMinutes(StatusConstants.DRIVER_STALE_THRESHOLD_MINUTES));
    }

    /**
     * Passenger creates a "waiting" request instead of booking.
     * This becomes visible to all matching drivers immediately (see
     * RouteMatchingService for the matching rules).
     */
    public WaitingRequest createWaitingRequest(WaitingRequestDto dto) {
        User user = userRepository.findById(dto.getUserId())
                .orElseThrow(() -> new NoSuchElementException("User not found"));

        WaitingRequest request = new WaitingRequest();
        request.setUser(user);
        String routeLabel = (dto.getRouteName() != null && !dto.getRouteName().isBlank())
                ? dto.getRouteName().trim()
                : dto.getPickupLandmark().trim() + " to " + dto.getDestination().trim();
        request.setRouteName(routeLabel);
        request.setPickupLandmark(dto.getPickupLandmark().trim());

        // Geocode the landmark name itself (best-effort) purely for
        // display/distance/ETA purposes - actual route matching is done by
        // exact village name against each driver's ordered stop list
        // (RouteMatchingService), not by these coordinates.
        double[] landmarkCoords = geocodingService.geocode(dto.getPickupLandmark().trim());
        if (landmarkCoords != null) {
            request.setPickupLat(landmarkCoords[0]);
            request.setPickupLng(landmarkCoords[1]);
        } else {
            request.setPickupLat(dto.getPickupLat());
            request.setPickupLng(dto.getPickupLng());
        }
        request.setDestination(dto.getDestination().trim());

        double[] destCoords = geocodingService.geocode(dto.getDestination().trim());
        if (destCoords != null) {
            request.setDestLat(destCoords[0]);
            request.setDestLng(destCoords[1]);
        }
        request.setPassengerCount(dto.getPassengerCount());
        if (dto.getRiderName() != null && !dto.getRiderName().isBlank()) {
            request.setRiderName(dto.getRiderName().trim());
        }
        if (dto.getRiderPhone() != null && !dto.getRiderPhone().isBlank()) {
            request.setRiderPhone(dto.getRiderPhone().trim());
        }
        request.setStatus(StatusConstants.WAITING);

        WaitingRequest saved = waitingRequestRepository.save(request);
        log.info("Waiting request {} created by user {} (pickup geocoded: {}, drop geocoded: {})",
                saved.getId(), user.getId(), landmarkCoords != null, destCoords != null);
        return saved;
    }

    /**
     * Finds active, seated drivers whose route is a genuine match for this
     * passenger's specific waiting request: the pickup and destination
     * villages the passenger typed must both be stops on the driver's
     * route, in the right order, the driver must not have already passed
     * the pickup village, and they need enough free seats. See
     * RouteMatchingService for the full rule set (shared identically with
     * the driver-side waiting-passengers query).
     */
    @Transactional(readOnly = true)
    public List<NearbyAutoResponse> getNearbyAutos(Long requestId) {
        WaitingRequest request = waitingRequestRepository.findById(requestId)
                .orElseThrow(() -> new NoSuchElementException("Waiting request not found"));

        List<Driver> activeDrivers = driverRepository.findByRouteActiveTrueAndLastUpdatedAfter(
                LocalDateTime.now().minusMinutes(StatusConstants.DRIVER_STALE_THRESHOLD_MINUTES));

        return activeDrivers.stream()
                .filter(d -> d.getAvailableSeats() != null && d.getAvailableSeats() > 0)
                .filter(d -> {
                    List<RouteStop> stops = routeStopRepository.findByDriverIdOrderBySeqIndexAsc(d.getId());
                    return RouteMatchingService.isEligible(d, stops, request);
                })
                .map(d -> {
                    double distance = (d.getCurrentLat() != null && d.getCurrentLng() != null
                            && request.getPickupLat() != null && request.getPickupLng() != null)
                            ? DistanceUtil.calculateDistanceKm(
                                    request.getPickupLat(), request.getPickupLng(),
                                    d.getCurrentLat(), d.getCurrentLng())
                            : -1;
                    int eta = distance >= 0 ? DistanceUtil.estimateEtaMinutes(distance) : -1;
                    return new NearbyAutoResponse(
                            d.getId(), d.getName(), d.getVehicleNumber(), d.getRouteName(), d.getPhotoUrl(),
                            d.getCurrentLat(), d.getCurrentLng(), d.getAvailableSeats(),
                            d.getTotalSeats(), distance >= 0 ? Math.round(distance * 100) / 100.0 : -1,
                            eta, d.getAverageRating()
                    );
                })
                .sorted(Comparator.comparingDouble(NearbyAutoResponse::getDistanceKm))
                .collect(Collectors.toList());
    }

    /**
     * Passenger confirms they boarded a specific auto.
     * Reduces that driver's available seat count and marks request BOARDED.
     */
    @Transactional
    public WaitingRequest confirmBoarding(Long requestId, Long driverId) {
        WaitingRequest request = waitingRequestRepository.findById(requestId)
                .orElseThrow(() -> new NoSuchElementException("Waiting request not found"));

        Driver driver = driverRepository.findById(driverId)
                .orElseThrow(() -> new NoSuchElementException("Driver not found"));

        if (driver.getAvailableSeats() == null || driver.getAvailableSeats() < request.getPassengerCount()) {
            throw new IllegalStateException("Not enough seats available in this auto");
        }

        driver.setAvailableSeats(driver.getAvailableSeats() - request.getPassengerCount());
        driverRepository.save(driver);

        request.setStatus(StatusConstants.BOARDED);
        request.setBoardedDriver(driver);
        request.setBoardedAt(LocalDateTime.now());

        WaitingRequest saved = waitingRequestRepository.save(request);
        log.info("Request {} boarded onto driver {} ({} seats)", requestId, driverId, request.getPassengerCount());
        return saved;
    }

    @Transactional(readOnly = true)
    public List<WaitingRequest> getUserRequestHistory(Long userId) {
        return waitingRequestRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    /**
     * Passenger cancels their own active waiting request. Only requests still
     * in WAITING status can be cancelled (a boarded/cancelled one can't be re-cancelled).
     */
    @Transactional
    public WaitingRequest cancelWaitingRequest(Long requestId, Long userId) {
        WaitingRequest request = waitingRequestRepository.findById(requestId)
                .orElseThrow(() -> new NoSuchElementException("Waiting request not found"));

        if (!request.getUser().getId().equals(userId)) {
            throw new IllegalStateException("This request does not belong to this user");
        }
        if (!StatusConstants.WAITING.equals(request.getStatus())) {
            throw new IllegalStateException("Only a request that is still waiting can be cancelled");
        }

        request.setStatus(StatusConstants.CANCELLED);
        WaitingRequest saved = waitingRequestRepository.save(request);
        log.info("Request {} cancelled by user {}", requestId, userId);
        return saved;
    }

    /**
     * Passenger marks that they've reached their destination - the ride is
     * genuinely over from their side. This is what actually triggers the
     * rating prompt (immediately, client-side, right after this call
     * succeeds) instead of asking for a rating the moment they board.
     */
    @Transactional
    public WaitingRequest markArrived(Long requestId, Long userId) {
        WaitingRequest request = waitingRequestRepository.findById(requestId)
                .orElseThrow(() -> new NoSuchElementException("Waiting request not found"));

        if (!request.getUser().getId().equals(userId)) {
            throw new IllegalStateException("This request does not belong to this user");
        }
        if (!StatusConstants.BOARDED.equals(request.getStatus())) {
            throw new IllegalStateException("Only a ride you're currently on can be marked as arrived");
        }

        request.setStatus(StatusConstants.COMPLETED);
        WaitingRequest saved = waitingRequestRepository.save(request);
        log.info("Request {} marked arrived by user {}", requestId, userId);
        return saved;
    }

    /**
     * The single most recent completed-but-unrated ride for this user, if
     * any - this is what decides whether to show a rating prompt. Backend-
     * authoritative (a DB query), not a client-side flag, so it survives
     * device switches and handles back-to-back rides correctly (each one
     * gets its own turn, none get silently skipped).
     */
    @Transactional(readOnly = true)
    public WaitingRequest getPendingRating(Long userId) {
        return waitingRequestRepository
                .findFirstByUserIdAndStatusAndDriverRatingIsNullOrderByBoardedAtDesc(userId, StatusConstants.COMPLETED)
                .orElse(null);
    }

    /**
     * Passenger rates the driver after their ride is COMPLETED. Can only be
     * done once per ride, and only by the passenger who made the request.
     */
    @Transactional
    public WaitingRequest rateDriver(Long requestId, Long userId, RatingDto dto) {
        WaitingRequest request = waitingRequestRepository.findById(requestId)
                .orElseThrow(() -> new NoSuchElementException("Waiting request not found"));

        if (!request.getUser().getId().equals(userId)) {
            throw new IllegalStateException("This request does not belong to this user");
        }
        if (!StatusConstants.COMPLETED.equals(request.getStatus()) || request.getBoardedDriver() == null) {
            throw new IllegalStateException("You can only rate a ride that has finished");
        }
        if (request.getDriverRating() != null) {
            throw new IllegalStateException("You've already rated this ride");
        }

        request.setDriverRating(dto.getRating());
        request.setDriverFeedback(dto.getFeedback());
        WaitingRequest saved = waitingRequestRepository.save(request);

        Driver driver = request.getBoardedDriver();
        driver.setRatingSum(driver.getRatingSum() + dto.getRating());
        driver.setRatingCount(driver.getRatingCount() + 1);
        driverRepository.save(driver);

        log.info("Request {} - passenger {} rated driver {}: {}/5", requestId, userId, driver.getId(), dto.getRating());
        return saved;
    }

    /**
     * Public tracking lookup for the "share my ride" link - deliberately
     * takes the random shareToken (not the DB id) so a family member's link
     * can't be used to enumerate other people's requests. No auth required;
     * this is meant to be openly shareable, like Ola/Uber's trip-share links.
     */
    @Transactional(readOnly = true)
    public TrackingResponse getTrackingByToken(String shareToken) {
        WaitingRequest request = waitingRequestRepository.findByShareToken(shareToken)
                .orElseThrow(() -> new NoSuchElementException("Tracking link not found or expired"));

        Driver driver = request.getBoardedDriver();
        return new TrackingResponse(
                request.getDisplayRiderName(),
                request.getStatus(),
                request.getPickupLandmark(),
                request.getDestination(),
                request.getRouteName(),
                driver != null ? driver.getName() : null,
                driver != null ? driver.getVehicleNumber() : null,
                driver != null ? driver.getPhotoUrl() : null,
                driver != null ? driver.getCurrentLat() : null,
                driver != null ? driver.getCurrentLng() : null
        );
    }
}
