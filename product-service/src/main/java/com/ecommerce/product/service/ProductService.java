package com.ecommerce.product.service;

import com.ecommerce.common.dto.PageResponse;
import com.ecommerce.common.exceptions.ConflictException;
import com.ecommerce.common.exceptions.NotFoundException;
import com.ecommerce.product.domain.Product;
import com.ecommerce.product.dto.CreateProductRequest;
import com.ecommerce.product.dto.CreateReviewRequest;
import com.ecommerce.product.dto.ProductDto;
import com.ecommerce.product.dto.ReviewDto;
import com.ecommerce.product.domain.Review;
import com.ecommerce.product.repository.ProductRepository;
import com.ecommerce.product.repository.ReviewRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;

@Service
public class ProductService {
    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository products;
    private final ReviewRepository reviews;

    public ProductService(ProductRepository products, ReviewRepository reviews) {
        this.products = products;
        this.reviews = reviews;
    }

    @Cacheable(value = "products", key = "#id")
    public ProductDto getById(String id) {
        Product p = products.findById(id)
                .orElseThrow(() -> new NotFoundException("Product not found: " + id));
        return ProductDto.from(p);
    }

    public ProductDto getBySlug(String slug) {
        Product p = products.findBySlug(slug)
                .orElseThrow(() -> new NotFoundException("Product not found: " + slug));
        return ProductDto.from(p);
    }

    public ProductDto getBySku(String sku) {
        Product p = products.findByVariantSku(sku)
                .orElseThrow(() -> new NotFoundException("No product for SKU: " + sku));
        return ProductDto.from(p);
    }

    public PageResponse<ProductDto> list(String category, BigDecimal minPrice, BigDecimal maxPrice,
                                         String sort, int page, int size) {
        Sort s = switch (sort == null ? "newest" : sort) {
            case "price_asc" -> Sort.by(Sort.Direction.ASC, "basePrice");
            case "price_desc" -> Sort.by(Sort.Direction.DESC, "basePrice");
            case "rating" -> Sort.by(Sort.Direction.DESC, "averageRating");
            default -> Sort.by(Sort.Direction.DESC, "createdAt");
        };
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(size, 100), s);
        Page<Product> result;
        if (category != null && !category.isBlank()) {
            BigDecimal lo = minPrice == null ? BigDecimal.ZERO : minPrice;
            BigDecimal hi = maxPrice == null ? new BigDecimal("9999999") : maxPrice;
            result = products.findByStatusAndCategoryIdAndBasePriceBetween(
                    Product.Status.ACTIVE, category, lo, hi, pageable);
        } else {
            result = products.findByStatus(Product.Status.ACTIVE, pageable);
        }
        var items = result.getContent().stream().map(ProductDto::from).toList();
        String nextCursor = result.hasNext() ? String.valueOf(page + 1) : null;
        return new PageResponse<>(items, nextCursor, result.hasNext(), result.getTotalElements());
    }

    public PageResponse<ProductDto> search(String query, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(size, 50));
        Page<Product> result = products.textSearch(query, pageable);
        var items = result.getContent().stream().map(ProductDto::from).toList();
        return new PageResponse<>(items, result.hasNext() ? String.valueOf(page + 1) : null,
                result.hasNext(), result.getTotalElements());
    }

    public ProductDto create(CreateProductRequest req) {
        if (products.findBySlug(req.slug()).isPresent()) {
            throw new ConflictException("SLUG_EXISTS", "Product slug already exists");
        }
        Product p = new Product();
        applyRequest(p, req);
        p = products.save(p);
        log.info("Created product {}", p.getId());
        return ProductDto.from(p);
    }

    @CacheEvict(value = "products", key = "#id")
    public ProductDto update(String id, CreateProductRequest req) {
        Product p = products.findById(id).orElseThrow(() -> new NotFoundException("Product not found"));
        applyRequest(p, req);
        return ProductDto.from(products.save(p));
    }

    @CacheEvict(value = "products", key = "#id")
    public void delete(String id) {
        Product p = products.findById(id).orElseThrow(() -> new NotFoundException("Product not found"));
        p.setStatus(Product.Status.ARCHIVED);
        products.save(p);
    }

    private void applyRequest(Product p, CreateProductRequest req) {
        p.setName(req.name());
        p.setSlug(req.slug());
        p.setDescription(req.description());
        p.setBasePrice(req.basePrice());
        p.setCurrency(req.currency());
        p.setCategoryId(req.categoryId());
        p.setBrand(req.brand());
        p.setTags(req.tags() == null ? new ArrayList<>() : new ArrayList<>(req.tags()));
        p.setImages(req.images() == null ? new ArrayList<>() : new ArrayList<>(req.images()));
        var variants = new ArrayList<Product.Variant>();
        if (req.variants() != null) {
            for (var v : req.variants()) {
                Product.Variant pv = new Product.Variant();
                pv.setSku(v.sku());
                pv.setAttributes(v.attributes());
                pv.setPriceDelta(v.priceDelta() == null ? BigDecimal.ZERO : v.priceDelta());
                variants.add(pv);
            }
        }
        p.setVariants(variants);
    }

    // --------- Reviews ---------

    public ReviewDto addReview(String productId, String userId, CreateReviewRequest req) {
        if (!products.existsById(productId)) {
            throw new NotFoundException("Product not found: " + productId);
        }
        if (reviews.existsByProductIdAndUserId(productId, userId)) {
            throw new ConflictException("REVIEW_EXISTS", "User already reviewed this product");
        }
        Review r = new Review();
        r.setProductId(productId);
        r.setUserId(userId);
        r.setOrderId(req.orderId());
        r.setRating(req.rating());
        r.setTitle(req.title());
        r.setBody(req.body());
        r.setVerified(req.orderId() != null && !req.orderId().isBlank());
        r = reviews.save(r);
        recalculateRating(productId);
        return ReviewDto.from(r);
    }

    public PageResponse<ReviewDto> listReviews(String productId, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(size, 50),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Review> result = reviews.findByProductId(productId, pageable);
        return new PageResponse<>(result.getContent().stream().map(ReviewDto::from).toList(),
                result.hasNext() ? String.valueOf(page + 1) : null,
                result.hasNext(), result.getTotalElements());
    }

    private void recalculateRating(String productId) {
        var all = reviews.findAllByProductId(productId);
        Product p = products.findById(productId).orElse(null);
        if (p == null) return;
        if (all.isEmpty()) {
            p.setAverageRating(0);
            p.setReviewCount(0);
        } else {
            double avg = all.stream().mapToInt(com.ecommerce.product.domain.Review::getRating)
                    .average().orElse(0);
            p.setAverageRating(Math.round(avg * 10.0) / 10.0);
            p.setReviewCount(all.size());
        }
        products.save(p);
    }
}
