package com.autolink.service;

import com.autolink.dto.DriverLoginRequest;
import com.autolink.dto.PhoneLoginRequest;
import com.autolink.entity.Driver;
import com.autolink.entity.RouteStop;
import com.autolink.entity.User;
import com.autolink.repository.DriverRepository;
import com.autolink.repository.RouteStopRepository;
import com.autolink.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final DriverRepository driverRepository;
    private final RouteStopRepository routeStopRepository;

    /**
     * Passenger login: if phone already exists, log them in (and refresh
     * their name to whatever was just typed - phone is the stable identity,
     * name is editable on every login so a shared/reused test phone doesn't
     * get stuck showing an old name).
     * If not, auto-register a new passenger (simple, no OTP verification wired yet).
     */
    public User passengerLogin(PhoneLoginRequest request) {
        return userRepository.findByPhone(request.getPhone())
                .map(existing -> {
                    if (request.getName() != null && !request.getName().isBlank()
                            && !request.getName().trim().equals(existing.getName())) {
                        existing.setName(request.getName().trim());
                        existing = userRepository.save(existing);
                        log.info("Passenger login: userId={} (name updated)", existing.getId());
                    } else {
                        log.info("Passenger login: userId={}", existing.getId());
                    }
                    return existing;
                })
                .orElseGet(() -> {
                    User newUser = new User();
                    newUser.setName(request.getName());
                    newUser.setPhone(request.getPhone());
                    User saved = userRepository.save(newUser);
                    log.info("New passenger registered: userId={}", saved.getId());
                    return saved;
                });
    }

    /**
     * Driver login: if phone already exists, log them in and refresh their
     * name/route/vehicle to what was just typed (drivers commonly switch
     * routes day to day - route is no longer restricted to a fixed list,
     * they can type any route freely, e.g. "Pulivendula to Kadapa").
     * If not, auto-register a new driver.
     *
     * Whenever the origin, destination, or via-stops actually change, the
     * driver's ordered route_stops list is rebuilt from scratch and their
     * live route progress (currentStopIndex) is reset to the start - this
     * is what real village-level matching (RouteMatchingService) is built
     * on top of.
     */
    @Transactional
    public Driver driverLogin(DriverLoginRequest request) {
        return driverRepository.findByPhone(request.getPhone())
                .map(existing -> {
                    boolean changed = false;
                    if (request.getName() != null && !request.getName().isBlank()
                            && !request.getName().trim().equals(existing.getName())) {
                        existing.setName(request.getName().trim());
                        changed = true;
                    }
                    if (request.getVehicleNumber() != null && !request.getVehicleNumber().isBlank()
                            && !request.getVehicleNumber().trim().equals(existing.getVehicleNumber())) {
                        existing.setVehicleNumber(request.getVehicleNumber().trim());
                        changed = true;
                    }

                    List<String> newStopNames = buildStopNames(request.getRouteOrigin(), request.getViaStops(), request.getRouteDestination());
                    List<String> currentStopNames = routeStopRepository.findByDriverIdOrderBySeqIndexAsc(existing.getId())
                            .stream().map(RouteStop::getVillageName).toList();

                    if (!stopListsEqual(newStopNames, currentStopNames) && newStopNames.size() >= 2) {
                        existing.setRouteOrigin(newStopNames.get(0));
                        existing.setRouteDestination(newStopNames.get(newStopNames.size() - 1));
                        existing.setRouteName(String.join(" \u2192 ", newStopNames));
                        // Route path changed - old geocoded coordinates and
                        // live progress no longer apply. Coordinates get
                        // re-resolved next time the driver starts their
                        // route; progress restarts from the beginning.
                        existing.setOriginLat(null);
                        existing.setOriginLng(null);
                        existing.setDestLat(null);
                        existing.setDestLng(null);
                        existing.setCurrentStopIndex(0);
                        changed = true;
                        rebuildRouteStops(existing, newStopNames);
                    }

                    if (changed) {
                        existing = driverRepository.save(existing);
                    }
                    log.info("Driver login: driverId={}, route={}", existing.getId(), existing.getRouteName());
                    return existing;
                })
                .orElseGet(() -> {
                    Driver newDriver = new Driver();
                    newDriver.setName(request.getName());
                    newDriver.setPhone(request.getPhone());
                    newDriver.setVehicleNumber(request.getVehicleNumber());

                    List<String> stopNames = buildStopNames(request.getRouteOrigin(), request.getViaStops(), request.getRouteDestination());
                    newDriver.setRouteOrigin(stopNames.get(0));
                    newDriver.setRouteDestination(stopNames.get(stopNames.size() - 1));
                    newDriver.setRouteName(String.join(" \u2192 ", stopNames));
                    newDriver.setCurrentStopIndex(0);

                    newDriver.setPhotoUrl(request.getPhotoUrl());
                    int seats = request.getTotalSeats() != null ? request.getTotalSeats() : 4;
                    newDriver.setTotalSeats(seats);
                    newDriver.setAvailableSeats(seats);
                    Driver saved = driverRepository.save(newDriver);

                    rebuildRouteStops(saved, stopNames);

                    log.info("New driver registered: driverId={}, route={}", saved.getId(), saved.getRouteName());
                    return saved;
                });
    }

    /**
     * Updates an existing driver's route (origin/via-stops/destination)
     * without going through the login form again - used by the Smart Route
     * Recommendation feature when a driver picks a route from the demand
     * list on their dashboard. Reuses exactly the same stop-rebuilding
     * logic driverLogin() uses when a returning driver's route changes, so
     * route-based matching (RouteMatchingService) behaves identically
     * either way.
     */
    @Transactional
    public Driver updateDriverRoute(Long driverId, String routeOrigin, String routeDestination, List<String> viaStops) {
        Driver driver = driverRepository.findById(driverId)
                .orElseThrow(() -> new NoSuchElementException("Driver not found"));

        List<String> newStopNames = buildStopNames(routeOrigin, viaStops, routeDestination);
        if (newStopNames.size() < 2) {
            throw new IllegalArgumentException("A route needs at least an origin and a destination");
        }
        List<String> currentStopNames = routeStopRepository.findByDriverIdOrderBySeqIndexAsc(driver.getId())
                .stream().map(RouteStop::getVillageName).toList();

        if (!stopListsEqual(newStopNames, currentStopNames)) {
            driver.setRouteOrigin(newStopNames.get(0));
            driver.setRouteDestination(newStopNames.get(newStopNames.size() - 1));
            driver.setRouteName(String.join(" \u2192 ", newStopNames));
            driver.setOriginLat(null);
            driver.setOriginLng(null);
            driver.setDestLat(null);
            driver.setDestLng(null);
            driver.setCurrentStopIndex(0);
            rebuildRouteStops(driver, newStopNames);
            driver = driverRepository.save(driver);
            log.info("Driver {} switched route to '{}'", driver.getId(), driver.getRouteName());
        }
        return driver;
    }

    /**
     * Builds the driver's ordered village list: origin, then each non-blank
     * via-stop (trimmed, in the order the driver entered them), then
     * destination. Consecutive duplicate names (e.g. someone typing the
     * origin again as the first via-stop) are collapsed so the same village
     * doesn't appear twice in a row with an ambiguous index.
     */
    private List<String> buildStopNames(String origin, List<String> viaStops, String destination) {
        List<String> names = new ArrayList<>();
        addIfNewStop(names, origin);
        if (viaStops != null) {
            for (String via : viaStops) {
                addIfNewStop(names, via);
            }
        }
        addIfNewStop(names, destination);
        return names;
    }

    private void addIfNewStop(List<String> names, String candidate) {
        if (candidate == null || candidate.isBlank()) {
            return;
        }
        String trimmed = candidate.trim();
        if (!names.isEmpty() && names.get(names.size() - 1).equalsIgnoreCase(trimmed)) {
            return; // skip immediate duplicate (e.g. via-stop repeating the origin)
        }
        names.add(trimmed);
    }

    private boolean stopListsEqual(List<String> a, List<String> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!normalize(a.get(i)).equals(normalize(b.get(i)))) {
                return false;
            }
        }
        return true;
    }

    private String normalize(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private void rebuildRouteStops(Driver driver, List<String> stopNames) {
        routeStopRepository.deleteByDriverId(driver.getId());
        List<RouteStop> stops = new ArrayList<>();
        for (int i = 0; i < stopNames.size(); i++) {
            RouteStop stop = new RouteStop();
            stop.setDriver(driver);
            stop.setSeqIndex(i);
            stop.setVillageName(stopNames.get(i));
            stops.add(stop);
        }
        routeStopRepository.saveAll(stops);
    }
}
