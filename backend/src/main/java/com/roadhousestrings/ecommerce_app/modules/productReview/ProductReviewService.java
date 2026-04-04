package com.roadhousestrings.ecommerce_app.modules.productReview;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.roadhousestrings.ecommerce_app.modules.order.Order;
import com.roadhousestrings.ecommerce_app.modules.order.OrderRepository;
import com.roadhousestrings.ecommerce_app.modules.product.Product;
import com.roadhousestrings.ecommerce_app.modules.product.ProductRepository;
import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;
import com.roadhousestrings.ecommerce_app.modules.productReview.dto.ProductReviewResponse;
import com.roadhousestrings.ecommerce_app.modules.productReview.dto.ReviewHelpfulnessResponse;

import jakarta.annotation.PostConstruct;

@Service
public class ProductReviewService {

    private final ProductReviewRepository productReviewRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final ReviewHelpfulnessRepository reviewHelpfulnessRepository;

    private static final Set<Order.OrderStatus> REVIEW_ELIGIBLE_ORDER_STATUSES = EnumSet.of(
        Order.OrderStatus.PAYMENT_SUCCESSFUL,
        Order.OrderStatus.PROCESSING,
        Order.OrderStatus.SHIPPED,
        Order.OrderStatus.DELIVERED,
        Order.OrderStatus.REFUNDED,
        Order.OrderStatus.PARTIALLY_REFUNDED
    );

    // List of offensive words loaded from resource file
    private Set<String> offensiveWords = new HashSet<>();

    public ProductReviewService(
            ProductReviewRepository productReviewRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            OrderRepository orderRepository,
            ReviewHelpfulnessRepository reviewHelpfulnessRepository) {
        this.productReviewRepository = productReviewRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.reviewHelpfulnessRepository = reviewHelpfulnessRepository;
    }

