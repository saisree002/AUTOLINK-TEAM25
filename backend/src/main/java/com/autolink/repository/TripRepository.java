package com.autolink.repository;

import com.autolink.entity.Trip;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TripRepository extends JpaRepository<Trip, Long> {
    Optional<Trip> findTopByDriverIdAndStatusOrderByStartTimeDesc(Long driverId, String status);
    List<Trip> findByDriverIdOrderByStartTimeDesc(Long driverId);
    void deleteByDriverId(Long driverId);
}
