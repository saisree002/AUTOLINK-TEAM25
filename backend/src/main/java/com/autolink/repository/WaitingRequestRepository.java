package com.autolink.repository;

import com.autolink.entity.WaitingRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WaitingRequestRepository extends JpaRepository<WaitingRequest, Long> {
    List<WaitingRequest> findByStatus(String status);
    List<WaitingRequest> findByUserIdOrderByCreatedAtDesc(Long userId);
    long countByStatus(String status);
    List<WaitingRequest> findByBoardedDriverIdAndStatusOrderByBoardedAtDesc(Long boardedDriverId, String status);
    Optional<WaitingRequest> findByShareToken(String shareToken);

    // Smart Route Recommendation: only the two columns getRouteDemand()
    // actually needs, instead of loading full WaitingRequest rows (with
    // their lazy user/boardedDriver relations, ratings, tokens, etc.) just
    // to read pickup/destination for a count-and-group. Cheaper per-row and
    // avoids pulling data the aggregation never touches.
    @Query("SELECT w.pickupLandmark AS pickupLandmark, w.destination AS destination " +
           "FROM WaitingRequest w WHERE w.status = :status")
    List<RouteDemandRow> findPickupDestinationPairsByStatus(@Param("status") String status);

    // Used when an admin deletes a user - their waiting requests must go too
    // (user_id is a NOT NULL foreign key, so they can't be orphaned).
    void deleteByUserId(Long userId);

    // Used when an admin deletes a driver - detach (don't delete) any
    // WaitingRequest that was boarded onto them, so the passenger's ride
    // history/rating stays intact even though the driver record is gone.
    @Modifying
    @Query("UPDATE WaitingRequest w SET w.boardedDriver = null WHERE w.boardedDriver.id = :driverId")
    void detachBoardedDriver(@Param("driverId") Long driverId);

    // Bulk-completes every still-BOARDED request under a driver - used when
    // the driver ends their route (anyone still boarded is now done, whether
    // or not they individually marked arrival) and by the stale-driver
    // cleanup job (driver's app went silent, so their passengers are as good
    // as dropped off).
    @Modifying
    @Query("UPDATE WaitingRequest w SET w.status = 'COMPLETED' WHERE w.boardedDriver.id = :driverId AND w.status = 'BOARDED'")
    void completeAllBoardedForDriver(@Param("driverId") Long driverId);

    // The single most recent COMPLETED-but-not-yet-rated ride for this user,
    // if any - this is what actually decides whether to show the passenger
    // a rating prompt (backend-authoritative, not a localStorage flag).
    Optional<WaitingRequest> findFirstByUserIdAndStatusAndDriverRatingIsNullOrderByBoardedAtDesc(Long userId, String status);

    // Projection interface for findPickupDestinationPairsByStatus - Spring
    // Data JPA maps the query's aliased columns onto these getters without
    // instantiating a full WaitingRequest.
    interface RouteDemandRow {
        String getPickupLandmark();
        String getDestination();
    }
}
