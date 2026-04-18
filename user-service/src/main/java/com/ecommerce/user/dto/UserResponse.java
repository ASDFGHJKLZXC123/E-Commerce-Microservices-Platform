package com.ecommerce.user.dto;

import com.ecommerce.user.domain.User;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        String firstName,
        String lastName,
        String phone,
        String status,
        List<String> roles,
        Instant createdAt) {

    public static UserResponse from(User u) {
        return new UserResponse(
                u.getId(),
                u.getEmail(),
                u.getFirstName(),
                u.getLastName(),
                u.getPhone(),
                u.getStatus().name(),
                u.getRoles().stream().map(r -> r.getName()).toList(),
                u.getCreatedAt());
    }
}
