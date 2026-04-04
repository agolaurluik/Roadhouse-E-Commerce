package com.roadhousestrings.ecommerce_app.service.cart;

import com.roadhousestrings.ecommerce_app.modules.cart.Cart;
import com.roadhousestrings.ecommerce_app.modules.cart.CartItem;
import com.roadhousestrings.ecommerce_app.modules.cart.CartItemRepository;
import com.roadhousestrings.ecommerce_app.modules.cart.CartRepository;
import com.roadhousestrings.ecommerce_app.modules.cart.CartService;
import com.roadhousestrings.ecommerce_app.modules.order.OrderStockReservationService;
import com.roadhousestrings.ecommerce_app.modules.product.Product;
import com.roadhousestrings.ecommerce_app.modules.product.ProductRepository;
import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;
import com.roadhousestrings.ecommerce_app.shared.exception.custom.InsufficientStockException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Cart Service - Stock Validation Tests")
public class CartServiceStockValidationTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

        @Mock
        private OrderStockReservationService reservationService;

    @InjectMocks
    private CartService cartService;

    private Cart cart;
    private Product product;
    private User user;

    @BeforeEach
    void setup() {
        // Setup test data
        user = new User();
        user.setId(1L);
        user.setEmail("test@example.com");

        cart = new Cart();
        cart.setId(1L);
        cart.setUser(user);
        cart.setStatus(Cart.CartStatus.ACTIVE);
        cart.setCreatedAt(Instant.now());
        cart.setUpdatedAt(Instant.now());

        product = new Product();
        product.setId(1L);
        product.setName("Acoustic Guitar");
        product.setPrice(BigDecimal.valueOf(299.99));
        product.setStockQuantity(5);

        // Mock UserRepository
        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(user));

    }

    @Test
    @DisplayName("Add item to cart succeeds when stock is sufficient")
    void testAddItemSucceedsWithSufficientStock() {
        // Given
        when(cartRepository.findByUserIdAndStatusWithItems(1L, Cart.CartStatus.ACTIVE))
                .thenReturn(Optional.of(cart));
        when(productRepository.findById(1L))
                .thenReturn(Optional.of(product));
        when(reservationService.getAvailableStock(product))
                .thenAnswer(invocation -> product.getStockQuantity() != null ? product.getStockQuantity() : 0);
        when(cartItemRepository.findByCartIdAndProductId(1L, 1L))
                .thenReturn(Optional.empty());
        when(cartRepository.save(any(Cart.class)))
                .thenReturn(cart);

        // When
        Cart result = cartService.addItemForUser("test@example.com", 1L, 3);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Add item to cart throws exception when stock is insufficient")
    void testAddItemThrowsExceptionWithInsufficientStock() {
        // Given
        product.setStockQuantity(2); // Only 2 in stock
        when(cartRepository.findByUserIdAndStatusWithItems(1L, Cart.CartStatus.ACTIVE))
                .thenReturn(Optional.of(cart));
        when(productRepository.findById(1L))
                .thenReturn(Optional.of(product));
        when(reservationService.getAvailableStock(product))
                .thenAnswer(invocation -> product.getStockQuantity() != null ? product.getStockQuantity() : 0);

        // When & Then
        assertThatThrownBy(() -> cartService.addItemForUser("test@example.com", 1L, 5))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Acoustic Guitar")
                .hasMessageContaining("available 2")
                .hasMessageContaining("requested 5");
    }

    @Test
    @DisplayName("Add item to cart throws exception when item is out of stock")
    void testAddItemThrowsExceptionWhenOutOfStock() {
        // Given
        product.setStockQuantity(0); // Out of stock
        when(cartRepository.findByUserIdAndStatusWithItems(1L, Cart.CartStatus.ACTIVE))
                .thenReturn(Optional.of(cart));
        when(productRepository.findById(1L))
                .thenReturn(Optional.of(product));
        when(reservationService.getAvailableStock(product))
                .thenAnswer(invocation -> product.getStockQuantity() != null ? product.getStockQuantity() : 0);

        // When & Then
        assertThatThrownBy(() -> cartService.addItemForUser("test@example.com", 1L, 1))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Acoustic Guitar")
                .hasMessageContaining("available 0");
    }

    @Test
    @DisplayName("Update item quantity succeeds when stock is sufficient")
    void testUpdateItemQuantitySucceedsWithSufficientStock() {
        // Given
        CartItem existingItem = new CartItem();
        existingItem.setId(1L);
        existingItem.setCart(cart);
        existingItem.setProduct(product);
        existingItem.setQuantity(2);
        existingItem.setUnitPrice(BigDecimal.valueOf(299.99));

        when(cartRepository.findByUserIdAndStatusWithItems(1L, Cart.CartStatus.ACTIVE))
                .thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartIdAndProductId(1L, 1L))
                .thenReturn(Optional.of(existingItem));
        when(reservationService.getAvailableStock(product))
                .thenAnswer(invocation -> product.getStockQuantity() != null ? product.getStockQuantity() : 0);
        when(cartRepository.save(any(Cart.class)))
                .thenReturn(cart);

        // When
        Cart result = cartService.updateItemQuantityForUser("test@example.com", 1L, 4);

        // Then
        assertThat(result).isNotNull();
    }

    @Test
    @DisplayName("Update item quantity throws exception when stock is insufficient")
    void testUpdateItemQuantityThrowsExceptionWithInsufficientStock() {
        // Given
        CartItem existingItem = new CartItem();
        existingItem.setId(1L);
        existingItem.setCart(cart);
        existingItem.setProduct(product);
        existingItem.setQuantity(2);
        existingItem.setUnitPrice(BigDecimal.valueOf(299.99));

        product.setStockQuantity(3); // Only 3 in stock

        when(cartRepository.findByUserIdAndStatusWithItems(1L, Cart.CartStatus.ACTIVE))
                .thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartIdAndProductId(1L, 1L))
                .thenReturn(Optional.of(existingItem));
        when(reservationService.getAvailableStock(product))
                .thenAnswer(invocation -> product.getStockQuantity() != null ? product.getStockQuantity() : 0);

        // When & Then
        assertThatThrownBy(() -> cartService.updateItemQuantityForUser("test@example.com", 1L, 5))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Acoustic Guitar")
                .hasMessageContaining("available 3")
                .hasMessageContaining("requested 5");
    }

    @Test
    @DisplayName("Update to quantity of 0 removes item from cart without stock check")
    void testUpdateItemQuantityToZeroRemovesItem() {
        // Given
        CartItem existingItem = new CartItem();
        existingItem.setId(1L);
        existingItem.setCart(cart);
        existingItem.setProduct(product);
        existingItem.setQuantity(2);

        when(cartRepository.findByUserIdAndStatusWithItems(1L, Cart.CartStatus.ACTIVE))
                .thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartIdAndProductId(1L, 1L))
                .thenReturn(Optional.of(existingItem));
        when(cartRepository.save(any(Cart.class)))
                .thenReturn(cart);

        // When
        Cart result = cartService.updateItemQuantityForUser("test@example.com", 1L, 0);

        // Then
        assertThat(result).isNotNull();
    }

    @Test
    @DisplayName("Add item with null stock quantity defaults to 0")
    void testAddItemWithNullStockQuantity() {
        // Given
        product.setStockQuantity(null); // Null stock
        when(cartRepository.findByUserIdAndStatusWithItems(1L, Cart.CartStatus.ACTIVE))
                .thenReturn(Optional.of(cart));
        when(productRepository.findById(1L))
                .thenReturn(Optional.of(product));
        when(reservationService.getAvailableStock(product))
                .thenAnswer(invocation -> product.getStockQuantity() != null ? product.getStockQuantity() : 0);

        // When & Then
        assertThatThrownBy(() -> cartService.addItemForUser("test@example.com", 1L, 1))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Acoustic Guitar")
                .hasMessageContaining("available 0");
    }
}
