package com.ecommerce.payment.event;

import com.ecommerce.common.correlation.CorrelationContext;
import com.ecommerce.common.events.EventEnvelope;
import com.ecommerce.common.events.Topics;
import com.ecommerce.payment.domain.Payment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class PaymentEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(PaymentEventPublisher.class);
    private final KafkaTemplate<String, Object> kafka;

    public PaymentEventPublisher(KafkaTemplate<String, Object> kafka) {
        this.kafka = kafka;
    }

    public void publish(String eventType, Payment p) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("paymentId", p.getId());
        payload.put("orderId", p.getOrderId());
        payload.put("userId", p.getUserId().toString());
        payload.put("amount", p.getAmount());
        payload.put("currency", p.getCurrency());
        payload.put("status", p.getStatus().name());
        if (p.getFailureReason() != null) payload.put("failureReason", p.getFailureReason());

        EventEnvelope<Map<String, Object>> env = EventEnvelope.of(
                eventType, p.getOrderId(), CorrelationContext.get(), payload);
        kafka.send(Topics.PAYMENT_EVENTS, p.getOrderId(), env);
        log.info("Published {} for order {}", eventType, p.getOrderId());
    }
}
