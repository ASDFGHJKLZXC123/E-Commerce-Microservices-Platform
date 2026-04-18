package com.ecommerce.payment.gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Mock payment gateway for local development. Auto-confirms all payments.
 * Swap for a real Stripe implementation by adding the stripe-java SDK and
 * replacing this bean.
 */
@Component
public class MockStripeGateway implements PaymentGateway {
    private static final Logger log = LoggerFactory.getLogger(MockStripeGateway.class);

    private final String webhookSecret;

    public MockStripeGateway(@Value("${payment.stripe.webhook-secret}") String webhookSecret) {
        this.webhookSecret = webhookSecret;
    }

    @Override
    public PaymentIntent createIntent(String orderId, BigDecimal amount, String currency, String idempotencyKey) {
        String providerId = "pi_mock_" + UUID.randomUUID();
        String clientSecret = providerId + "_secret_" + UUID.randomUUID();
        log.info("[MOCK Stripe] created PaymentIntent {} for order {} amount {} {}",
                providerId, orderId, amount, currency);
        return new PaymentIntent(providerId, clientSecret, "REQUIRES_CONFIRMATION");
    }

    @Override
    public RefundResult refund(String providerPaymentId, BigDecimal amount) {
        String refundId = "re_mock_" + UUID.randomUUID();
        log.info("[MOCK Stripe] refund {} amount {} for payment {}", refundId, amount, providerPaymentId);
        return new RefundResult(refundId, "SUCCEEDED");
    }

    @Override
    public boolean verifyWebhookSignature(String payload, String signature) {
        // In mock mode any signature matching the configured secret (or "whsec_mock") passes.
        if (signature == null) return false;
        return webhookSecret.equals(signature) || "whsec_mock".equals(signature);
    }
}
