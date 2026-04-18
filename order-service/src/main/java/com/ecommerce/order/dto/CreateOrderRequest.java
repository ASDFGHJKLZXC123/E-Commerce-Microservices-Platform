package com.ecommerce.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.Map;

public record CreateOrderRequest(
        @NotEmpty List<@Valid Item> items,
        @NotBlank String shippingAddressId,
        String paymentMethodId,
        Map<String, Object> shippingAddress) {

    public record Item(@NotBlank String sku, @Min(1) int quantity) {}
}
