package com.ecommerce.product.dto;

import com.ecommerce.product.domain.Review;

import java.time.Instant;

public record ReviewDto(
        String id,
        String productId,
        String userId,
        int rating,
        String title,
        String body,
        boolean verified,
        int helpfulCount,
        Instant createdAt) {

    public static ReviewDto from(Review r) {
        return new ReviewDto(r.getId(), r.getProductId(), r.getUserId(),
                r.getRating(), r.getTitle(), r.getBody(),
                r.isVerified(), r.getHelpfulCount(), r.getCreatedAt());
    }
}
