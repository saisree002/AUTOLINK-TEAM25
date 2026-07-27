package com.autolink.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class TrackingResponse {
    private String passengerName;
    private String status; // WAITING, BOARDED, CANCELLED
    private String pickupLandmark;
    private String destination;
    private String routeName;

    // Only populated once boarded
    private String driverName;
    private String vehicleNumber;
    private String driverPhotoUrl;
    private Double currentLat;
    private Double currentLng;
}
