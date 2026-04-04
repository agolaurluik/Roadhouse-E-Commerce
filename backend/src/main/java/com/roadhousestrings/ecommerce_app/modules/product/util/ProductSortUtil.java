package com.roadhousestrings.ecommerce_app.modules.product.util;

import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Direction;

public class ProductSortUtil {
    
    public static Sort getSortFromString(String sortBy) {
        if (sortBy == null || sortBy.isBlank() || sortBy.equals("default")) {
            return Sort.by(Direction.DESC, "id"); // Default sort by id descending
        }
        
        return switch (sortBy) {
            case "rating" -> Sort.by(Direction.DESC, "averageRating")
                    .and(Sort.by(Direction.DESC, "ratingCount"));
            case "price-asc" -> Sort.by(Direction.ASC, "price");
            case "price-desc" -> Sort.by(Direction.DESC, "price");
            case "newest" -> Sort.by(Direction.DESC, "createdAt");
            case "name-relevance" -> Sort.by(Direction.ASC, "name"); // Will be handled differently in specs
            default -> Sort.by(Direction.DESC, "id");
        };
    }
}
