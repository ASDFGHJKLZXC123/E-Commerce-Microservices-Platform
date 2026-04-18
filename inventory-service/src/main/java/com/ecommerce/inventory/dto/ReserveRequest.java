package com.ecommerce.inventory.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record ReserveRequest(
        @NotBlank String orderId,
        @NotEmpty List<@Valid Item> items,
        int reservationTtlSeconds) {

    public record Item(@NotBlank String sku, @Min(1) int quantity) {}
}
