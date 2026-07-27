package com.autolink.service;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public class RouteRegistry {

    private static final Map<String, List<String>> ROUTES = new LinkedHashMap<>();

    static {
        ROUTES.put("Bus Stand → Temple → Market → College",
                Arrays.asList("Bus Stand", "Temple", "Market", "College"));
        ROUTES.put("Railway Station → Hospital → Village A → Village B",
                Arrays.asList("Railway Station", "Hospital", "Village A", "Village B"));
        ROUTES.put("Town Square → Lake → School → Bus Depot",
                Arrays.asList("Town Square", "Lake", "School", "Bus Depot"));
    }

    public static List<String> getStops(String routeName) {
        return Optional.ofNullable(ROUTES.get(routeName)).orElse(List.of());
    }

    public static boolean isValidRoute(String routeName) {
        return ROUTES.containsKey(routeName);
    }

    public static boolean isSegmentOnRoute(String routeName, String pickup, String destination) {
        List<String> stops = getStops(routeName);
        if (stops.isEmpty() || pickup == null || destination == null) {
            return false;
        }
        int pickupIndex = indexOfStop(stops, pickup);
        int destinationIndex = indexOfStop(stops, destination);
        return pickupIndex >= 0 && destinationIndex >= 0 && pickupIndex < destinationIndex;
    }

    public static int indexOfStop(List<String> stops, String stop) {
        if (stop == null) {
            return -1;
        }
        String normalized = stop.trim().toLowerCase();
        for (int i = 0; i < stops.size(); i++) {
            if (stops.get(i).toLowerCase().equals(normalized)) {
                return i;
            }
        }
        return -1;
    }

    public static List<String> getRouteNames() {
        return ROUTES.keySet().stream().collect(Collectors.toList());
    }
}
