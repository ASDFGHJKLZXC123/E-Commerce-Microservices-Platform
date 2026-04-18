package com.ecommerce.notification.channel;

import java.util.Map;

public interface NotificationChannel {
    String send(String recipient, String subject, String template, Map<String, Object> variables) throws Exception;
}
