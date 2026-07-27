package com.autolink.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Best-effort geocoding using OpenStreetMap's free Nominatim service - no
 * API key needed, but it's a shared public service with a strict rate limit
 * (max ~1 request/sec) and no uptime guarantee, so:
 *  - results are cached in memory (a place name is only looked up once)
 *  - failures return null rather than throwing, so callers can fall back
 *    to name-based route matching instead of breaking the request
 *
 * Good enough for a student project demo. For real production use, a paid
 * geocoding provider (Google/Mapbox) with an SLA would replace this.
 */
@Service
public class GeocodingService {

    private static final Logger log = LoggerFactory.getLogger(GeocodingService.class);
    private static final String NOMINATIM_URL = "https://nominatim.openstreetmap.org/search?q={query}&format=json&limit=1&countrycodes=in";

    private final RestTemplate restTemplate;
    private final Map<String, double[]> cache = new ConcurrentHashMap<>();

    public GeocodingService() {
        this.restTemplate = new RestTemplate();
    }

    /**
     * Returns {lat, lng} for the given place name, or null if it couldn't
     * be resolved (unknown place, network issue, service down, etc).
     */
    @SuppressWarnings("unchecked")
    public double[] geocode(String placeName) {
        if (placeName == null || placeName.isBlank()) return null;
        String key = placeName.trim().toLowerCase();
        if (cache.containsKey(key)) {
            return cache.get(key);
        }

        try {
            HttpHeaders headers = new HttpHeaders();
            // Nominatim's usage policy requires an identifiable User-Agent
            headers.set("User-Agent", "AutoLink-CollegeProject/1.0 (contact: student-project)");
            HttpEntity<Void> entity = new HttpEntity<>(headers);

            String query = URLEncoder.encode(placeName.trim(), StandardCharsets.UTF_8);
            ResponseEntity<List> response = restTemplate.exchange(
                    NOMINATIM_URL, HttpMethod.GET, entity, List.class, query);

            List<Map<String, Object>> body = response.getBody();
            if (body == null || body.isEmpty()) {
                log.warn("Geocoding: no results for '{}'", placeName);
                cache.put(key, null);
                return null;
            }

            Map<String, Object> first = body.get(0);
            double lat = Double.parseDouble((String) first.get("lat"));
            double lon = Double.parseDouble((String) first.get("lon"));
            double[] coords = {lat, lon};
            cache.put(key, coords);
            log.info("Geocoded '{}' -> {}, {}", placeName, lat, lon);
            return coords;
        } catch (Exception e) {
            log.warn("Geocoding failed for '{}': {}", placeName, e.getMessage());
            return null; // caller falls back to name-based matching
        }
    }
}
