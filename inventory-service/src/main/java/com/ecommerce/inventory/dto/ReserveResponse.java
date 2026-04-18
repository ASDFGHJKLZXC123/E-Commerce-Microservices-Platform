package com.ecommerce.inventory.dto;

import java.time.Instant;

public record ReserveResponse(String reservationId, String orderId, String status, Instant expiresAt) {}
