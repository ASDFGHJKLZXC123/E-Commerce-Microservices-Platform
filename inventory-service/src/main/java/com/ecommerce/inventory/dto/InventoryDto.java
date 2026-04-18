package com.ecommerce.inventory.dto;

import com.ecommerce.inventory.domain.Inventory;

public record InventoryDto(String sku, String productId, int availableQty, int reservedQty) {
    public static InventoryDto from(Inventory i) {
        return new InventoryDto(i.getSku(), i.getProductId(), i.getAvailableQty(), i.getReservedQty());
    }
}
