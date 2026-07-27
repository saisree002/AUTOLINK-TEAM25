package com.autolink.util;

/**
 * Status string constants used across WaitingRequest and Trip entities.
 * Kept as plain Strings (not an enum) so this is a purely additive change -
 * no impact on JSON serialization shape or DB column type.
 */
public final class StatusConstants {

    private StatusConstants() {}

    // WaitingRequest statuses
    public static final String WAITING = "WAITING";
    public static final String BOARDED = "BOARDED";
    public static final String COMPLETED = "COMPLETED";
    public static final String CANCELLED = "CANCELLED";

    // Trip statuses
    public static final String TRIP_ACTIVE = "ACTIVE";
    public static final String TRIP_COMPLETED = "COMPLETED";

    // How long a driver can go without a GPS heartbeat before they're treated
    // as gone (app closed, phone died, lost signal) even if routeActive is
    // still true in the DB. GPS pushes every ~7s while the app is open, so
    // this is a generous margin, not a hair-trigger.
    public static final int DRIVER_STALE_THRESHOLD_MINUTES = 3;

    // Route Demand feature: thresholds (waiting-passenger count on a
    // pickup->destination pair) for the High/Medium/Low badge shown to
    // drivers choosing which route to take.
    public static final int DEMAND_HIGH_THRESHOLD = 10;   // 10+  -> High
    public static final int DEMAND_MEDIUM_THRESHOLD = 5;  // 5-9  -> Medium, 1-4 -> Low
}
