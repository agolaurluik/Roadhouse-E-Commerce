package com.roadhousestrings.ecommerce_app.modules.productReview.dto;

public record ReviewHelpfulnessResponse(
    Long reviewId,
    long helpfulCount,
    long notHelpfulCount,
    Boolean userVote // null if user hasn't voted, true if helpful, false if not helpful
) {
}
