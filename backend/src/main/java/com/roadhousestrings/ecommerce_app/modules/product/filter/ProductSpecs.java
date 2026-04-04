package com.roadhousestrings.ecommerce_app.modules.product.filter;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

import com.roadhousestrings.ecommerce_app.modules.product.Product;


public class ProductSpecs {
    
    /**
     * Creates a specification for name search.
     * When name is provided, it only filters products (LIKE search).
     * Relevance sorting should be handled separately by ordering results.
     */
    public static Specification<Product> nameContains(String name) {
        return (root, q, cb) -> name == null || name.isBlank()
            ? null : cb.like(cb.lower(root.get("name")), "%" + name.toLowerCase() + "%");
    }
    
    /**
     * Alternative: Creates a specification that doesn't filter by name but allows
     * ordering by relevance. When you want to show ALL products but with relevant ones first.
     * This is for when name is used only for sorting, not filtering.
     */
    public static Specification<Product> noNameFilter() {
        return (root, q, cb) -> null; // No filter, all products pass
    }
    
    public static Specification<Product> priceBetween(BigDecimal min, BigDecimal max) {
        return (root, q, cb) -> {
            if (min != null && max != null) return cb.between(root.get("price"), min, max);
            if (min != null) return cb.greaterThanOrEqualTo(root.get("price"), min);
            if (max != null) return cb.lessThanOrEqualTo(root.get("price"), max);
            return null;
        };
    }
    public static Specification<Product> brandIn(List<Long> ids) {
        return (root, q, cb) -> (ids == null || ids.isEmpty()) ? null : root.get("brand").get("id").in(ids);
    }
    public static Specification<Product> categoryIn(List<Long> ids) {
        return (root, q, cb) -> (ids == null || ids.isEmpty()) ? null : root.get("category").get("id").in(ids);
    }
}