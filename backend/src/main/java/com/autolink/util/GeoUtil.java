package com.autolink.util;

/**
 * Point-to-route-segment distance, used to check whether a passenger's
 * pickup point lies roughly "on the way" between a driver's route origin
 * and destination - the same idea Maps/ride-share apps use, just with a
 * straight-line segment instead of a real road polyline (we don't have a
 * routing engine wired up, so this is the practical approximation).
 *
 * Uses an equirectangular (flat-plane) projection, which is accurate to
 * well under 1% error at district/state scale (tens of km) - fine for this
 * use case, and avoids needing a full geodesic library.
 */
public final class GeoUtil {

    private static final double KM_PER_DEGREE_LAT = 111.32;

    private GeoUtil() {}

    /**
     * Shortest distance in km from point P to the line segment A-B.
     * If P's closest point on the infinite line falls outside the segment,
     * distance is measured to the nearer endpoint instead (so a pickup point
     * "before" the origin or "past" the destination isn't wrongly matched).
     */
    public static double distanceToSegmentKm(double pLat, double pLng,
                                              double aLat, double aLng,
                                              double bLat, double bLng) {
        double avgLatRad = Math.toRadians((aLat + bLat + pLat) / 3.0);
        double kmPerDegLng = KM_PER_DEGREE_LAT * Math.cos(avgLatRad);

        double ax = aLng * kmPerDegLng, ay = aLat * KM_PER_DEGREE_LAT;
        double bx = bLng * kmPerDegLng, by = bLat * KM_PER_DEGREE_LAT;
        double px = pLng * kmPerDegLng, py = pLat * KM_PER_DEGREE_LAT;

        double dx = bx - ax, dy = by - ay;
        double lengthSq = dx * dx + dy * dy;

        double t = (lengthSq == 0) ? 0 : ((px - ax) * dx + (py - ay) * dy) / lengthSq;
        t = Math.max(0, Math.min(1, t)); // clamp onto the segment

        double closestX = ax + t * dx;
        double closestY = ay + t * dy;
        double ddx = px - closestX, ddy = py - closestY;

        return Math.sqrt(ddx * ddx + ddy * ddy);
    }

    /**
     * Where point P's closest projection onto segment A-B falls, as a ratio
     * from 0 (at A) to 1 (at B). Used to check ordering - e.g. a pickup at
     * t=0.3 and a drop at t=0.7 means the pickup comes before the drop in
     * the A-to-B direction of travel, which distance-to-segment alone can't
     * tell you (two points can both be "on the route" but in the wrong
     * order for this trip).
     */
    public static double projectionRatio(double pLat, double pLng,
                                          double aLat, double aLng,
                                          double bLat, double bLng) {
        double avgLatRad = Math.toRadians((aLat + bLat + pLat) / 3.0);
        double kmPerDegLng = KM_PER_DEGREE_LAT * Math.cos(avgLatRad);

        double ax = aLng * kmPerDegLng, ay = aLat * KM_PER_DEGREE_LAT;
        double bx = bLng * kmPerDegLng, by = bLat * KM_PER_DEGREE_LAT;
        double px = pLng * kmPerDegLng, py = pLat * KM_PER_DEGREE_LAT;

        double dx = bx - ax, dy = by - ay;
        double lengthSq = dx * dx + dy * dy;

        double t = (lengthSq == 0) ? 0 : ((px - ax) * dx + (py - ay) * dy) / lengthSq;
        return Math.max(0, Math.min(1, t));
    }

    /**
     * Whether a passenger's pickup->drop segment is a valid sub-trip of a
     * driver's origin->destination route: both points fall within
     * corridorKm of the route line, AND the pickup comes before the drop in
     * the origin-to-destination direction of travel. This is the real
     * "route-based matching" check - matching pickup alone would let a
     * passenger whose drop is off-route, or going the wrong way, show up.
     */
    public static boolean isOnRoute(double pickupLat, double pickupLng,
                                     double dropLat, double dropLng,
                                     double originLat, double originLng,
                                     double destLat, double destLng,
                                     double corridorKm) {
        double pickupDist = distanceToSegmentKm(pickupLat, pickupLng, originLat, originLng, destLat, destLng);
        double dropDist = distanceToSegmentKm(dropLat, dropLng, originLat, originLng, destLat, destLng);
        if (pickupDist > corridorKm || dropDist > corridorKm) {
            return false;
        }
        double pickupT = projectionRatio(pickupLat, pickupLng, originLat, originLng, destLat, destLng);
        double dropT = projectionRatio(dropLat, dropLng, originLat, originLng, destLat, destLng);
        return pickupT < dropT;
    }
}
