package com.ecommerce.payment.dto;

import com.ecommerce.payment.domain.Payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentDto(
        String id,
        String orderId,
        UUID userId,
        BigDecimal amount,
        String currency,
        String status,
        String provider,
        String failureReason,
        Instant createdAt) {

    public static PaymentDto from(Payment p) {
        return new PaymentDto(p.getId(), p.getOrderId(), p.getUserId(),
                p.getAmount(), p.getCurrency(), p.getStatus().name(),
                p.getProvider(), p.getFailureReason(), p.getCreatedAt());
    }
}
