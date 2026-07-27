package com.autolink.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

/**
 * One village/stop on a driver's route, in travel order.
 *
 * A driver's route is no longer just "origin -> destination" - it's an
 * ordered sequence of villages (e.g. Kadapa -> Village A -> Village B ->
 * Village C -> Pulivendula), built from the origin, the driver-entered
 * "via" villages, and the destination when the driver registers/updates
 * their route (see AuthService.buildStopNames).
 *
 * seqIndex is the 0-based position in that sequence. This is the value
 * route matching compares against (RouteMatchingService, Driver.currentStopIndex)
 * to decide whether a pickup village comes before a destination village,
 * and whether the driver has already passed a given village.
 *
 * lat/lng are resolved via best-effort geocoding (GeocodingService) once the
 * driver starts their route - used for live-progress tracking and distance/
 * ETA display. They can be null if geocoding fails for that village name;
 * matching by name/order still works even then, only the GPS-based "has the
 * driver passed this stop yet" refinement needs coordinates.
 */
@Entity
@Table(name = "route_stops", indexes = {
        @Index(name = "idx_route_stops_driver", columnList = "driver_id")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RouteStop {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "driver_id", nullable = false)
    private Driver driver;

    @Column(name = "seq_index", nullable = false)
    private Integer seqIndex;

    @Column(name = "village_name", nullable = false, length = 255)
    private String villageName;

    @Column(name = "lat")
    private Double lat;

    @Column(name = "lng")
    private Double lng;
}
