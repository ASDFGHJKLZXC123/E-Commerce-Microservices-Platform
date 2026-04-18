package com.ecommerce.inventory.event;

import com.ecommerce.common.correlation.CorrelationContext;
import com.ecommerce.common.events.EventTypes;
import com.ecommerce.inventory.service.InventoryService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

@Component
public class OrderEventsConsumer {
    private static final Logger log = LoggerFactory.getLogger(OrderEventsConsumer.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final InventoryService service;

    public OrderEventsConsumer(InventoryService service) {
        this.service = service;
    }

    @KafkaListener(topics = "order-events", groupId = "inventory-service")
    public void handleOrderEvent(ConsumerRecord<String, String> record, Acknowledgment ack) {
        try {
            JsonNode envelope = MAPPER.readTree(record.value());
            String type = envelope.path("eventType").asText();
            CorrelationContext.set(envelope.path("correlationId").asText("unknown"));
            try {
                if (EventTypes.ORDER_CANCELLED.equals(type)) {
                    String orderId = envelope.path("payload").path("orderId").asText();
                    if (!orderId.isEmpty()) service.release(orderId);
                }
            } finally {
                CorrelationContext.clear();
            }
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Failed to process order event: {}", e.getMessage(), e);
        }
    }

    @KafkaListener(topics = "payment-events", groupId = "inventory-service")
    public void handlePaymentEvent(ConsumerRecord<String, String> record, Acknowledgment ack) {
        try {
            JsonNode envelope = MAPPER.readTree(record.value());
            String type = envelope.path("eventType").asText();
            CorrelationContext.set(envelope.path("correlationId").asText("unknown"));
            try {
                String orderId = envelope.path("payload").path("orderId").asText();
                if (orderId.isEmpty()) return;
                switch (type) {
                    case EventTypes.PAYMENT_SUCCEEDED -> service.confirm(orderId);
                    case EventTypes.PAYMENT_FAILED -> service.release(orderId);
                    default -> log.debug("Ignoring event type {}", type);
                }
            } finally {
                CorrelationContext.clear();
            }
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Failed to process payment event: {}", e.getMessage(), e);
        }
    }
}
