package com.autolink.util;

public class DistanceUtil {

    private static final int EARTH_RADIUS_KM = 6371;

    /**
     * Calculates distance in KM between two lat/lng points using Haversine formula.
     */
    public static double calculateDistanceKm(double lat1, double lng1, double lat2, double lng2) {
        double latDistance = Math.toRadians(lat2 - lat1);
        double lngDistance = Math.toRadians(lng2 - lng1);

        double a = Math.sin(latDistance / 2) * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(lngDistance / 2) * Math.sin(lngDistance / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return EARTH_RADIUS_KM * c;
    }

    /**
     * Rough ETA in minutes assuming average rural auto speed of 25 km/h.
     */
    public static int estimateEtaMinutes(double distanceKm) {
        double avgSpeedKmh = 25.0;
        return (int) Math.ceil((distanceKm / avgSpeedKmh) * 60);
    }
}
