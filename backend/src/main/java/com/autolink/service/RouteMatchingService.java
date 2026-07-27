package com.autolink.service;

import com.autolink.entity.Driver;
import com.autolink.entity.RouteStop;
import com.autolink.entity.WaitingRequest;
import com.autolink.repository.RouteStopRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * The single source of truth for "should this driver and this passenger be
 * shown to each other" - used identically by DriverService.getWaitingPassengers
 * and PassengerService.getNearbyAutos so both sides of the match always
 * agree (a driver never sees a passenger who can't also see that driver).
 *
 * Implements exactly the 6 rules from the spec:
 *  1. pickup village exists on the driver's route
 *  2. destination village exists on the driver's route
 *  3. pickup comes before destination in the driver's direction of travel
 *  4. the driver has not already passed the pickup village
 *  5. the driver has enough available seats
 *  6. the driver is currently active (route started)
 */
@Service
@RequiredArgsConstructor
public class RouteMatchingService {

    private final RouteStopRepository routeStopRepository;

    @Transactional(readOnly = true)
    public List<RouteStop> getOrderedStops(Long driverId) {
        return routeStopRepository.findByDriverIdOrderBySeqIndexAsc(driverId);
    }

    /**
     * Index (seqIndex) of a village on the given ordered stop list, or -1
     * if that village isn't on this route. Case/whitespace-insensitive so
     * "vemula", " Vemula ", "VEMULA" all resolve to the same stop.
     */
    public static int indexOfVillage(List<RouteStop> stops, String villageName) {
        if (stops == null || villageName == null) {
            return -1;
        }
        String normalized = normalize(villageName);
        if (normalized.isEmpty()) {
            return -1;
        }
        for (RouteStop stop : stops) {
            if (normalize(stop.getVillageName()).equals(normalized)) {
                return stop.getSeqIndex();
            }
        }
        return -1;
    }

    private static String normalize(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    /**
     * The full 6-rule eligibility check. `stops` must be this driver's
     * ordered route (pass in what getOrderedStops(driverId) returned - kept
     * as a parameter rather than re-querying so callers can batch this over
     * many requests/drivers without N+1 queries).
     */
    public static boolean isEligible(Driver driver, List<RouteStop> stops, WaitingRequest request) {
        if (driver == null || request == null) {
            return false;
        }

        // Rule 6: driver currently active
        if (!Boolean.TRUE.equals(driver.getRouteActive())) {
            return false;
        }

        // Rule 5: enough available seats
        Integer seats = driver.getAvailableSeats();
        if (seats == null || seats < request.getPassengerCount()) {
            return false;
        }

        if (stops == null || stops.size() < 2) {
            // A route needs at least 2 stops (origin + destination) to
            // carry anyone at all.
            return false;
        }

        // Rules 1 & 2: both pickup and destination must be actual stops on this route
        int pickupIndex = indexOfVillage(stops, request.getPickupLandmark());
        int destIndex = indexOfVillage(stops, request.getDestination());
        if (pickupIndex < 0 || destIndex < 0) {
            return false;
        }

        // Rule 3: pickup must come before destination in the driver's direction of travel
        if (pickupIndex >= destIndex) {
            return false;
        }

        // Rule 4: driver must not have already passed the pickup village
        int passedIndex = driver.getCurrentStopIndex() == null ? 0 : driver.getCurrentStopIndex();
        return pickupIndex >= passedIndex;
    }
}
