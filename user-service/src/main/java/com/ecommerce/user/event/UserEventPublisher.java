package com.ecommerce.user.event;

import com.ecommerce.common.correlation.CorrelationContext;
import com.ecommerce.common.events.EventEnvelope;
import com.ecommerce.common.events.EventTypes;
import com.ecommerce.common.events.Topics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class UserEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(UserEventPublisher.class);
    private final KafkaTemplate<String, Object> kafka;

    public UserEventPublisher(KafkaTemplate<String, Object> kafka) {
        this.kafka = kafka;
    }

    public void publishUserRegistered(String userId, String email, String firstName) {
        var payload = Map.of("userId", userId, "email", email, "firstName", firstName);
        var envelope = EventEnvelope.of(EventTypes.USER_REGISTERED, userId, CorrelationContext.get(), payload);
        kafka.send(Topics.USER_EVENTS, userId, envelope);
        log.info("Published UserRegistered event for {}", userId);
    }

    public void publishPasswordResetRequested(String userId, String email, String token) {
        var payload = Map.of("userId", userId, "email", email, "token", token);
        var envelope = EventEnvelope.of(EventTypes.PASSWORD_RESET_REQUESTED, userId,
                CorrelationContext.get(), payload);
        kafka.send(Topics.USER_EVENTS, userId, envelope);
        log.info("Published PasswordResetRequested event for {}", userId);
    }
}
