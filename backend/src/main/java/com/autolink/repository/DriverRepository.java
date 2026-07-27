package com.autolink.repository;

import com.autolink.entity.Driver;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface DriverRepository extends JpaRepository<Driver, Long> {
    Optional<Driver> findByPhone(String phone);
    boolean existsByPhone(String phone);
    List<Driver> findByRouteActiveTrue();

    // Only drivers whose GPS heartbeat is recent - excludes drivers who left
    // the app open as "active" without clicking End Route (closed tab, phone
    // died, lost signal, etc). lastUpdated refreshes every ~7s while the
    // driver's app is genuinely running.
    List<Driver> findByRouteActiveTrueAndLastUpdatedAfter(LocalDateTime cutoff);

    // The inverse - used by the cleanup job to find stale "active" drivers
    // and auto-deactivate them.
    List<Driver> findByRouteActiveTrueAndLastUpdatedBefore(LocalDateTime cutoff);

    @Query("SELECT DISTINCT d.routeName FROM Driver d WHERE d.routeActive = true AND d.routeName IS NOT NULL AND d.lastUpdated > :cutoff ORDER BY d.routeName")
    List<String> findDistinctActiveRouteNames(java.time.LocalDateTime cutoff);
}
