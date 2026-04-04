package com.roadhousestrings.ecommerce_app.modules.product;

import java.math.BigDecimal;
import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.roadhousestrings.ecommerce_app.modules.brand.Brand;
import com.roadhousestrings.ecommerce_app.modules.category.Category;

import jakarta.persistence.*;

@Entity
@JsonIgnoreProperties({ "hibernateLazyInitializer", "handler" })
public class Product {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private Long version;
    @Column(nullable = false)
    private String name;
    @Column(nullable = false)
    private String description;

    //Apparaently BigDecimal is better for money values, Double can introduce rounding errors
    @Column(nullable = false)
    private BigDecimal price;
    @Column(nullable = false)
    private Integer stockQuantity;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "brand_id", nullable = false)
    private Brand brand;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    // Legacy field - kept for backward compatibility
    private String imageUrl;
    
    // Base filename for multi-size images (e.g., "abc-123-def")
    // Actual files will be: abc-123-def_thumb.jpg, abc-123-def_medium.jpg, abc-123-def_large.jpg
    private String imageBaseFilename;
    
    private BigDecimal salePrice;

    private BigDecimal weight;

    private String dimensions;

    @JdbcTypeCode(SqlTypes.JSON)
    private String specs;

    @Column(nullable = false)
    private Double averageRating = 0.0;

    @Column(nullable = false)
    private Integer ratingCount = 0;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    public Product() {
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (updatedAt == null) {
            updatedAt = createdAt;
        }
        ensureSpecsIsValid();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
        ensureSpecsIsValid();
    }

    private void ensureSpecsIsValid() {
        // Ensure specs is either null or a valid JSON object/string
        if (specs != null && specs.isBlank()) {
            this.specs = null;
        }
    }

    // Getters and Setters

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public Integer getStockQuantity() {
        return stockQuantity;
    }

    public void setStockQuantity(Integer stockQuantity) {
        this.stockQuantity = stockQuantity;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public Brand getBrand() {
        return brand;
    }
    public void setBrand(Brand brand) {
        this.brand = brand;
    }
    public String getImageUrl() {
        return imageUrl;
    }
    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }
    
    public String getImageBaseFilename() {
        return imageBaseFilename;
    }
    public void setImageBaseFilename(String imageBaseFilename) {
        this.imageBaseFilename = imageBaseFilename;
    }
    
    public BigDecimal getSalePrice() {
        return salePrice;
    }
    public void setSalePrice(BigDecimal salePrice) {
        this.salePrice = salePrice;
    }
    public BigDecimal getWeight() {
        return weight;
    }
    public void setWeight(BigDecimal weight) {
        this.weight = weight;
    }   
    public String getDimensions() {
        return dimensions;
    }
    public void setDimensions(String dimensions) {
        this.dimensions = dimensions;
    }

    public String getSpecs() {
        return specs;
    }

    public void setSpecs(String specs) {
        // Ensure specs is either null or a valid JSON string
        // Never set empty strings or whitespace for jsonb column
        if (specs == null || specs.isBlank()) {
            this.specs = null;
        } else {
            this.specs = specs;
        }
    }

    public Double getAverageRating() {
        return averageRating;
    }

    public void setAverageRating(Double averageRating) {
        this.averageRating = averageRating;
    }

    public Integer getRatingCount() {
        return ratingCount;
    }

    public void setRatingCount(Integer ratingCount) {
        this.ratingCount = ratingCount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

}