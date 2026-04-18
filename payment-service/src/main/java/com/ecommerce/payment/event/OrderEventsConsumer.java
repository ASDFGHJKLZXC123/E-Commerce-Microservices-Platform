package com.ecommerce.payment.event;

import com.ecommerce.common.correlation.CorrelationContext;
import com.ecommerce.common.events.EventTypes;
import com.ecommerce.payment.service.PaymentService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Component
public class OrderEventsConsumer {
    private static final Logger log = LoggerFactory.getLogger(OrderEventsConsumer.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final PaymentService payments;

    public OrderEventsConsumer(PaymentService payments) {
        this.payments = payments;
    }

    @KafkaListener(topics = "order-events", groupId = "payment-service")
    public void handle(ConsumerRecord<String, String> record, Acknowledgment ack) {
        try {
            JsonNode envelope = MAPPER.readTree(record.value());
            String type = envelope.path("eventType").asText();
            CorrelationContext.set(envelope.path("correlationId").asText("unknown"));
            try {
                if (EventTypes.ORDER_CREATED.equals(type)) {
                    JsonNode payload = envelope.path("payload");
                    String orderId = payload.path("orderId").asText();
                    UUID userId = UUID.fromString(payload.path("userId").asText());
                    BigDecimal total = new BigDecimal(payload.path("total").asText("0"));
                    String currency = payload.path("currency").asText("USD");
                    payments.createCheckout(orderId, userId, total, currency);
                }
            } finally {
                CorrelationContext.clear();
            }
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Failed to process order event: {}", e.getMessage(), e);
        }
    }
}
