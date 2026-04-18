package com.ecommerce.order.event;

import com.ecommerce.common.correlation.CorrelationContext;
import com.ecommerce.common.events.EventTypes;
import com.ecommerce.order.service.OrderService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

@Component
public class PaymentEventsConsumer {
    private static final Logger log = LoggerFactory.getLogger(PaymentEventsConsumer.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final OrderService orders;

    public PaymentEventsConsumer(OrderService orders) {
        this.orders = orders;
    }

    @KafkaListener(topics = "payment-events", groupId = "order-service")
    public void handle(ConsumerRecord<String, String> record, Acknowledgment ack) {
        try {
            JsonNode envelope = MAPPER.readTree(record.value());
            String type = envelope.path("eventType").asText();
            CorrelationContext.set(envelope.path("correlationId").asText("unknown"));
            try {
                String orderId = envelope.path("payload").path("orderId").asText();
                if (orderId.isEmpty()) return;
                switch (type) {
                    case EventTypes.PAYMENT_SUCCEEDED -> orders.markPaid(orderId);
                    case EventTypes.PAYMENT_FAILED -> orders.markFailed(orderId,
                            envelope.path("payload").path("failureReason").asText("Payment failed"));
                    case EventTypes.PAYMENT_REFUNDED -> orders.markRefunded(orderId);
                    default -> log.debug("Unhandled payment event: {}", type);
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
