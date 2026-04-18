package com.ecommerce.product.repository;

import com.ecommerce.product.domain.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ReviewRepository extends MongoRepository<Review, String> {
    Page<Review> findByProductId(String productId, Pageable pageable);

    boolean existsByProductIdAndUserId(String productId, String userId);

    long countByProductId(String productId);

    java.util.List<Review> findAllByProductId(String productId);
}
