package com.roadhousestrings.ecommerce_app.service.cart;

import com.roadhousestrings.ecommerce_app.modules.cart.Cart;
import com.roadhousestrings.ecommerce_app.modules.cart.CartItemRepository;
import com.roadhousestrings.ecommerce_app.modules.cart.CartRepository;
import com.roadhousestrings.ecommerce_app.modules.cart.CartService;
import com.roadhousestrings.ecommerce_app.modules.order.OrderStockReservationService;
import com.roadhousestrings.ecommerce_app.modules.product.ProductRepository;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Cart Service - Guest Cart Expiry Tests")
class CartServiceGuestExpiryTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private OrderStockReservationService reservationService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CartService cartService;

    @Test
    @DisplayName("Guest cart older than 7 days is deleted and recreated on access")
    void expiredGuestCartIsDeletedAndRecreated() {
        Cart expired = new Cart();
        expired.setId(1L);
        expired.setStatus(Cart.CartStatus.ACTIVE);
        expired.setUpdatedAt(Instant.now().minusSeconds(8L * 24L * 60L * 60L));

        Cart recreated = new Cart();
        recreated.setId(2L);
        recreated.setStatus(Cart.CartStatus.ACTIVE);
        recreated.setUpdatedAt(Instant.now());

        when(cartRepository.findByGuestTokenHashAndStatusWithItems(anyString(), any(Cart.CartStatus.class)))
                .thenReturn(Optional.of(expired));
        when(cartRepository.save(any(Cart.class))).thenReturn(recreated);

        Cart result = cartService.getOrCreateActiveCartForGuest("guest-token-123");

        assertThat(result.getId()).isEqualTo(2L);
        verify(cartRepository).delete(expired);
        verify(cartRepository).save(any(Cart.class));
    }

    @Test
    @DisplayName("Recent guest cart is reused")
    void recentGuestCartIsReused() {
        Cart active = new Cart();
        active.setId(11L);
        active.setStatus(Cart.CartStatus.ACTIVE);
        active.setUpdatedAt(Instant.now().minusSeconds(2L * 24L * 60L * 60L));

        when(cartRepository.findByGuestTokenHashAndStatusWithItems(anyString(), any(Cart.CartStatus.class)))
                .thenReturn(Optional.of(active));

        Cart result = cartService.getOrCreateActiveCartForGuest("guest-token-keep");

        assertThat(result.getId()).isEqualTo(11L);
        verify(cartRepository, never()).delete(any(Cart.class));
        verify(cartRepository, never()).save(any(Cart.class));
    }

    @Test
    @DisplayName("Scheduled cleanup removes guest carts inactive for over 7 days")
    void scheduledCleanupRemovesExpiredGuestCarts() {
        Cart expiredOne = new Cart();
        expiredOne.setId(21L);
        Cart expiredTwo = new Cart();
        expiredTwo.setId(22L);

        when(cartRepository.findByStatusAndUserIsNullAndUpdatedAtBefore(any(Cart.CartStatus.class), any(Instant.class)))
                .thenReturn(List.of(expiredOne, expiredTwo));

        cartService.cleanupExpiredGuestCarts();

        verify(cartRepository).deleteAll(List.of(expiredOne, expiredTwo));
    }
}
