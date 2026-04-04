package com.roadhousestrings.ecommerce_app.modules.productReview.dto;

import java.time.Instant;

import com.roadhousestrings.ecommerce_app.modules.productReview.ProductReview;

public record ProductReviewResponse(
    Long id,
    Long productId,
    Long userId,
    String userName,
    Integer rating,
    String comment,
    Instant createdAt,
    Instant updatedAt,
    long helpfulCount,
    long notHelpfulCount,
    Boolean userVote
) {
    public static ProductReviewResponse from(ProductReview r, long helpfulCount, long notHelpfulCount, Boolean userVote) {
        String displayName = r.getUser() != null 
            ? (r.getUser().getFirstName() != null ? r.getUser().getFirstName() : "Anonymous")
            : "Anonymous";
        
        return new ProductReviewResponse(
            r.getId(),
            r.getProduct() != null ? r.getProduct().getId() : null,
            r.getUser() != null ? r.getUser().getId() : null,
            displayName,
            r.getRating(),
            r.getComment(),
            r.getCreatedAt(),
            r.getUpdatedAt(),
            helpfulCount,
            notHelpfulCount,
            userVote
        );
    }

    public static ProductReviewResponse from(ProductReview r) {
        return from(r, 0, 0, null);
    }
}
