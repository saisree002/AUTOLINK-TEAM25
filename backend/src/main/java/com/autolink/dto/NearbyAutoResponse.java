package com.autolink.dto;

import lombok.Data;
import lombok.AllArgsConstructor;

@Data
@AllArgsConstructor
public class NearbyAutoResponse {
    private Long driverId;
    private String driverName;
    private String vehicleNumber;
    private String routeName;
    private String photoUrl;
    private Double currentLat;
    private Double currentLng;
    private Integer availableSeats;
    private Integer totalSeats;
    private Double distanceKm;
    private Integer etaMinutes;
    private Double averageRating;
}
