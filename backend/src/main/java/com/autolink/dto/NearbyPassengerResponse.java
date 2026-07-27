package com.autolink.dto;

import lombok.Data;
import lombok.AllArgsConstructor;

@Data
@AllArgsConstructor
public class NearbyPassengerResponse {
    private Long requestId;
    private String passengerName;
    private String passengerPhone;
    private String pickupLandmark;
    private Double pickupLat;
    private Double pickupLng;
    private String destination;
    private String routeName;
    private Integer passengerCount;
    private Double distanceKm;
}