    /**
     * Load offensive words from resource file on startup
     */
    @PostConstruct
    public void loadOffensiveWords() {
        try {
            ClassPathResource resource = new ClassPathResource("bad_words.txt");
            try (InputStream inputStream = resource.getInputStream();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream))) {
                offensiveWords = reader.lines()
                    .map(String::trim)
                    .filter(line -> !line.isEmpty())
                    .map(String::toLowerCase)
                    .collect(Collectors.toSet());
                System.out.println("Loaded " + offensiveWords.size() + " offensive words for review moderation");
            }
        } catch (IOException e) {
            System.err.println("Failed to load offensive words list: " + e.getMessage());
            // Fallback to a minimal set
            offensiveWords = new HashSet<>();
        }
    }

    @Transactional
    public ProductReview upsertReview(Long productId, String userEmail, Integer rating, String comment) {
        if (rating == null || rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5");
        }

        Product product = productRepository.findById(productId)
            .orElseThrow(() -> new NoSuchElementException("Product not found with id: " + productId));
        User user = userRepository.findByEmail(userEmail)
            .orElseThrow(() -> new NoSuchElementException("User not found with email: " + userEmail));

        boolean hasPurchasedProduct = orderRepository.existsPurchasedProductByUser(
            user.getId(),
            productId,
            REVIEW_ELIGIBLE_ORDER_STATUSES
        );
        if (!hasPurchasedProduct) {
            throw new IllegalArgumentException("You can only review products you have purchased.");
        }

        ProductReview review = productReviewRepository
            .findByProductIdAndUserId(productId, user.getId())
            .orElseGet(ProductReview::new);

        review.setProduct(product);
        review.setUser(user);
        review.setRating(rating);
        review.setComment(comment);

        ProductReview saved = productReviewRepository.save(review);
        updateProductRating(productId);
        return saved;
    }

    public List<ProductReviewResponse> getReviewsForProduct(Long productId) {
        return getReviewsForProduct(productId, (String) null);
    }

    @Transactional(readOnly = true)
    public List<ProductReviewResponse> getReviewsForProduct(Long productId, String sortBy) {
        List<ProductReviewResponse> reviews = productReviewRepository.findByProductIdWithAssociations(productId)
            .stream()
            .map(review -> {
                long helpful = reviewHelpfulnessRepository.countHelpfulByReviewId(review.getId());
                long notHelpful = reviewHelpfulnessRepository.countNotHelpfulByReviewId(review.getId());
                return ProductReviewResponse.from(review, helpful, notHelpful, null);
            })
            .toList();
        
        if ("helpful".equalsIgnoreCase(sortBy)) {
            return reviews.stream()
                .sorted((r1, r2) -> {
                    long helpfulness1 = r1.helpfulCount() - r1.notHelpfulCount();
                    long helpfulness2 = r2.helpfulCount() - r2.notHelpfulCount();
                    return Long.compare(helpfulness2, helpfulness1); // Descending order
                })
                .toList();
        }
        
        return reviews;
    }

    public List<ProductReviewResponse> getReviewsForProduct(Long productId, Long userId) {
        return getReviewsForProduct(productId, userId, (String) null);
    }

    @Transactional(readOnly = true)
    public List<ProductReviewResponse> getReviewsForProduct(Long productId, Long userId, String sortBy) {
        List<ProductReviewResponse> reviews = productReviewRepository.findByProductIdWithAssociations(productId)
            .stream()
            .map(review -> {
                long helpful = reviewHelpfulnessRepository.countHelpfulByReviewId(review.getId());
                long notHelpful = reviewHelpfulnessRepository.countNotHelpfulByReviewId(review.getId());
                ReviewHelpfulness userVote = reviewHelpfulnessRepository.findByReviewIdAndUserId(review.getId(), userId).orElse(null);
                Boolean vote = userVote != null ? userVote.getIsHelpful() : null;
                return ProductReviewResponse.from(review, helpful, notHelpful, vote);
            })
            .toList();
        
        if ("helpful".equalsIgnoreCase(sortBy)) {
            return reviews.stream()
                .sorted((r1, r2) -> {
                    long helpfulness1 = r1.helpfulCount() - r1.notHelpfulCount();
                    long helpfulness2 = r2.helpfulCount() - r2.notHelpfulCount();
                    return Long.compare(helpfulness2, helpfulness1); // Descending order
                })
                .toList();
        }
        
        return reviews;
    }

    @Transactional
    public ReviewHelpfulnessResponse voteOnReviewHelpfulness(Long reviewId, String userEmail, Boolean isHelpful) {
        ProductReview review = productReviewRepository.findById(reviewId)
            .orElseThrow(() -> new NoSuchElementException("Review not found with id: " + reviewId));
        
        User user = userRepository.findByEmail(userEmail)
            .orElseThrow(() -> new NoSuchElementException("User not found with email: " + userEmail));

        ReviewHelpfulness vote = reviewHelpfulnessRepository
            .findByReviewIdAndUserId(reviewId, user.getId())
            .orElseGet(() -> new ReviewHelpfulness(review, user, isHelpful));

        vote.setIsHelpful(isHelpful);
        reviewHelpfulnessRepository.save(vote);

        long helpful = reviewHelpfulnessRepository.countHelpfulByReviewId(reviewId);
        long notHelpful = reviewHelpfulnessRepository.countNotHelpfulByReviewId(reviewId);

        return new ReviewHelpfulnessResponse(reviewId, helpful, notHelpful, isHelpful);
    }

    @Transactional(readOnly = true)
    public ReviewHelpfulnessResponse getReviewHelpfulness(Long reviewId, Long userId) {
        long helpful = reviewHelpfulnessRepository.countHelpfulByReviewId(reviewId);
        long notHelpful = reviewHelpfulnessRepository.countNotHelpfulByReviewId(reviewId);
        
        ReviewHelpfulness vote = reviewHelpfulnessRepository.findByReviewIdAndUserId(reviewId, userId).orElse(null);
        Boolean userVote = vote != null ? vote.getIsHelpful() : null;

        return new ReviewHelpfulnessResponse(reviewId, helpful, notHelpful, userVote);
    }

    private void updateProductRating(Long productId) {
        Double avg = productReviewRepository.findAverageRating(productId);
        long count = productReviewRepository.countByProductId(productId);

        Product product = productRepository.findById(productId)
            .orElseThrow(() -> new NoSuchElementException("Product not found with id: " + productId));

        product.setAverageRating(avg == null ? 0.0 : avg);
        product.setRatingCount((int) count);
        productRepository.save(product);
    }

    // Admin methods
    
    /**
     * Check if a comment contains offensive words using word boundary matching
     */
    private boolean containsOffensiveWords(String comment) {
        if (comment == null || comment.isEmpty()) {
            return false;
        }
        
        String lowerComment = comment.toLowerCase();
        
        // Check each offensive word with word boundaries to avoid false positives
        for (String word : offensiveWords) {
            // Use word boundaries (\b) to match complete words only
            String pattern = "\\b" + Pattern.quote(word) + "\\b";
            if (Pattern.compile(pattern).matcher(lowerComment).find()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Get all flagged reviews (negative helpful score or contains offensive words)
     */
    @Transactional(readOnly = true)
    public List<ProductReviewResponse> getFlaggedReviews() {
        List<ProductReview> allReviews = productReviewRepository.findAllWithAssociations();
        
        return allReviews.stream()
            .map(review -> {
                long helpful = reviewHelpfulnessRepository.countHelpfulByReviewId(review.getId());
                long notHelpful = reviewHelpfulnessRepository.countNotHelpfulByReviewId(review.getId());
                long helpfulScore = helpful - notHelpful;
                
                return new Object() {
                    final ProductReview reviewData = review;
                    final long score = helpfulScore;
                    final ProductReviewResponse response = ProductReviewResponse.from(reviewData, helpful, notHelpful, null);
                };
            })
            .filter(item -> item.score < 0 || containsOffensiveWords(item.reviewData.getComment()))
            .map(item -> item.response)
            .collect(Collectors.toList());
    }

    /**
     * Delete a review by ID (admin only)
     */
    @Transactional
    public void deleteReview(Long reviewId) {
        ProductReview review = productReviewRepository.findByIdWithAssociations(reviewId)
            .orElseThrow(() -> new NoSuchElementException("Review not found with id: " + reviewId));
        
        Long productId = review.getProduct().getId();
        
        // Delete associated helpfulness votes first
        reviewHelpfulnessRepository.deleteByReviewId(reviewId);
        
        // Delete the review
        productReviewRepository.delete(review);
        
        // Update product rating
        updateProductRating(productId);
    }
}
