package com.roadhousestrings.ecommerce_app.modules.order;

import java.time.Instant;

import org.springframework.data.jpa.domain.Specification;

import com.roadhousestrings.ecommerce_app.shared.security.SensitiveDataProtection;

public class OrderSpecifications {

    private OrderSpecifications() {
    }

    public static Specification<Order> hasUserId(Long userId) {
        return (root, query, cb) -> cb.equal(root.get("user").get("id"), userId);
    }

    public static Specification<Order> hasEmail(String email) {
        return (root, query, cb) -> cb.equal(root.get("emailLookupHash"),
                SensitiveDataProtection.emailLookupHash(email));
    }

    public static Specification<Order> hasStatus(Order.OrderStatus status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Order> createdAfter(Instant from) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), from);
    }

    public static Specification<Order> createdBefore(Instant to) {
        return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("createdAt"), to);
    }

    /**
     * Search across order number, email, first name, and last name (case-insensitive LIKE).
     */
    public static Specification<Order> searchByKeyword(String keyword) {
        return (root, query, cb) -> {
            String pattern = "%" + keyword.toLowerCase() + "%";
            return cb.or(
                cb.like(cb.lower(root.get("orderNumber")), pattern),
                cb.like(cb.lower(root.get("email")), pattern),
                cb.like(cb.lower(root.get("firstName")), pattern),
                cb.like(cb.lower(root.get("lastName")), pattern)
            );
        };
    }
}
