package com.ecommerce.user.config;

import com.ecommerce.common.events.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class KafkaConfig {

    @Bean
    public NewTopic userEvents() {
        return new NewTopic(Topics.USER_EVENTS, 3, (short) 1);
    }
}
