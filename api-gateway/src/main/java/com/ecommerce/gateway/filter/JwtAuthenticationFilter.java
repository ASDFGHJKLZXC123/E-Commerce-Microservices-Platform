package com.ecommerce.gateway.filter;

import com.ecommerce.common.correlation.CorrelationContext;
import com.ecommerce.common.security.GatewayHeaders;
import com.ecommerce.common.security.JwtService;
import io.jsonwebtoken.Claims;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {
    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    /**
     * Paths that bypass JWT validation. Webhook endpoints have their own
     * signature-based auth; product reads are public.
     */
    private static final List<String> PUBLIC_PATH_PREFIXES = List.of(
            "/api/v1/users/register",
            "/api/v1/users/login",
            "/api/v1/users/refresh",
            "/api/v1/users/password/",
            "/api/v1/payments/webhooks/",
            "/api/v1/inventory/reserve",
            "/api/v1/inventory/release",
            "/actuator/",
            "/swagger-ui",
            "/v3/api-docs",
            "/fallback/"
    );

    private static final Set<String> PUBLIC_GET_PREFIXES = Set.of(
            "/api/v1/products",
            "/api/v1/categories",
            "/api/v1/inventory"
    );

    private final JwtService jwt;

    public JwtAuthenticationFilter(JwtService jwt) {
        this.jwt = jwt;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        String method = request.getMethod() == null ? "" : request.getMethod().name();

        // Correlation ID propagation
        String correlationId = request.getHeaders().getFirst(CorrelationContext.HEADER);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }
        final String cid = correlationId;

        if (isPublic(path, method)) {
            exchange = exchange.mutate()
                    .request(r -> r.headers(h -> h.set(CorrelationContext.HEADER, cid)))
                    .build();
            exchange.getResponse().getHeaders().set(CorrelationContext.HEADER, cid);
            return chain.filter(exchange);
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return unauthorized(exchange, "MISSING_TOKEN");
        }
        String token = authHeader.substring(7).trim();

        try {
            Claims claims = jwt.parse(token);
            if (!jwt.isAccessToken(claims)) {
                return unauthorized(exchange, "NOT_ACCESS_TOKEN");
            }
            String userId = claims.getSubject();
            String email = JwtService.email(claims);
            List<String> roles = JwtService.roles(claims);

            var mutated = exchange.mutate()
                    .request(r -> r.headers(h -> {
                        h.set(GatewayHeaders.USER_ID, userId);
                        if (email != null) h.set(GatewayHeaders.USER_EMAIL, email);
                        h.set(GatewayHeaders.USER_ROLES, String.join(",", roles));
                        h.set(CorrelationContext.HEADER, cid);
                    }))
                    .build();
            mutated.getResponse().getHeaders().set(CorrelationContext.HEADER, cid);
            return chain.filter(mutated);
        } catch (Exception e) {
            log.debug("JWT validation failed: {}", e.getMessage());
            return unauthorized(exchange, "TOKEN_INVALID");
        }
    }

    private boolean isPublic(String path, String method) {
        if (PUBLIC_PATH_PREFIXES.stream().anyMatch(path::startsWith)) return true;
        if ("GET".equalsIgnoreCase(method) || "OPTIONS".equalsIgnoreCase(method)) {
            return PUBLIC_GET_PREFIXES.stream().anyMatch(path::startsWith);
        }
        return false;
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String code) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        exchange.getResponse().getHeaders().set("WWW-Authenticate", "Bearer");
        byte[] body = ("{\"error\":\"" + code + "\"}").getBytes(StandardCharsets.UTF_8);
        return exchange.getResponse()
                .writeWith(Mono.just(exchange.getResponse().bufferFactory().wrap(body)));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
