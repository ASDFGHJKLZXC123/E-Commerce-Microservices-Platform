package com.ecommerce.product.repository;

import com.ecommerce.product.domain.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.math.BigDecimal;
import java.util.Optional;

public interface ProductRepository extends MongoRepository<Product, String> {

    Optional<Product> findBySlug(String slug);

    Page<Product> findByStatus(Product.Status status, Pageable pageable);

    Page<Product> findByStatusAndCategoryIdAndBasePriceBetween(
            Product.Status status, String categoryId, BigDecimal min, BigDecimal max, Pageable pageable);

    @Query("{ '$text': { '$search': ?0 }, 'status': 'ACTIVE' }")
    Page<Product> textSearch(String query, Pageable pageable);

    @Query("{ 'variants.sku': ?0 }")
    Optional<Product> findByVariantSku(String sku);
}
