package com.roadhousestrings.ecommerce_app.modules.product.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.roadhousestrings.ecommerce_app.modules.product.Product;

public record ProductResponse(
        Long id,
        String name,
        String description,
        BigDecimal price,
        Integer stockQuantity,
        Long brandId,
        Long categoryId,
        String imageUrl,  // Legacy field - kept for backward compatibility
        ImageUrls images, // New field - contains URLs for all image sizes
        BigDecimal salePrice,
        BigDecimal weight,
        String dimensions,
        String specs,
        Double averageRating,
        Integer ratingCount,
        Instant createdAt
) {
    public static ProductResponse from(Product p) {
        return from(p, "/uploads", p.getStockQuantity());
    }

    public static ProductResponse from(Product p, Integer stockQuantityOverride) {
        return from(p, "/uploads", stockQuantityOverride);
    }
    
    public static ProductResponse from(Product p, String imageBaseUrl) {
        return from(p, imageBaseUrl, p.getStockQuantity());
    }

    public static ProductResponse from(Product p, String imageBaseUrl, Integer stockQuantityOverride) {
        ImageUrls imageUrls = null;
        if (p.getImageBaseFilename() != null && !p.getImageBaseFilename().isBlank()) {
            imageUrls = ImageUrls.from(p.getImageBaseFilename(), imageBaseUrl);
        }
        
        return new ProductResponse(
                p.getId(),
                p.getName(),
                p.getDescription(),
                p.getPrice(),
                stockQuantityOverride,
                p.getBrand() != null ? p.getBrand().getId() : null,
                p.getCategory() != null ? p.getCategory().getId() : null,
                p.getImageUrl(),  // Legacy field
                imageUrls,        // New multi-size images
                p.getSalePrice(),
                p.getWeight(),
                p.getDimensions(),
                p.getSpecs(),
                p.getAverageRating(),
                p.getRatingCount(),
                p.getCreatedAt()
        );
    }
}