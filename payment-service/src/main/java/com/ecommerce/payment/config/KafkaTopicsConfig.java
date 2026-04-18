package com.ecommerce.payment.config;

import com.ecommerce.common.events.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class KafkaTopicsConfig {

    @Bean
    public NewTopic paymentEvents() {
        return new NewTopic(Topics.PAYMENT_EVENTS, 3, (short) 1);
    }
}
