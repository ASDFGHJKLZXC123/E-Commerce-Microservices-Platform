package com.ecommerce.notification.event;

import com.ecommerce.common.correlation.CorrelationContext;
import com.ecommerce.common.events.EventTypes;
import com.ecommerce.notification.service.NotificationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

@Component
public class EventConsumer {
    private static final Logger log = LoggerFactory.getLogger(EventConsumer.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final NotificationService service;

    public EventConsumer(NotificationService service) {
        this.service = service;
    }

    @KafkaListener(topics = {"user-events", "order-events", "payment-events"},
            groupId = "notification-service")
    public void handle(ConsumerRecord<String, String> record, Acknowledgment ack) {
        try {
            JsonNode envelope = MAPPER.readTree(record.value());
            String eventId = envelope.path("eventId").asText(UUID.randomUUID().toString());
            String type = envelope.path("eventType").asText();
            CorrelationContext.set(envelope.path("correlationId").asText("unknown"));
            JsonNode payload = envelope.path("payload");

            try {
                switch (type) {
                    case EventTypes.USER_REGISTERED -> sendWelcome(eventId, payload);
                    case EventTypes.PASSWORD_RESET_REQUESTED -> sendPasswordReset(eventId, payload);
                    case EventTypes.ORDER_CREATED -> sendOrderConfirmation(eventId, payload);
                    case EventTypes.PAYMENT_SUCCEEDED -> sendPaymentReceived(eventId, payload);
                    case EventTypes.ORDER_SHIPPED -> sendShipped(eventId, payload);
                    case EventTypes.ORDER_DELIVERED -> sendDelivered(eventId, payload);
                    case EventTypes.ORDER_CANCELLED -> sendCancelled(eventId, payload);
                    default -> log.debug("Ignoring event type {}", type);
                }
            } finally {
                CorrelationContext.clear();
            }
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Failed to process notification event: {}", e.getMessage(), e);
            // don't ack — will retry
        }
    }

    private void sendWelcome(String eventId, JsonNode payload) {
        String email = payload.path("email").asText();
        String firstName = payload.path("firstName").asText("there");
        String userId = payload.path("userId").asText();
        service.deliverEmail(eventId, EventTypes.USER_REGISTERED,
                parseUuid(userId), email, "welcome",
                "Welcome to the shop!",
                Map.of("firstName", firstName));
    }

    private void sendPasswordReset(String eventId, JsonNode payload) {
        String email = payload.path("email").asText();
        String token = payload.path("token").asText();
        String userId = payload.path("userId").asText();
        service.deliverEmail(eventId, EventTypes.PASSWORD_RESET_REQUESTED,
                parseUuid(userId), email, "password-reset",
                "Reset your password",
                Map.of("resetUrl", "http://localhost:3000/reset-password?token=" + token));
    }

    private void sendOrderConfirmation(String eventId, JsonNode payload) {
        String userId = payload.path("userId").asText();
        String orderId = payload.path("orderId").asText();
        service.deliverEmail(eventId, EventTypes.ORDER_CREATED,
                parseUuid(userId), recipientFallback(payload),
                "order-confirmation", "Order confirmed: " + orderId,
                payloadToMap(payload));
    }

    private void sendPaymentReceived(String eventId, JsonNode payload) {
        String userId = payload.path("userId").asText();
        String orderId = payload.path("orderId").asText();
        service.deliverEmail(eventId, EventTypes.PAYMENT_SUCCEEDED,
                parseUuid(userId), recipientFallback(payload),
                "payment-received", "Payment received for order " + orderId,
                payloadToMap(payload));
    }

    private void sendShipped(String eventId, JsonNode payload) {
        String userId = payload.path("userId").asText();
        String orderId = payload.path("orderId").asText();
        service.deliverEmail(eventId, EventTypes.ORDER_SHIPPED,
                parseUuid(userId), recipientFallback(payload),
                "order-shipped", "Your order " + orderId + " has shipped",
                payloadToMap(payload));
    }

    private void sendDelivered(String eventId, JsonNode payload) {
        String userId = payload.path("userId").asText();
        String orderId = payload.path("orderId").asText();
        service.deliverEmail(eventId, EventTypes.ORDER_DELIVERED,
                parseUuid(userId), recipientFallback(payload),
                "order-delivered", "Your order " + orderId + " was delivered",
                payloadToMap(payload));
    }

    private void sendCancelled(String eventId, JsonNode payload) {
        String userId = payload.path("userId").asText();
        String orderId = payload.path("orderId").asText();
        service.deliverEmail(eventId, EventTypes.ORDER_CANCELLED,
                parseUuid(userId), recipientFallback(payload),
                "order-cancelled", "Your order " + orderId + " was cancelled",
                payloadToMap(payload));
    }

    private UUID parseUuid(String s) {
        try { return UUID.fromString(s); } catch (Exception e) { return null; }
    }

    private String recipientFallback(JsonNode payload) {
        String email = payload.path("email").asText(null);
        if (email != null && !email.isBlank()) return email;
        // If we don't have email in payload, fall back to synthetic dev inbox.
        return payload.path("userId").asText("user") + "@dev.local";
    }

    private Map<String, Object> payloadToMap(JsonNode payload) {
        Map<String, Object> result = new HashMap<>();
        Iterator<Map.Entry<String, JsonNode>> it = payload.fields();
        while (it.hasNext()) {
            var e = it.next();
            result.put(e.getKey(), e.getValue().asText());
        }
        return result;
    }
}
