package com.autolink.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "drivers", indexes = {
        @Index(name = "idx_drivers_route_active", columnList = "route_active"),
        @Index(name = "idx_drivers_route_name", columnList = "route_name")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Driver {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private Long version;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 15)
    private String phone;

    @Column(name = "vehicle_number", nullable = false, length = 20)
    private String vehicleNumber;

    @Column(name = "route_name", length = 255)
    private String routeName;

    // Structured origin/destination (e.g. "Gotur" -> "Pulivendula"), typed by
    // the driver. routeName above is just "origin to destination" for display.
    @Column(name = "route_origin", length = 255)
    private String routeOrigin;

    @Column(name = "route_destination", length = 255)
    private String routeDestination;

    // Geocoded coordinates for origin/destination (best-effort, via free
    // OpenStreetMap geocoding when the driver starts their route). Used to
    // match waiting passengers by proximity to the route's path, not by
    // whether they typed the same route name. Null if geocoding failed/
    // hasn't run yet - matching falls back to route name in that case.
    @Column(name = "origin_lat")
    private Double originLat;

    @Column(name = "origin_lng")
    private Double originLng;

    @Column(name = "dest_lat")
    private Double destLat;

    @Column(name = "dest_lng")
    private Double destLng;

    @Column(name = "photo_url")
    private String photoUrl;

    @Column(name = "total_seats")
    private Integer totalSeats = 4;

    @Column(name = "available_seats")
    private Integer availableSeats = 4;

    @Column(name = "current_lat")
    private Double currentLat;

    @Column(name = "current_lng")
    private Double currentLng;

    @Column(name = "route_active")
    private Boolean routeActive = false;

    // Index (matches RouteStop.seqIndex) of the furthest stop this driver
    // has reached along their ordered route, updated from live GPS on every
    // /location ping (see DriverService.updateLocation / RouteProgressUtil).
    // 0 = still at/near the origin. Monotonically non-decreasing while a
    // route is active; reset to 0 whenever the driver starts a fresh route
    // or their route (stop list) changes.
    @Column(name = "current_stop_index")
    private Integer currentStopIndex = 0;

    // ===== Rating aggregate (updated whenever a passenger rates this driver) =====
    @Column(name = "rating_sum")
    private Long ratingSum = 0L;

    @Column(name = "rating_count")
    private Integer ratingCount = 0;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "last_updated")
    private LocalDateTime lastUpdated;

    @Transient
    public Double getAverageRating() {
        if (ratingCount == null || ratingCount == 0) return null;
        return Math.round((ratingSum / (double) ratingCount) * 10) / 10.0;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.lastUpdated = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.lastUpdated = LocalDateTime.now();
    }
}
