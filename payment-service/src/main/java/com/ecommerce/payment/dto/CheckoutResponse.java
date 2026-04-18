package com.ecommerce.payment.dto;

import com.ecommerce.payment.domain.Payment;

import java.math.BigDecimal;

public record CheckoutResponse(
        String paymentId,
        String clientSecret,
        String status,
        BigDecimal amount,
        String currency) {

    public static CheckoutResponse of(Payment p, String clientSecret) {
        return new CheckoutResponse(p.getId(), clientSecret, p.getStatus().name(),
                p.getAmount(), p.getCurrency());
    }
}
