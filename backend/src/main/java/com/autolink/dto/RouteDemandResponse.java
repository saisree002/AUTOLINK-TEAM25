package com.autolink.dto;

import lombok.Data;
import lombok.AllArgsConstructor;

/**
 * One row of the Smart Route Recommendation demand list - a
 * pickupLandmark -> destination pair currently used by active (WAITING)
 * passenger requests, how many people are waiting on it, and a simple
 * High/Medium/Low label for the driver dashboard cards.
 */
@Data
@AllArgsConstructor
public class RouteDemandResponse {
    private String source;
    private String destination;
    private int waitingCount;
    private String demandLevel; // "High" | "Medium" | "Low"
}
