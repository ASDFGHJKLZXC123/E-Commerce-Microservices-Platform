package com.ecommerce.order.outbox;

import com.ecommerce.common.events.EventEnvelope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Poll the event_outbox table and publish pending rows to Kafka. At most one
 * instance polls at a time, guarded by a Redis lock so scaling the service
 * doesn't duplicate events.
 */
@Component
public class OutboxPublisher {
    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final String LOCK_KEY = "order-service:outbox:lock";
    private static final String INSTANCE_ID = UUID.randomUUID().toString();

    private final EventOutboxRepository outbox;
    private final KafkaTemplate<String, Object> kafka;
    private final StringRedisTemplate redis;
    private final int batchSize;

    public OutboxPublisher(EventOutboxRepository outbox,
                           KafkaTemplate<String, Object> kafka,
                           StringRedisTemplate redis,
                           @Value("${order.outbox.batch-size:50}") int batchSize) {
        this.outbox = outbox;
        this.kafka = kafka;
        this.redis = redis;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${order.outbox.poller-interval-ms:1000}")
    public void poll() {
        Boolean acquired = redis.opsForValue().setIfAbsent(
                LOCK_KEY, INSTANCE_ID, Duration.ofSeconds(5));
        if (!Boolean.TRUE.equals(acquired)) {
            return;
        }
        try {
            publishBatch();
        } catch (Exception e) {
            log.error("Outbox poll failed: {}", e.getMessage(), e);
        } finally {
            // best-effort release (only if we still own it)
            String owner = redis.opsForValue().get(LOCK_KEY);
            if (INSTANCE_ID.equals(owner)) {
                redis.delete(LOCK_KEY);
            }
        }
    }

    @Transactional
    public void publishBatch() {
        List<EventOutbox> pending = outbox.findUnpublished(PageRequest.of(0, batchSize));
        if (pending.isEmpty()) return;

        for (EventOutbox row : pending) {
            try {
                EventEnvelope<Object> env = new EventEnvelope<>(
                        UUID.randomUUID().toString(),
                        row.getEventType(),
                        Instant.now(),
                        row.getAggregateId(),
                        row.getCorrelationId(),
                        row.getPayload());
                kafka.send(row.getTopic(), row.getAggregateId(), env)
                        .get(2, TimeUnit.SECONDS);
                row.setPublished(true);
                row.setPublishedAt(Instant.now());
                outbox.save(row);
            } catch (Exception e) {
                log.error("Failed to publish outbox event id={} type={}: {}",
                        row.getId(), row.getEventType(), e.getMessage());
                // leave published=false for retry
            }
        }
        log.debug("Outbox published {} events", pending.size());
    }
}
