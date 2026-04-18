package com.ecommerce.inventory.dto;

import com.ecommerce.common.exceptions.BusinessException;
import org.springframework.http.HttpStatus;

import java.util.List;

public class InsufficientStockException extends BusinessException {

    private final List<Unavailable> unavailableItems;

    public InsufficientStockException(List<Unavailable> unavailableItems) {
        super(HttpStatus.CONFLICT, "INSUFFICIENT_STOCK",
                "Insufficient stock for one or more items");
        this.unavailableItems = unavailableItems;
    }

    public List<Unavailable> getUnavailableItems() { return unavailableItems; }

    public record Unavailable(String sku, int requested, int available) {}
}
