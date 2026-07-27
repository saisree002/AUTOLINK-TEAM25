package com.autolink.service;

import com.autolink.entity.Driver;
import com.autolink.repository.DriverRepository;
import com.autolink.repository.TripRepository;
import com.autolink.repository.WaitingRequestRepository;
import com.autolink.util.StatusConstants;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Drivers are only supposed to be "active" while their app is genuinely
 * open and pushing GPS every ~7s. If a driver closes the tab, their phone
 * dies, or they lose signal without clicking "End Route", routeActive
 * stays true forever in the DB - meaning they'd keep showing up for
 * passengers, and passengers waiting near them would keep showing up for
 * a driver who is, in reality, gone.
 *
 * This job runs periodically and auto-ends the route for any driver whose
 * last GPS heartbeat is older than the stale threshold, closing out their
 * active trip too.
 */
@Component
@RequiredArgsConstructor
public class DriverStalenessCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(DriverStalenessCleanupJob.class);

    private final DriverRepository driverRepository;
    private final TripRepository tripRepository;
    private final WaitingRequestRepository waitingRequestRepository;

    @Scheduled(fixedRate = 60_000) // every 60 seconds
    @Transactional
    public void deactivateStaleDrivers() {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(StatusConstants.DRIVER_STALE_THRESHOLD_MINUTES);
        List<Driver> staleDrivers = driverRepository.findByRouteActiveTrueAndLastUpdatedBefore(cutoff);

        if (staleDrivers.isEmpty()) return;

        for (Driver driver : staleDrivers) {
            driver.setRouteActive(false);
            driverRepository.save(driver);

            tripRepository.findTopByDriverIdAndStatusOrderByStartTimeDesc(driver.getId(), StatusConstants.TRIP_ACTIVE)
                    .ifPresent(trip -> {
                        trip.setEndTime(LocalDateTime.now());
                        trip.setStatus(StatusConstants.TRIP_COMPLETED);
                        tripRepository.save(trip);
                    });

            waitingRequestRepository.completeAllBoardedForDriver(driver.getId());

            log.info("Auto-ended stale route for driver {} (no GPS heartbeat since before {})", driver.getId(), cutoff);
        }
    }
}
