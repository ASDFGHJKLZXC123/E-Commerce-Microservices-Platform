package com.ecommerce.order.dto;

import com.ecommerce.order.domain.Order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record OrderResponse(
        String orderId,
        UUID userId,
        String status,
        BigDecimal subtotal,
        BigDecimal tax,
        BigDecimal shipping,
        BigDecimal total,
        String currency,
        List<OrderItemResponse> items,
        Map<String, Object> shippingAddress,
        Instant createdAt,
        String paymentUrl) {

    public record OrderItemResponse(String sku, String name, int quantity, BigDecimal unitPrice, BigDecimal lineTotal) {}

    public static OrderResponse from(Order o) {
        var items = o.getItems().stream()
                .map(i -> new OrderItemResponse(i.getSku(), i.getName(), i.getQuantity(),
                        i.getUnitPrice(), i.getLineTotal()))
                .toList();
        return new OrderResponse(
                o.getId(), o.getUserId(), o.getStatus().name(),
                o.getSubtotal(), o.getTax(), o.getShipping(), o.getTotal(), o.getCurrency(),
                items, o.getShippingAddress(), o.getCreatedAt(),
                "/api/v1/payments/checkout/" + o.getId());
    }
}
