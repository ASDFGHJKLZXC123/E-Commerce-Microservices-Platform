package com.ecommerce.payment.service;

import com.ecommerce.common.events.EventTypes;
import com.ecommerce.common.exceptions.BusinessException;
import com.ecommerce.common.exceptions.NotFoundException;
import com.ecommerce.common.util.IdGenerator;
import com.ecommerce.payment.domain.Payment;
import com.ecommerce.payment.domain.PaymentEvent;
import com.ecommerce.payment.domain.Refund;
import com.ecommerce.payment.dto.CheckoutResponse;
import com.ecommerce.payment.dto.PaymentDto;
import com.ecommerce.payment.dto.RefundRequest;
import com.ecommerce.payment.event.PaymentEventPublisher;
import com.ecommerce.payment.gateway.PaymentGateway;
import com.ecommerce.payment.repository.PaymentEventRepository;
import com.ecommerce.payment.repository.PaymentRepository;
import com.ecommerce.payment.repository.RefundRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

@Service
public class PaymentService {
    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository payments;
    private final PaymentEventRepository events;
    private final RefundRepository refunds;
    private final PaymentGateway gateway;
    private final PaymentEventPublisher publisher;
    private final boolean autoConfirm;

    public PaymentService(PaymentRepository payments, PaymentEventRepository events,
                          RefundRepository refunds, PaymentGateway gateway,
                          PaymentEventPublisher publisher,
                          @Value("${payment.stripe.secret-key:sk_test_mock}") String stripeKey) {
        this.payments = payments;
        this.events = events;
        this.refunds = refunds;
        this.gateway = gateway;
        this.publisher = publisher;
        // In mock mode we immediately confirm the payment after creating the intent,
        // since there's no real Stripe to drive the webhook.
        this.autoConfirm = stripeKey == null || stripeKey.contains("mock");
    }

    /**
     * Called either by the REST endpoint (explicit checkout) or by the OrderCreated Kafka
     * consumer. Creates a Payment row and calls the gateway to obtain a client secret.
     */
    @Transactional
    public CheckoutResponse createCheckout(String orderId, UUID userId, BigDecimal amount, String currency) {
        var existing = payments.findByOrderId(orderId);
        if (existing.isPresent()) {
            Payment p = existing.get();
            return CheckoutResponse.of(p, "already_" + p.getProviderPaymentId());
        }

        String paymentId = IdGenerator.generate("pay");
        var intent = gateway.createIntent(orderId, amount, currency, paymentId);

        Payment p = new Payment();
        p.setId(paymentId);
        p.setOrderId(orderId);
        p.setUserId(userId);
        p.setAmount(amount);
        p.setCurrency(currency);
        p.setProvider("STRIPE");
        p.setProviderPaymentId(intent.providerPaymentId());
        p.setIdempotencyKey(paymentId);
        p.setStatus(Payment.Status.REQUIRES_CONFIRMATION);
        payments.save(p);

        publisher.publish(EventTypes.PAYMENT_INITIATED, p);

        if (autoConfirm) {
            autoConfirm(p);
        }

        return CheckoutResponse.of(p, intent.clientSecret());
    }

    private void autoConfirm(Payment p) {
        log.info("Auto-confirming payment {} (mock Stripe mode)", p.getId());
        p.setStatus(Payment.Status.SUCCEEDED);
        payments.save(p);

        PaymentEvent ev = new PaymentEvent();
        ev.setPaymentId(p.getId());
        ev.setEventType("payment_intent.succeeded");
        ev.setProviderEventId("evt_auto_" + UUID.randomUUID());
        ev.setPayload(Map.of("paymentId", p.getId(), "source", "auto-confirm"));
        events.save(ev);

        publisher.publish(EventTypes.PAYMENT_SUCCEEDED, p);
    }

    /**
     * Stripe webhook handler. Event id uniqueness guarantees idempotency.
     */
    @Transactional
    public void handleWebhook(String providerEventId, String eventType, String providerPaymentId,
                              String failureReason, Map<String, Object> raw) {
        var existing = events.findByProviderEventId(providerEventId);
        if (existing.isPresent()) {
            log.info("Webhook {} already processed, skipping", providerEventId);
            return;
        }

        Payment p = payments.findByProviderPaymentId(providerPaymentId)
                .orElseThrow(() -> new NotFoundException("Payment not found for providerPaymentId=" + providerPaymentId));

        PaymentEvent ev = new PaymentEvent();
        ev.setPaymentId(p.getId());
        ev.setEventType(eventType);
        ev.setProviderEventId(providerEventId);
        ev.setPayload(raw);
        events.save(ev);

        switch (eventType) {
            case "payment_intent.succeeded" -> {
                if (p.getStatus() != Payment.Status.SUCCEEDED) {
                    p.setStatus(Payment.Status.SUCCEEDED);
                    payments.save(p);
                    publisher.publish(EventTypes.PAYMENT_SUCCEEDED, p);
                }
            }
            case "payment_intent.payment_failed" -> {
                p.setStatus(Payment.Status.FAILED);
                p.setFailureReason(failureReason == null ? "Payment declined" : failureReason);
                payments.save(p);
                publisher.publish(EventTypes.PAYMENT_FAILED, p);
            }
            case "charge.refunded" -> {
                p.setStatus(Payment.Status.REFUNDED);
                payments.save(p);
                publisher.publish(EventTypes.PAYMENT_REFUNDED, p);
            }
            default -> log.debug("Ignoring webhook type {}", eventType);
        }
    }

    @Transactional(readOnly = true)
    public PaymentDto getById(String id, UUID userId, boolean admin) {
        Payment p = payments.findById(id)
                .orElseThrow(() -> new NotFoundException("Payment not found"));
        if (!admin && !p.getUserId().equals(userId)) {
            throw new NotFoundException("Payment not found");
        }
        return PaymentDto.from(p);
    }

    @Transactional(readOnly = true)
    public PaymentDto getByOrderId(String orderId, UUID userId, boolean admin) {
        Payment p = payments.findByOrderId(orderId)
                .orElseThrow(() -> new NotFoundException("Payment for order not found"));
        if (!admin && !p.getUserId().equals(userId)) {
            throw new NotFoundException("Payment for order not found");
        }
        return PaymentDto.from(p);
    }

    @Transactional
    public void refund(String paymentId, RefundRequest req) {
        Payment p = payments.findById(paymentId)
                .orElseThrow(() -> new NotFoundException("Payment not found"));
        if (p.getStatus() != Payment.Status.SUCCEEDED && p.getStatus() != Payment.Status.REFUNDED) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_STATUS",
                    "Cannot refund a payment in status " + p.getStatus());
        }
        BigDecimal amount = req.amount() == null ? p.getAmount() : req.amount();
        var result = gateway.refund(p.getProviderPaymentId(), amount);

        Refund r = new Refund();
        r.setId(IdGenerator.generate("re"));
        r.setPaymentId(p.getId());
        r.setAmount(amount);
        r.setReason(req.reason());
        r.setProviderRefundId(result.providerRefundId());
        r.setStatus("SUCCEEDED".equals(result.status()) ? Refund.Status.SUCCEEDED : Refund.Status.PENDING);
        refunds.save(r);

        if (r.getStatus() == Refund.Status.SUCCEEDED) {
            p.setStatus(Payment.Status.REFUNDED);
            payments.save(p);
            publisher.publish(EventTypes.PAYMENT_REFUNDED, p);
        }
    }
}
