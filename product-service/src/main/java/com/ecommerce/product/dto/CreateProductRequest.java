package com.ecommerce.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record CreateProductRequest(
        @NotBlank String name,
        @NotBlank String slug,
        String description,
        @NotNull @Positive BigDecimal basePrice,
        @NotBlank String currency,
        String categoryId,
        String brand,
        List<Variant> variants,
        List<String> images,
        List<String> tags) {

    public record Variant(
            @NotBlank String sku,
            Map<String, String> attributes,
            BigDecimal priceDelta) {}
}
