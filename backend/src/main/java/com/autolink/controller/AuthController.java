package com.autolink.controller;

import com.autolink.dto.AdminLoginRequest;
import com.autolink.dto.ApiResponse;
import com.autolink.dto.DriverLoginRequest;
import com.autolink.dto.PhoneLoginRequest;
import com.autolink.entity.Driver;
import com.autolink.entity.User;
import com.autolink.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Value("${autolink.admin.key}")
    private String adminKey;

    // Verifies the admin key server-side before the frontend is allowed to
    // treat the session as admin. Actual endpoint protection happens in
    // AdminAuthFilter, which checks this same key on every /api/admin/** call.
    @PostMapping("/admin/login")
    public ResponseEntity<ApiResponse> adminLogin(@Valid @RequestBody AdminLoginRequest request) {
        if (!adminKey.equals(request.getKey())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiResponse(false, "Invalid admin key"));
        }
        return ResponseEntity.ok(new ApiResponse(true, "Admin login successful"));
    }

    @PostMapping("/passenger/login")
    public ResponseEntity<ApiResponse> passengerLogin(@Valid @RequestBody PhoneLoginRequest request) {
        User user = authService.passengerLogin(request);
        return ResponseEntity.ok(new ApiResponse(true, "Login successful", user));
    }

    @PostMapping("/driver/login")
    public ResponseEntity<ApiResponse> driverLogin(@Valid @RequestBody DriverLoginRequest request) {
        Driver driver = authService.driverLogin(request);
        return ResponseEntity.ok(new ApiResponse(true, "Login successful", driver));
    }
}
