package com.ecommerce.inventory.controller;

import com.ecommerce.inventory.dto.*;
import com.ecommerce.inventory.service.InventoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryController {

    private final InventoryService service;

    public InventoryController(InventoryService service) {
        this.service = service;
    }

    @GetMapping("/{sku}")
    public InventoryDto get(@PathVariable String sku) {
        return service.getBySku(sku);
    }

    @PostMapping("/reserve")
    public ReserveResponse reserve(@Valid @RequestBody ReserveRequest req) {
        return service.reserve(req);
    }

    @PostMapping("/release")
    public ResponseEntity<Void> release(@Valid @RequestBody ReleaseRequest req) {
        service.release(req.orderId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/adjust")
    @PreAuthorize("hasRole('ADMIN')")
    public InventoryDto adjust(@Valid @RequestBody AdjustRequest req,
                                @RequestHeader(value = "X-User-Email", required = false) String email) {
        return service.adjust(req, email);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<InventoryDto> create(@RequestBody Map<String, Object> body) {
        String sku = (String) body.get("sku");
        String productId = (String) body.get("productId");
        int qty = (int) body.getOrDefault("quantity", 0);
        return ResponseEntity.status(HttpStatus.CREATED).body(service.upsert(sku, productId, qty));
    }
}
