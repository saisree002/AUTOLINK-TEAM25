package com.autolink.service;

import com.autolink.entity.Driver;
import com.autolink.entity.User;
import com.autolink.repository.DriverRepository;
import com.autolink.repository.RouteStopRepository;
import com.autolink.repository.TripRepository;
import com.autolink.repository.UserRepository;
import com.autolink.repository.WaitingRequestRepository;
import com.autolink.util.StatusConstants;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminService {

    private static final Logger log = LoggerFactory.getLogger(AdminService.class);

    private final DriverRepository driverRepository;
    private final UserRepository userRepository;
    private final WaitingRequestRepository waitingRequestRepository;
    private final TripRepository tripRepository;
    private final RouteStopRepository routeStopRepository;

    @Transactional(readOnly = true)
    public List<Driver> getAllDrivers() {
        return driverRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    @Transactional(readOnly = true)
    public List<User> getAllUsers() {
        return userRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    /**
     * Deletes a driver and everything that would otherwise block it via
     * foreign keys: their trip history is removed, and any waiting request
     * they'd boarded is detached (not deleted) so the passenger's ride
     * history and rating stay intact even though the driver record is gone.
     */
    @Transactional
    public void deleteDriver(Long driverId) {
        waitingRequestRepository.detachBoardedDriver(driverId);
        tripRepository.deleteByDriverId(driverId);
        routeStopRepository.deleteByDriverId(driverId);
        driverRepository.deleteById(driverId);
        log.warn("ADMIN ACTION: driver {} deleted", driverId);
    }

    /**
     * Deletes a user and their waiting requests (a request can't be
     * orphaned - user_id is a required foreign key).
     */
    @Transactional
    public void deleteUser(Long userId) {
        waitingRequestRepository.deleteByUserId(userId);
        userRepository.deleteById(userId);
        log.warn("ADMIN ACTION: user {} deleted", userId);
    }

    /**
     * Simple report: totals for dashboard cards.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getReportSummary() {
        long boardedCount = waitingRequestRepository.countByStatus(StatusConstants.BOARDED);
        long waitingCount = waitingRequestRepository.countByStatus(StatusConstants.WAITING);
        long activeDriversCount = driverRepository.findByRouteActiveTrueAndLastUpdatedAfter(
                java.time.LocalDateTime.now().minusMinutes(StatusConstants.DRIVER_STALE_THRESHOLD_MINUTES)).size();

        Map<String, Object> report = new HashMap<>();
        report.put("totalUsers", userRepository.count());
        report.put("totalDrivers", driverRepository.count());
        report.put("activeDrivers", activeDriversCount);
        report.put("totalWaitingRequests", waitingRequestRepository.count());
        report.put("totalBoarded", boardedCount);
        report.put("currentlyWaiting", waitingCount);

        return report;
    }
}
