package com.ecommerce.order.controller;

import com.ecommerce.common.dto.PageResponse;
import com.ecommerce.common.security.AuthenticatedUser;
import com.ecommerce.order.dto.CreateOrderRequest;
import com.ecommerce.order.dto.OrderResponse;
import com.ecommerce.order.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> create(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest req) {
        UUID userId = UUID.fromString(user.userId());
        OrderResponse body = service.create(userId, idempotencyKey, req);
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @GetMapping("/user/me")
    public PageResponse<OrderResponse> myOrders(@AuthenticationPrincipal AuthenticatedUser user,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return service.listForUser(UUID.fromString(user.userId()), page, size);
    }

    @GetMapping("/{id}")
    public OrderResponse getById(@AuthenticationPrincipal AuthenticatedUser user,
                                 @PathVariable String id) {
        boolean admin = user.hasRole("ADMIN") || user.hasRole("SUPPORT");
        return service.getById(UUID.fromString(user.userId()), id, admin);
    }

    @PatchMapping("/{id}/cancel")
    public OrderResponse cancel(@AuthenticationPrincipal AuthenticatedUser user,
                                @PathVariable String id) {
        return service.cancel(UUID.fromString(user.userId()), id);
    }

    @PatchMapping("/{id}/ship")
    @PreAuthorize("hasRole('ADMIN')")
    public OrderResponse ship(@PathVariable String id) {
        return service.markShipped(id);
    }

    @PatchMapping("/{id}/deliver")
    @PreAuthorize("hasRole('ADMIN')")
    public OrderResponse deliver(@PathVariable String id) {
        return service.markDelivered(id);
    }
}
