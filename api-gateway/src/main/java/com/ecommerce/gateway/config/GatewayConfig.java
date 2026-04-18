package com.ecommerce.gateway.config;

import com.ecommerce.common.security.GatewayHeaders;
import com.ecommerce.common.security.JwtProperties;
import com.ecommerce.common.security.JwtService;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import reactor.core.publisher.Mono;

@Configuration
public class GatewayConfig {

    @Bean
    public JwtService jwtService(JwtProperties props) {
        return new JwtService(props);
    }

    @Bean
    @Primary
    public KeyResolver userKeyResolver() {
        return exchange -> Mono.justOrEmpty(
                exchange.getRequest().getHeaders().getFirst(GatewayHeaders.USER_ID))
                .switchIfEmpty(Mono.just("anonymous"));
    }

    @Bean
    public KeyResolver ipKeyResolver() {
        return exchange -> Mono.justOrEmpty(
                        exchange.getRequest().getRemoteAddress() == null
                                ? null
                                : exchange.getRequest().getRemoteAddress().getAddress().getHostAddress())
                .switchIfEmpty(Mono.just("unknown-ip"));
    }
}
