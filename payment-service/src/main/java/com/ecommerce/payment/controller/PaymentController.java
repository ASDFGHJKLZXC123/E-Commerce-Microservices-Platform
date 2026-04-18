package com.ecommerce.payment.controller;

import com.ecommerce.common.security.AuthenticatedUser;
import com.ecommerce.payment.dto.PaymentDto;
import com.ecommerce.payment.dto.RefundRequest;
import com.ecommerce.payment.gateway.PaymentGateway;
import com.ecommerce.payment.service.PaymentService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {
    private static final Logger log = LoggerFactory.getLogger(PaymentController.class);

    private final PaymentService service;
    private final PaymentGateway gateway;

    public PaymentController(PaymentService service, PaymentGateway gateway) {
        this.service = service;
        this.gateway = gateway;
    }

    /**
     * Return the payment record for an order. The payment itself is created by
     * the OrderCreated Kafka event; this endpoint lets the client look up the
     * client_secret after order creation.
     */
    @GetMapping("/checkout/{orderId}")
    public PaymentDto checkout(@AuthenticationPrincipal AuthenticatedUser user,
                               @PathVariable String orderId) {
        boolean admin = user.hasRole("ADMIN") || user.hasRole("SUPPORT");
        return service.getByOrderId(orderId, UUID.fromString(user.userId()), admin);
    }

    @GetMapping("/{id}")
    public PaymentDto get(@PathVariable String id,
                           @AuthenticationPrincipal AuthenticatedUser user) {
        boolean admin = user.hasRole("ADMIN") || user.hasRole("SUPPORT");
        return service.getById(id, UUID.fromString(user.userId()), admin);
    }

    @PostMapping("/{id}/refund")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> refund(@PathVariable String id,
                                       @Valid @RequestBody RefundRequest req) {
        service.refund(id, req);
        return ResponseEntity.status(HttpStatus.ACCEPTED).build();
    }

    /**
     * Webhook endpoint. Signature is sent in Stripe-Signature header.
     * In mock mode, any header equal to the configured webhook secret is accepted.
     */
    @PostMapping("/webhooks/stripe")
    public ResponseEntity<Void> stripeWebhook(
            @RequestHeader(value = "Stripe-Signature", required = false) String signature,
            @RequestBody Map<String, Object> event) {
        String raw = event.toString();
        if (!gateway.verifyWebhookSignature(raw, signature)) {
            log.warn("Webhook signature verification failed");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        try {
            String providerEventId = (String) event.get("id");
            String type = (String) event.get("type");
            Object dataObj = event.get("data");
            @SuppressWarnings("unchecked")
            Map<String, Object> data = dataObj instanceof Map<?, ?> m
                    ? (Map<String, Object>) m : Map.of();
            Object objectRaw = data.get("object");
            @SuppressWarnings("unchecked")
            Map<String, Object> object = objectRaw instanceof Map<?, ?> m
                    ? (Map<String, Object>) m : Map.of();
            String providerPaymentId = (String) object.get("id");
            String failureReason = (String) object.get("failure_message");
            service.handleWebhook(providerEventId, type, providerPaymentId, failureReason, event);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Webhook handler failed", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
