package com.ecommerce.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@FeignClient(name = "product-service", fallback = ProductClient.Fallback.class)
public interface ProductClient {

    @GetMapping("/api/v1/products/{id}")
    ProductResponse getProduct(@PathVariable("id") String id);

    @GetMapping("/api/v1/products/sku/{sku}")
    ProductResponse getProductBySku(@PathVariable("sku") String sku);

    record ProductResponse(
            String id,
            String name,
            String slug,
            BigDecimal basePrice,
            String currency,
            List<Variant> variants) {

        public record Variant(String sku, Map<String, String> attributes, BigDecimal priceDelta) {}
    }

    class Fallback implements ProductClient {
        @Override
        public ProductResponse getProduct(String id) {
            throw new ProductLookupException("Product service unavailable for id=" + id);
        }
        @Override
        public ProductResponse getProductBySku(String sku) {
            throw new ProductLookupException("Product service unavailable for sku=" + sku);
        }
    }

    class ProductLookupException extends RuntimeException {
        public ProductLookupException(String msg) { super(msg); }
    }
}
