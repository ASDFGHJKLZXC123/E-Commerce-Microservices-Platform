package com.ecommerce.product.domain;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.index.TextIndexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Document(collection = "products")
public class Product implements Serializable {

    public enum Status { ACTIVE, HIDDEN, ARCHIVED }

    @Id
    private String id;

    @TextIndexed(weight = 5)
    private String name;

    @Indexed(unique = true)
    private String slug;

    @TextIndexed
    private String description;

    private BigDecimal basePrice;
    private String currency;

    @Indexed
    private String categoryId;

    private String brand;

    private List<Variant> variants = new ArrayList<>();
    private List<String> images = new ArrayList<>();

    @TextIndexed
    private List<String> tags = new ArrayList<>();

    private double averageRating;
    private int reviewCount;

    @Indexed
    private Status status = Status.ACTIVE;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;

    public static class Variant implements Serializable {
        private String sku;
        private java.util.Map<String, String> attributes;
        private BigDecimal priceDelta = BigDecimal.ZERO;

        public String getSku() { return sku; }
        public void setSku(String sku) { this.sku = sku; }
        public java.util.Map<String, String> getAttributes() { return attributes; }
        public void setAttributes(java.util.Map<String, String> attributes) { this.attributes = attributes; }
        public BigDecimal getPriceDelta() { return priceDelta; }
        public void setPriceDelta(BigDecimal priceDelta) { this.priceDelta = priceDelta; }
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getBasePrice() { return basePrice; }
    public void setBasePrice(BigDecimal basePrice) { this.basePrice = basePrice; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }
    public List<Variant> getVariants() { return variants; }
    public void setVariants(List<Variant> variants) { this.variants = variants; }
    public List<String> getImages() { return images; }
    public void setImages(List<String> images) { this.images = images; }
    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags; }
    public double getAverageRating() { return averageRating; }
    public void setAverageRating(double averageRating) { this.averageRating = averageRating; }
    public int getReviewCount() { return reviewCount; }
    public void setReviewCount(int reviewCount) { this.reviewCount = reviewCount; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
