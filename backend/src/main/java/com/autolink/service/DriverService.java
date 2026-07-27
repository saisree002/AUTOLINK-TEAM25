package com.autolink.service;

import com.autolink.dto.NearbyPassengerResponse;
import com.autolink.dto.RatingDto;
import com.autolink.dto.RouteDemandResponse;
import com.autolink.entity.Driver;
import com.autolink.entity.RouteStop;
import com.autolink.entity.Trip;
import com.autolink.entity.User;
import com.autolink.entity.WaitingRequest;
import com.autolink.repository.DriverRepository;
import com.autolink.repository.RouteStopRepository;
import com.autolink.repository.TripRepository;
import com.autolink.repository.UserRepository;
import com.autolink.repository.WaitingRequestRepository;
import com.autolink.util.DistanceUtil;
import com.autolink.util.RouteProgressUtil;
import com.autolink.util.StatusConstants;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DriverService {

    private static final Logger log = LoggerFactory.getLogger(DriverService.class);

    private final DriverRepository driverRepository;
    private final WaitingRequestRepository waitingRequestRepository;
    private final TripRepository tripRepository;
    private final UserRepository userRepository;
    private final RouteStopRepository routeStopRepository;
    private final GeocodingService geocodingService;

    @Transactional
    public Driver startRoute(Long driverId) {
        Driver driver = getDriverOrThrow(driverId);
        driver.setRouteActive(true);
        // Fresh trip - progress starts back at the beginning of the route.
        driver.setCurrentStopIndex(0);

        // Resolve every stop on the route to coordinates (best-effort, only
        // for stops not already resolved) so live GPS progress and the
        // route-corridor distance/ETA display work. Matching itself (see
        // RouteMatchingService) works off village names/order and doesn't
        // require these to succeed - this is purely for the GPS-progress
        // and map/ETA layer on top.
        List<RouteStop> stops = routeStopRepository.findByDriverIdOrderBySeqIndexAsc(driverId);
        boolean anyGeocoded = false;
        for (RouteStop stop : stops) {
            if (stop.getLat() == null) {
                double[] coords = geocodingService.geocode(stop.getVillageName());
                if (coords != null) {
                    stop.setLat(coords[0]);
                    stop.setLng(coords[1]);
                    anyGeocoded = true;
                }
            }
        }
        if (anyGeocoded) {
            routeStopRepository.saveAll(stops);
        }
        if (!stops.isEmpty()) {
            driver.setOriginLat(stops.get(0).getLat());
            driver.setOriginLng(stops.get(0).getLng());
            driver.setDestLat(stops.get(stops.size() - 1).getLat());
            driver.setDestLng(stops.get(stops.size() - 1).getLng());
        }

        driverRepository.save(driver);

        Trip trip = new Trip();
        trip.setDriver(driver);
        trip.setStatus(StatusConstants.TRIP_ACTIVE);
        tripRepository.save(trip);

        log.info("Driver {} started route '{}' ({} stops, {} geocoded)",
                driverId, driver.getRouteName(), stops.size(),
                stops.stream().filter(s -> s.getLat() != null).count());
        return driver;
    }

    @Transactional
    public Driver endRoute(Long driverId) {
        Driver driver = getDriverOrThrow(driverId);
        driver.setRouteActive(false);
        driverRepository.save(driver);

        tripRepository.findTopByDriverIdAndStatusOrderByStartTimeDesc(driverId, StatusConstants.TRIP_ACTIVE)
                .ifPresent(trip -> {
                    trip.setEndTime(LocalDateTime.now());
                    trip.setStatus(StatusConstants.TRIP_COMPLETED);
                    tripRepository.save(trip);
                });

        // Route is over - anyone still BOARDED under this driver is now
        // done, whether or not they individually marked "reached destination".
        waitingRequestRepository.completeAllBoardedForDriver(driverId);

        log.info("Driver {} ended route", driverId);
        return driver;
    }

    @Transactional(readOnly = true)
    public Driver getDriver(Long driverId) {
        return getDriverOrThrow(driverId);
    }

    /**
     * Updates the driver's live GPS position, and advances their route
     * progress (currentStopIndex) accordingly. This progress value is what
     * matching rule 4 ("driver hasn't already passed the pickup village")
     * is checked against - see RouteMatchingService.isEligible.
     */
    @Transactional
    public Driver updateLocation(Long driverId, double lat, double lng) {
        Driver driver = getDriverOrThrow(driverId);
        driver.setCurrentLat(lat);
        driver.setCurrentLng(lng);

        if (Boolean.TRUE.equals(driver.getRouteActive())) {
            List<RouteStop> stops = routeStopRepository.findByDriverIdOrderBySeqIndexAsc(driverId);
            int previousIndex = driver.getCurrentStopIndex() == null ? 0 : driver.getCurrentStopIndex();
            int updatedIndex = RouteProgressUtil.computePassedStopIndex(stops, lat, lng, previousIndex);
            if (updatedIndex != previousIndex) {
                driver.setCurrentStopIndex(updatedIndex);
                log.debug("Driver {} route progress advanced: stop index {} -> {}", driverId, previousIndex, updatedIndex);
            }
        }

        return driverRepository.save(driver);
    }

    public Driver updateSeats(Long driverId, int availableSeats) {
        Driver driver = getDriverOrThrow(driverId);
        if (availableSeats > driver.getTotalSeats()) {
            throw new IllegalArgumentException("Available seats cannot exceed total seats");
        }
        driver.setAvailableSeats(availableSeats);
        Driver saved = driverRepository.save(driver);
        log.debug("Driver {} seats updated to {}/{}", driverId, availableSeats, driver.getTotalSeats());
        return saved;
    }

    /**
     * Shows every currently WAITING passenger request whose trip is a
     * genuine sub-trip of this driver's route right now: pickup and drop
     * are both stops on the route, in the right order, the driver hasn't
     * already passed the pickup village, and there's room for them. See
     * RouteMatchingService for the full rule set (shared with the
     * passenger-side nearby-autos query, so both sides always agree).
     * Sorted by distance from the driver's current location, closest first.
     */
    @Transactional(readOnly = true)
    public List<NearbyPassengerResponse> getWaitingPassengers(Long driverId) {
        Driver driver = getDriverOrThrow(driverId);
        if (driver.getRouteName() == null) {
            throw new IllegalStateException("Driver route is not set");
        }

        List<RouteStop> stops = routeStopRepository.findByDriverIdOrderBySeqIndexAsc(driverId);
        List<WaitingRequest> waitingList = waitingRequestRepository.findByStatus(StatusConstants.WAITING);

        return waitingList.stream()
                .filter(r -> RouteMatchingService.isEligible(driver, stops, r))
                .map(r -> {
                    double distance = (driver.getCurrentLat() != null && driver.getCurrentLng() != null
                            && r.getPickupLat() != null && r.getPickupLng() != null)
                            ? DistanceUtil.calculateDistanceKm(
                                    driver.getCurrentLat(), driver.getCurrentLng(),
                                    r.getPickupLat(), r.getPickupLng())
                            : -1;
                    return new NearbyPassengerResponse(
                            r.getId(), r.getDisplayRiderName(), r.getDisplayRiderPhone(),
                            r.getPickupLandmark(), r.getPickupLat(), r.getPickupLng(),
                            r.getDestination(), r.getRouteName(),
                            r.getPassengerCount(),
                            distance >= 0 ? Math.round(distance * 100) / 100.0 : -1
                    );
                })
                .sorted(Comparator.comparingDouble(NearbyPassengerResponse::getDistanceKm))
                .collect(Collectors.toList());
    }

    /**
     * Passengers this driver has recently picked up (status BOARDED), most
     * recent first - used so the driver can rate/give feedback on them.
     * Capped at 20 to avoid an ever-growing response.
     */
    @Transactional(readOnly = true)
    public List<WaitingRequest> getRecentBoardings(Long driverId) {
        return waitingRequestRepository
                .findByBoardedDriverIdAndStatusOrderByBoardedAtDesc(driverId, StatusConstants.COMPLETED)
                .stream()
                .limit(20)
                .collect(Collectors.toList());
    }

    /**
     * Driver rates a passenger after their ride is COMPLETED. Can only be
     * done once per ride, and only by the driver who actually picked them up.
     */
    @Transactional
    public WaitingRequest ratePassenger(Long requestId, Long driverId, RatingDto dto) {
        WaitingRequest request = waitingRequestRepository.findById(requestId)
                .orElseThrow(() -> new NoSuchElementException("Waiting request not found"));

        if (request.getBoardedDriver() == null || !request.getBoardedDriver().getId().equals(driverId)) {
            throw new IllegalStateException("This ride does not belong to this driver");
        }
        if (!StatusConstants.COMPLETED.equals(request.getStatus())) {
            throw new IllegalStateException("You can only rate a passenger after the ride has finished");
        }
        if (request.getPassengerRating() != null) {
            throw new IllegalStateException("You've already rated this passenger for this ride");
        }

        request.setPassengerRating(dto.getRating());
        request.setPassengerFeedback(dto.getFeedback());
        WaitingRequest saved = waitingRequestRepository.save(request);

        User passenger = request.getUser();
        passenger.setRatingSum(passenger.getRatingSum() + dto.getRating());
        passenger.setRatingCount(passenger.getRatingCount() + 1);
        userRepository.save(passenger);

        log.info("Request {} - driver {} rated passenger {}: {}/5", requestId, driverId, passenger.getId(), dto.getRating());
        return saved;
    }

    /**
     * Smart Route Recommendation: groups all currently active (WAITING)
     * passenger requests by pickupLandmark -> destination, so a free driver
     * can see which route currently has the most demand before choosing
     * where to go. Grouping is case/whitespace-insensitive (so "Vemula"
     * and " vemula " count together) but displays the first-seen casing.
     * Read-only, no booking/matching state is touched - purely informational.
     */
    @Transactional(readOnly = true)
    public List<RouteDemandResponse> getRouteDemand() {
        List<WaitingRequestRepository.RouteDemandRow> waitingList =
                waitingRequestRepository.findPickupDestinationPairsByStatus(StatusConstants.WAITING);

        // key: normalized "pickup|destination" -> [display pickup, display destination, count]
        Map<String, Object[]> counts = new LinkedHashMap<>();
        for (WaitingRequestRepository.RouteDemandRow r : waitingList) {
            if (r.getPickupLandmark() == null || r.getDestination() == null) {
                continue;
            }
            String pickup = r.getPickupLandmark().trim();
            String destination = r.getDestination().trim();
            String key = pickup.toLowerCase() + "|" + destination.toLowerCase();
            Object[] entry = counts.get(key);
            if (entry == null) {
                counts.put(key, new Object[]{pickup, destination, 1});
            } else {
                entry[2] = (int) entry[2] + 1;
            }
        }

        return counts.values().stream()
                .map(e -> {
                    int count = (int) e[2];
                    return new RouteDemandResponse((String) e[0], (String) e[1], count, demandLevel(count));
                })
                .sorted(Comparator.comparingInt(RouteDemandResponse::getWaitingCount).reversed())
                .collect(Collectors.toList());
    }

    private String demandLevel(int waitingCount) {
        if (waitingCount >= StatusConstants.DEMAND_HIGH_THRESHOLD) return "High";
        if (waitingCount >= StatusConstants.DEMAND_MEDIUM_THRESHOLD) return "Medium";
        return "Low";
    }

    private Driver getDriverOrThrow(Long driverId) {
        return driverRepository.findById(driverId)
                .orElseThrow(() -> new NoSuchElementException("Driver not found"));
    }
}
