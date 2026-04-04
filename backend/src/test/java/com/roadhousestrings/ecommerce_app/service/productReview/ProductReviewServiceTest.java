package com.roadhousestrings.ecommerce_app.service.productReview;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.roadhousestrings.ecommerce_app.modules.order.OrderRepository;
import com.roadhousestrings.ecommerce_app.modules.product.Product;
import com.roadhousestrings.ecommerce_app.modules.product.ProductRepository;
import com.roadhousestrings.ecommerce_app.modules.productReview.ProductReview;
import com.roadhousestrings.ecommerce_app.modules.productReview.ProductReviewRepository;
import com.roadhousestrings.ecommerce_app.modules.productReview.ProductReviewService;
import com.roadhousestrings.ecommerce_app.modules.productReview.ReviewHelpfulnessRepository;
import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;

@ExtendWith(MockitoExtension.class)
@DisplayName("ProductReviewService purchase eligibility")
@SuppressWarnings("null")
class ProductReviewServiceTest {

    @Mock
    private ProductReviewRepository productReviewRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ReviewHelpfulnessRepository reviewHelpfulnessRepository;

    @InjectMocks
    private ProductReviewService productReviewService;

    @Test
    @DisplayName("upsertReview rejects users who have not purchased the product")
    void upsertReviewRejectsWhenUserHasNotPurchasedProduct() {
        Product product = new Product();
        product.setId(10L);

        User user = new User();
        user.setId(22L);
        user.setEmail("buyer@example.com");

        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(user));
        when(orderRepository.existsPurchasedProductByUser(eq(22L), eq(10L), anySet())).thenReturn(false);

        assertThatThrownBy(() -> productReviewService.upsertReview(10L, "buyer@example.com", 5, "Great product"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("You can only review products you have purchased.");

        verify(productReviewRepository, never()).save(anyProductReview());
    }

    @Test
    @DisplayName("upsertReview saves review when user purchased the product")
    void upsertReviewSavesWhenUserPurchasedProduct() {
        Product product = new Product();
        product.setId(10L);

        User user = new User();
        user.setId(22L);
        user.setEmail("buyer@example.com");

        ProductReview savedReview = new ProductReview();
        savedReview.setProduct(product);
        savedReview.setUser(user);
        savedReview.setRating(4);
        savedReview.setComment("Solid quality");

        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(user));
        when(orderRepository.existsPurchasedProductByUser(eq(22L), eq(10L), anySet())).thenReturn(true);
        when(productReviewRepository.findByProductIdAndUserId(10L, 22L)).thenReturn(Optional.empty());
        when(productReviewRepository.save(anyProductReview())).thenReturn(savedReview);
        when(productReviewRepository.findAverageRating(10L)).thenReturn(4.0);
        when(productReviewRepository.countByProductId(10L)).thenReturn(1L);

        ProductReview result = productReviewService.upsertReview(10L, "buyer@example.com", 4, "Solid quality");

        assertThat(result.getRating()).isEqualTo(4);
        assertThat(result.getComment()).isEqualTo("Solid quality");
        verify(productReviewRepository).save(anyProductReview());
    }

    private ProductReview anyProductReview() {
        return any(ProductReview.class);
    }
}
