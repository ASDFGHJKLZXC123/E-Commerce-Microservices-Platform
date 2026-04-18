package com.ecommerce.user.controller;

import com.ecommerce.common.security.AuthenticatedUser;
import com.ecommerce.user.dto.*;
import com.ecommerce.user.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.register(req));
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest req) {
        return service.login(req);
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest req) {
        return service.refresh(req.refreshToken());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest req) {
        service.logout(req.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal AuthenticatedUser user) {
        return service.getById(UUID.fromString(user.userId()));
    }

    @PutMapping("/me")
    public UserResponse updateMe(@AuthenticationPrincipal AuthenticatedUser user,
                                 @Valid @RequestBody UpdateProfileRequest req) {
        return service.updateProfile(UUID.fromString(user.userId()), req);
    }

    @GetMapping("/me/addresses")
    public List<AddressResponse> listAddresses(@AuthenticationPrincipal AuthenticatedUser user) {
        return service.listAddresses(UUID.fromString(user.userId()));
    }

    @PostMapping("/me/addresses")
    public ResponseEntity<AddressResponse> addAddress(@AuthenticationPrincipal AuthenticatedUser user,
                                                      @Valid @RequestBody AddressRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.addAddress(UUID.fromString(user.userId()), req));
    }

    @DeleteMapping("/me/addresses/{id}")
    public ResponseEntity<Void> removeAddress(@AuthenticationPrincipal AuthenticatedUser user,
                                              @PathVariable UUID id) {
        service.removeAddress(UUID.fromString(user.userId()), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/password/reset-request")
    public ResponseEntity<Void> requestReset(@Valid @RequestBody PasswordResetRequest.ResetRequest req) {
        service.requestPasswordReset(req.email());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/password/reset")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody PasswordResetRequest.Reset req) {
        service.completePasswordReset(req.token(), req.newPassword());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or hasRole('SUPPORT')")
    public UserResponse getById(@PathVariable UUID id) {
        return service.getById(id);
    }
}
