package com.autolink.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "waiting_requests", indexes = {
        @Index(name = "idx_waiting_requests_status", columnList = "status")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WaitingRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "pickup_landmark", nullable = false)
    private String pickupLandmark;

    @Column(name = "pickup_lat")
    private Double pickupLat;

    @Column(name = "pickup_lng")
    private Double pickupLng;

    @Column(name = "route_name", nullable = false)
    private String routeName;

    @Column(nullable = false)
    private String destination;

    @Column(name = "dest_lat")
    private Double destLat;

    @Column(name = "dest_lng")
    private Double destLng;

    @Column(name = "passenger_count", nullable = false)
    private Integer passengerCount;

    // Set only when the account holder is booking on behalf of someone else
    // physically waiting (e.g. a son/daughter booking for parents who don't
    // have a smartphone). If null, the account holder themselves is riding.
    @Column(name = "rider_name", length = 100)
    private String riderName;

    @Column(name = "rider_phone", length = 15)
    private String riderPhone;

    // WAITING, BOARDED, CANCELLED
    @Column(nullable = false)
    private String status = "WAITING";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "boarded_driver_id")
    private Driver boardedDriver;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "boarded_at")
    private LocalDateTime boardedAt;

    // Public share token (e.g. for a "share my ride with family" link) - not
    // the DB id, so the link can't be used to enumerate/guess other requests.
    @Column(name = "share_token", unique = true, length = 36)
    private String shareToken;

    // ===== Ratings & feedback (set once the ride is BOARDED) =====
    @Column(name = "driver_rating")
    private Integer driverRating; // passenger's rating of the driver, 1-5

    @Column(name = "driver_feedback", length = 500)
    private String driverFeedback;

    @Column(name = "passenger_rating")
    private Integer passengerRating; // driver's rating of the passenger, 1-5

    @Column(name = "passenger_feedback", length = 500)
    private String passengerFeedback;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.shareToken == null) {
            this.shareToken = java.util.UUID.randomUUID().toString();
        }
    }

    @Transient
    public String getDisplayRiderName() {
        return (riderName != null && !riderName.isBlank()) ? riderName : (user != null ? user.getName() : null);
    }

    @Transient
    public String getDisplayRiderPhone() {
        return (riderPhone != null && !riderPhone.isBlank()) ? riderPhone : (user != null ? user.getPhone() : null);
    }
}
