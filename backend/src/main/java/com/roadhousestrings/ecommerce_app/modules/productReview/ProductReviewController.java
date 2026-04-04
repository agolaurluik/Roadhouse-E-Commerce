package com.roadhousestrings.ecommerce_app.modules.productReview;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.roadhousestrings.ecommerce_app.modules.productReview.dto.ProductReviewRequest;
import com.roadhousestrings.ecommerce_app.modules.productReview.dto.ProductReviewResponse;
import com.roadhousestrings.ecommerce_app.modules.productReview.dto.ReviewHelpfulnessRequest;
import com.roadhousestrings.ecommerce_app.modules.productReview.dto.ReviewHelpfulnessResponse;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/products/{productId}/reviews")
public class ProductReviewController {

    private final ProductReviewService productReviewService;
    private final UserRepository userRepository;

    public ProductReviewController(ProductReviewService productReviewService, UserRepository userRepository) {
        this.productReviewService = productReviewService;
        this.userRepository = userRepository;
    }

    @PostMapping
    public ResponseEntity<ProductReviewResponse> upsertReview(
            @PathVariable Long productId,
            @Valid @RequestBody ProductReviewRequest request,
            Authentication authentication) {
        String userEmail = authentication.getName(); // Get email from JWT token
        ProductReview review = productReviewService.upsertReview(
            productId,
            userEmail,
            request.rating(),
            request.comment()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(ProductReviewResponse.from(review, 0, 0, null));
    }

    @GetMapping
    public List<ProductReviewResponse> getReviews(
            @PathVariable Long productId,
            @RequestParam(required = false) String sortBy,
            Authentication authentication) {
        if (authentication != null && authentication.isAuthenticated()) {
            String userEmail = authentication.getName();
            Long userId = userRepository.findByEmail(userEmail).map(u -> u.getId()).orElse(null);
            if (userId != null) {
                return productReviewService.getReviewsForProduct(productId, userId, sortBy);
            }
        }
        return productReviewService.getReviewsForProduct(productId, sortBy);
    }

    @PostMapping("/{reviewId}/helpfulness")
    public ResponseEntity<ReviewHelpfulnessResponse> voteOnHelpfulness(
            @PathVariable Long productId,
            @PathVariable Long reviewId,
            @Valid @RequestBody ReviewHelpfulnessRequest request,
            Authentication authentication) {
        String userEmail = authentication.getName();
        ReviewHelpfulnessResponse response = productReviewService.voteOnReviewHelpfulness(
            reviewId,
            userEmail,
            request.isHelpful()
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{reviewId}/helpfulness")
    public ResponseEntity<ReviewHelpfulnessResponse> getHelpfulness(
            @PathVariable Long productId,
            @PathVariable Long reviewId,
            Authentication authentication) {
        Long userId = null;
        if (authentication != null && authentication.isAuthenticated()) {
            String userEmail = authentication.getName();
            userId = userRepository.findByEmail(userEmail).map(u -> u.getId()).orElse(null);
        }

        if (userId != null) {
            ReviewHelpfulnessResponse response = productReviewService.getReviewHelpfulness(reviewId, userId);
            return ResponseEntity.ok(response);
        }

        // For unauthenticated users, return counts without user vote
        ReviewHelpfulnessResponse response = productReviewService.getReviewHelpfulness(reviewId, -1L);
        return ResponseEntity.ok(response);    }
}