package com.autolink.util;

import com.autolink.entity.RouteStop;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Tracks how far along a driver's ordered route (its polyline of geocoded
 * stops) their live GPS position has progressed - this is what answers
 * matching rule 4: "the driver has not already passed the passenger's
 * pickup village".
 *
 * There's no real road-routing engine wired up (same constraint as
 * GeoUtil's existing corridor check), so this approximates the route as a
 * sequence of straight segments between consecutive stops - the standard
 * practical approach for this kind of app without a paid routing API.
 *
 * Algorithm:
 *  1. Find which segment (stop i -> stop i+1) the driver's current
 *     position is closest to.
 *  2. If the driver is projected far enough along that segment (near
 *     stop i+1), or is within a small "snap radius" of a stop, treat that
 *     stop as reached.
 *  3. Never let the passed-stop index go backwards - GPS noise can put a
 *     driver's point slightly behind where they actually are, but a route
 *     is one-directional (drivers don't reverse), so the index is
 *     monotonically non-decreasing.
 */
public final class RouteProgressUtil {

    private RouteProgressUtil() {}

    // Segment progress ratio (0=at stop i, 1=at stop i+1) beyond which the
    // driver counts as having effectively reached stop i+1.
    private static final double SEGMENT_REACHED_THRESHOLD = 0.97;

    // If the driver's GPS point is within this radius of a stop, treat that
    // stop as reached even if the segment-projection math above says
    // otherwise (handles the driver idling/loading passengers right at a
    // stop, slightly off the straight-line path between neighbours).
    private static final double SNAP_RADIUS_KM = 0.6;

    /**
     * Returns the updated "last passed stop" index (the seqIndex of the
     * furthest stop the driver has reached), given their current GPS
     * position and the previously recorded index. Never returns a value
     * lower than previousIndex.
     *
     * @param stops         the driver's full ordered stop list (any seqIndex order, will be sorted)
     * @param driverLat     driver's current latitude
     * @param driverLng     driver's current longitude
     * @param previousIndex the driver's previously recorded currentStopIndex (0 if never computed)
     */
    public static int computePassedStopIndex(List<RouteStop> stops, double driverLat, double driverLng, int previousIndex) {
        if (stops == null || stops.isEmpty()) {
            return previousIndex;
        }

        // Only stops we could actually geocode can be projected onto - a
        // village whose geocoding failed just gets skipped for this
        // calculation (it still participates in name/order matching via
        // its seqIndex, just not in the live-progress math).
        List<RouteStop> geocoded = new ArrayList<>();
        for (RouteStop s : stops) {
            if (s.getLat() != null && s.getLng() != null) {
                geocoded.add(s);
            }
        }
        geocoded.sort(Comparator.comparingInt(RouteStop::getSeqIndex));

        if (geocoded.size() < 2) {
            return previousIndex;
        }

        int computedIndex = previousIndex;

        // 1) Segment-projection pass: find the closest segment and how far
        // along it the driver's point projects.
        double bestSegDist = Double.MAX_VALUE;
        int bestSegStartIdx = -1; // position within `geocoded`, not seqIndex
        double bestT = 0;

        for (int i = 0; i < geocoded.size() - 1; i++) {
            RouteStop a = geocoded.get(i);
            RouteStop b = geocoded.get(i + 1);
            double dist = GeoUtil.distanceToSegmentKm(driverLat, driverLng, a.getLat(), a.getLng(), b.getLat(), b.getLng());
            if (dist < bestSegDist) {
                bestSegDist = dist;
                bestSegStartIdx = i;
                bestT = GeoUtil.projectionRatio(driverLat, driverLng, a.getLat(), a.getLng(), b.getLat(), b.getLng());
            }
        }

        if (bestSegStartIdx >= 0) {
            RouteStop segStart = geocoded.get(bestSegStartIdx);
            RouteStop segEnd = geocoded.get(bestSegStartIdx + 1);
            int candidateIndex = (bestT >= SEGMENT_REACHED_THRESHOLD) ? segEnd.getSeqIndex() : segStart.getSeqIndex();
            computedIndex = Math.max(computedIndex, candidateIndex);
        }

        // 2) Snap pass: if the driver is essentially standing at a stop,
        // that stop counts as reached regardless of the segment math above.
        for (RouteStop s : geocoded) {
            double distToStop = DistanceUtil.calculateDistanceKm(driverLat, driverLng, s.getLat(), s.getLng());
            if (distToStop <= SNAP_RADIUS_KM) {
                computedIndex = Math.max(computedIndex, s.getSeqIndex());
            }
        }

        // 3) Monotonic guard - never regress due to GPS jitter.
        return Math.max(previousIndex, computedIndex);
    }
}
