package com.ecommerce.inventory.config;

import com.ecommerce.common.events.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class KafkaTopicsConfig {

    @Bean
    public NewTopic inventoryEvents() {
        return new NewTopic(Topics.INVENTORY_EVENTS, 3, (short) 1);
    }
}
