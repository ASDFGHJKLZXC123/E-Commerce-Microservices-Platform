package com.ecommerce.product.controller;

import com.ecommerce.common.dto.PageResponse;
import com.ecommerce.common.security.AuthenticatedUser;
import com.ecommerce.product.dto.CreateProductRequest;
import com.ecommerce.product.dto.CreateReviewRequest;
import com.ecommerce.product.dto.ProductDto;
import com.ecommerce.product.dto.ReviewDto;
import com.ecommerce.product.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<ProductDto> list(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(category, minPrice, maxPrice, sort, page, size);
    }

    @GetMapping("/search")
    public PageResponse<ProductDto> search(@RequestParam String q,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return service.search(q, page, size);
    }

    @GetMapping("/{id}")
    public ProductDto getById(@PathVariable String id) {
        return service.getById(id);
    }

    @GetMapping("/slug/{slug}")
    public ProductDto getBySlug(@PathVariable String slug) {
        return service.getBySlug(slug);
    }

    @GetMapping("/sku/{sku}")
    public ProductDto getBySku(@PathVariable String sku) {
        return service.getBySku(sku);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ProductDto> create(@Valid @RequestBody CreateProductRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ProductDto update(@PathVariable String id, @Valid @RequestBody CreateProductRequest req) {
        return service.update(id, req);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/reviews")
    public PageResponse<ReviewDto> listReviews(@PathVariable String id,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        return service.listReviews(id, page, size);
    }

    @PostMapping("/{id}/reviews")
    public ResponseEntity<ReviewDto> addReview(@PathVariable String id,
                                               @AuthenticationPrincipal AuthenticatedUser user,
                                               @Valid @RequestBody CreateReviewRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.addReview(id, user.userId(), req));
    }
}
