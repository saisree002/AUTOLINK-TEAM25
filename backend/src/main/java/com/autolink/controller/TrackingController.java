package com.autolink.controller;

import com.autolink.dto.TrackingResponse;
import com.autolink.service.PassengerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public "share my ride" tracking - a family member/friend with the link
 * can see live ride status without logging in. Protected only by the
 * unguessable random token (not the DB id), same pattern Ola/Uber use for
 * trip-share links.
 */
@RestController
@RequestMapping("/api/track")
@RequiredArgsConstructor
public class TrackingController {

    private final PassengerService passengerService;

    @GetMapping("/{shareToken}")
    public ResponseEntity<TrackingResponse> track(@PathVariable String shareToken) {
        return ResponseEntity.ok(passengerService.getTrackingByToken(shareToken));
    }
}
