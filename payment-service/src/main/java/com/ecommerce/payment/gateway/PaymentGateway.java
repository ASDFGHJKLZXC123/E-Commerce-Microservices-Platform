package com.ecommerce.payment.gateway;

import java.math.BigDecimal;

public interface PaymentGateway {

    PaymentIntent createIntent(String orderId, BigDecimal amount, String currency, String idempotencyKey);

    RefundResult refund(String providerPaymentId, BigDecimal amount);

    boolean verifyWebhookSignature(String payload, String signature);

    record PaymentIntent(String providerPaymentId, String clientSecret, String status) {}
    record RefundResult(String providerRefundId, String status) {}
}
