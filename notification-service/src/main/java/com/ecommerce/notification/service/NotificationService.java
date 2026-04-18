package com.ecommerce.notification.service;

import com.ecommerce.notification.channel.EmailChannel;
import com.ecommerce.notification.domain.Notification;
import com.ecommerce.notification.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository repo;
    private final EmailChannel email;
    private final StringRedisTemplate redis;

    public NotificationService(NotificationRepository repo, EmailChannel email, StringRedisTemplate redis) {
        this.repo = repo;
        this.email = email;
        this.redis = redis;
    }

    /**
     * Deliver a notification. Idempotent by (eventId, channel).
     */
    @Transactional
    public void deliverEmail(String eventId, String eventType, UUID userId,
                             String recipient, String template,
                             String subject, Map<String, Object> variables) {
        String dedupKey = "notif:sent:" + eventId + ":" + Notification.Channel.EMAIL;
        Boolean fresh = redis.opsForValue().setIfAbsent(dedupKey, "1", Duration.ofHours(24));
        if (!Boolean.TRUE.equals(fresh)) {
            log.info("Notification {} already sent (dedup hit)", eventId);
            return;
        }

        Notification n = new Notification();
        n.setUserId(userId);
        n.setEventId(eventId);
        n.setEventType(eventType);
        n.setChannel(Notification.Channel.EMAIL);
        n.setRecipient(recipient);
        n.setTemplate(template);
        n.setStatus(Notification.Status.PENDING);
        try {
            n = repo.save(n);
        } catch (DataIntegrityViolationException e) {
            // already persisted by a concurrent consumer
            log.info("Notification {} persisted concurrently", eventId);
            return;
        }

        try {
            String providerId = email.send(recipient, subject, template, variables);
            n.setProviderId(providerId);
            n.setStatus(Notification.Status.SENT);
            n.setSentAt(Instant.now());
            repo.save(n);
            log.info("Sent email to {} for event {}", recipient, eventId);
        } catch (Exception e) {
            log.error("Failed to send email for event {}: {}", eventId, e.getMessage());
            n.setStatus(Notification.Status.FAILED);
            n.setLastError(e.getMessage());
            n.setAttemptCount(n.getAttemptCount() + 1);
            repo.save(n);
            // Clear dedup key so retry can run
            redis.delete(dedupKey);
            throw new RuntimeException("Email send failed", e);
        }
    }
}
