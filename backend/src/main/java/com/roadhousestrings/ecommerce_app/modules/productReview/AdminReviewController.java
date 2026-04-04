package com.roadhousestrings.ecommerce_app.modules.productReview;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.roadhousestrings.ecommerce_app.modules.productReview.dto.ProductReviewResponse;

@RestController
@RequestMapping("/api/admin/reviews")
@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
public class AdminReviewController {

    private final ProductReviewService productReviewService;

    public AdminReviewController(ProductReviewService productReviewService) {
        this.productReviewService = productReviewService;
    }

    /**
     * Get all flagged reviews (negative helpful score or offensive content)
     */
    @GetMapping("/flagged")
    public ResponseEntity<List<ProductReviewResponse>> getFlaggedReviews() {
        List<ProductReviewResponse> flaggedReviews = productReviewService.getFlaggedReviews();
        return ResponseEntity.ok(flaggedReviews);
    }

    /**
     * Delete a review by ID
     */
    @DeleteMapping("/{reviewId}")
    public ResponseEntity<Void> deleteReview(@PathVariable Long reviewId) {
        productReviewService.deleteReview(reviewId);
        return ResponseEntity.noContent().build();
    }
}
