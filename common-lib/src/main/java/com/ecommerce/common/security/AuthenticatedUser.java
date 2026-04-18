package com.ecommerce.common.security;

import java.util.List;

public record AuthenticatedUser(String userId, String email, List<String> roles) {
    public boolean hasRole(String role) {
        return roles != null && roles.contains(role);
    }
}
