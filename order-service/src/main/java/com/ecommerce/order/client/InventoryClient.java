package com.ecommerce.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@FeignClient(name = "inventory-service", fallback = InventoryClient.Fallback.class)
public interface InventoryClient {

    @PostMapping("/api/v1/inventory/reserve")
    ReserveResponse reserve(@RequestBody ReserveRequest req);

    @PostMapping("/api/v1/inventory/release")
    Map<String, Object> release(@RequestBody Map<String, String> req);

    record ReserveRequest(String orderId, List<Item> items, int reservationTtlSeconds) {
        public record Item(String sku, int quantity) {}
    }

    record ReserveResponse(String reservationId, String orderId, String status, Instant expiresAt) {}

    class Fallback implements InventoryClient {
        @Override
        public ReserveResponse reserve(ReserveRequest req) {
            throw new InventoryUnavailableException("Inventory service unavailable");
        }
        @Override
        public Map<String, Object> release(Map<String, String> req) {
            throw new InventoryUnavailableException("Inventory service unavailable");
        }
    }

    class InventoryUnavailableException extends RuntimeException {
        public InventoryUnavailableException(String msg) { super(msg); }
    }
}
