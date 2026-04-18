package com.ecommerce.product.dto;

import com.ecommerce.product.domain.Product;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ProductDto(
        String id,
        String name,
        String slug,
        String description,
        BigDecimal basePrice,
        String currency,
        String categoryId,
        String brand,
        List<VariantDto> variants,
        List<String> images,
        List<String> tags,
        double averageRating,
        int reviewCount,
        String status,
        Instant createdAt) {

    public record VariantDto(String sku, java.util.Map<String, String> attributes, BigDecimal priceDelta) {
        public static VariantDto from(Product.Variant v) {
            return new VariantDto(v.getSku(), v.getAttributes(), v.getPriceDelta());
        }
    }

    public static ProductDto from(Product p) {
        return new ProductDto(
                p.getId(), p.getName(), p.getSlug(), p.getDescription(),
                p.getBasePrice(), p.getCurrency(), p.getCategoryId(), p.getBrand(),
                p.getVariants() == null ? List.of() :
                        p.getVariants().stream().map(VariantDto::from).toList(),
                p.getImages(), p.getTags(),
                p.getAverageRating(), p.getReviewCount(),
                p.getStatus() == null ? null : p.getStatus().name(),
                p.getCreatedAt());
    }
}
