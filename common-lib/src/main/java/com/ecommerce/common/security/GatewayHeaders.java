package com.ecommerce.common.security;

public final class GatewayHeaders {
    public static final String USER_ID = "X-User-Id";
    public static final String USER_EMAIL = "X-User-Email";
    public static final String USER_ROLES = "X-User-Roles";
    public static final String INTERNAL_TOKEN = "X-Internal-Token";

    private GatewayHeaders() {}
}
