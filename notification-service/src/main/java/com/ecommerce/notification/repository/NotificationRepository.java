package com.ecommerce.notification.repository;

import com.ecommerce.notification.domain.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    Optional<Notification> findByEventIdAndChannel(String eventId, Notification.Channel channel);
}
