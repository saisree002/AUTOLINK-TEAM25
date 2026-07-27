package com.autolink.repository;

import com.autolink.entity.RouteStop;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

public interface RouteStopRepository extends JpaRepository<RouteStop, Long> {

    List<RouteStop> findByDriverIdOrderBySeqIndexAsc(Long driverId);

    void deleteByDriverId(Long driverId);

    // Distinct village names currently reachable on any active driver's
    // route - used to power the passenger-side autocomplete so passengers
    // type/pick a village name that will actually match a driver's stop
    // list (rather than free text that only fuzzy-matches).
    @Query("SELECT DISTINCT rs.villageName FROM RouteStop rs " +
           "WHERE rs.driver.routeActive = true AND rs.driver.lastUpdated > :cutoff " +
           "ORDER BY rs.villageName")
    List<String> findDistinctActiveVillageNames(LocalDateTime cutoff);
}
