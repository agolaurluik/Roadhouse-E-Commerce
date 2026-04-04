package com.roadhousestrings.ecommerce_app.service.order;

import com.roadhousestrings.ecommerce_app.modules.cart.Cart;
import com.roadhousestrings.ecommerce_app.modules.cart.CartItem;
import com.roadhousestrings.ecommerce_app.modules.cart.CartService;
import com.roadhousestrings.ecommerce_app.modules.order.Order;
import com.roadhousestrings.ecommerce_app.modules.order.OrderRepository;
import com.roadhousestrings.ecommerce_app.modules.order.OrderService;
import com.roadhousestrings.ecommerce_app.modules.order.OrderStockReservationService;
import com.roadhousestrings.ecommerce_app.modules.order.dto.AddressRequest;
import com.roadhousestrings.ecommerce_app.modules.order.dto.CheckoutRequest;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment;
import com.roadhousestrings.ecommerce_app.modules.payment.PaymentRepository;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment.PaymentProvider;
import com.roadhousestrings.ecommerce_app.modules.product.Product;
import com.roadhousestrings.ecommerce_app.modules.product.ProductRepository;
import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;
import com.roadhousestrings.ecommerce_app.shared.exception.custom.InsufficientStockException;
import com.roadhousestrings.ecommerce_app.modules.order.ShippingService;
import com.roadhousestrings.ecommerce_app.modules.order.dto.ShippingOptionResponse;
import com.roadhousestrings.ecommerce_app.shared.messaging.PaymentStatusPublisher;
import com.roadhousestrings.ecommerce_app.shared.utils.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Order Service - Stock Validation at Checkout Tests")
public class OrderServiceStockValidationTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CartService cartService;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private ProductRepository productRepository;

        @Mock
        private OrderStockReservationService reservationService;

    @Mock
    private ShippingService shippingService;

    @Mock
    private EmailService emailService;

    @Mock
    private PaymentStatusPublisher paymentStatusPublisher;

    @InjectMocks
    private OrderService orderService;

    private User user;
    private Cart cart;
    private Product product;
    private CheckoutRequest checkoutRequest;
    private AddressRequest addressRequest;

    @BeforeEach
    void setup() {
        // Setup user
        user = new User();
        user.setId(1L);
        user.setEmail("test@example.com");

        // Setup address
        addressRequest = new AddressRequest();
        addressRequest.setLine1("123 Main St");
        addressRequest.setCity("Springfield");
        addressRequest.setRegion("IL");
        addressRequest.setPostalCode("62701");
        addressRequest.setCountry("USA");

        // Setup product
        product = new Product();
        product.setId(1L);
        product.setName("Electric Guitar");
        product.setPrice(BigDecimal.valueOf(599.99));
        product.setStockQuantity(10);

        // Setup cart with items
        cart = new Cart();
        cart.setId(1L);
        cart.setUser(user);
        cart.setStatus(Cart.CartStatus.ACTIVE);

        CartItem cartItem = new CartItem();
        cartItem.setId(1L);
        cartItem.setCart(cart);
        cartItem.setProduct(product);
        cartItem.setQuantity(3);
        cartItem.setUnitPrice(BigDecimal.valueOf(599.99));

        List<CartItem> items = new ArrayList<>();
        items.add(cartItem);
        cart.setItems(items);

        // Setup checkout request
        checkoutRequest = new CheckoutRequest();
        checkoutRequest.setFirstName("John");
        checkoutRequest.setLastName("Doe");
        checkoutRequest.setEmail("test@example.com");
        checkoutRequest.setPhone("123-456-7890");
        checkoutRequest.setShippingAddress(addressRequest);
        checkoutRequest.setShippingOptionId("1");
        checkoutRequest.setPaymentProvider(PaymentProvider.STRIPE);

        when(reservationService.getAvailableStockForCart(product, cart))
                .thenAnswer(invocation -> product.getStockQuantity() != null ? product.getStockQuantity() : 0);
    }

    @Test
    @DisplayName("Checkout succeeds when all items have sufficient stock")
    void testCheckoutSucceedsWithSufficientStock() {
        // Given
        ShippingOptionResponse shippingOption = new ShippingOptionResponse("1", "Standard", "5-7 days", 
                BigDecimal.valueOf(10.00), "USD");
        
        when(shippingService.getOption("1"))
                .thenReturn(shippingOption);
        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(user));
        when(cartService.getOrCreateActiveCartForUserEmail("test@example.com"))
                .thenReturn(cart);
        when(reservationService.reserveForOrder(any(Order.class)))
                .thenReturn(Instant.now());
        when(orderRepository.save(any(Order.class)))
                .thenAnswer(inv -> {
                    Order order = inv.getArgument(0);
                    order.setId(1L);
                    order.setOrderNumber("ORD-001");
                    return order;
                });
        when(paymentRepository.save(any(Payment.class)))
                .thenReturn(new Payment());

        // When
        var result = orderService.checkout(checkoutRequest, null, "test@example.com");

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getOrderNumber()).isEqualTo("ORD-001");
    }

    @Test
    @DisplayName("Checkout throws exception when product has insufficient stock")
    void testCheckoutThrowsExceptionWithInsufficientStock() {
        // Given
        product.setStockQuantity(2); // Only 2 in stock, but requesting 3
        
        ShippingOptionResponse shippingOption = new ShippingOptionResponse("1", "Standard", "5-7 days", 
                BigDecimal.valueOf(10.00), "USD");
        
        when(shippingService.getOption("1"))
                .thenReturn(shippingOption);
        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(user));
        when(cartService.getOrCreateActiveCartForUserEmail("test@example.com"))
                .thenReturn(cart);

        // When & Then
        assertThatThrownBy(() -> orderService.checkout(checkoutRequest, null, "test@example.com"))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Electric Guitar")
                .hasMessageContaining("available 2")
                .hasMessageContaining("requested 3");
    }

    @Test
    @DisplayName("Checkout throws exception when product is out of stock")
    void testCheckoutThrowsExceptionWhenOutOfStock() {
        // Given
        product.setStockQuantity(0); // Out of stock
        
        ShippingOptionResponse shippingOption = new ShippingOptionResponse("1", "Standard", "5-7 days", 
                BigDecimal.valueOf(10.00), "USD");
        
        when(shippingService.getOption("1"))
                .thenReturn(shippingOption);
        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(user));
        when(cartService.getOrCreateActiveCartForUserEmail("test@example.com"))
                .thenReturn(cart);

        // When & Then
        assertThatThrownBy(() -> orderService.checkout(checkoutRequest, null, "test@example.com"))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Electric Guitar")
                .hasMessageContaining("available 0");
    }

    @Test
    @DisplayName("Checkout throws exception when multiple items have stock issues")
    void testCheckoutThrowsExceptionWithMultipleItemsOutOfStock() {
        // Given
        Product product2 = new Product();
        product2.setId(2L);
        product2.setName("Bass Guitar");
        product2.setPrice(BigDecimal.valueOf(699.99));
        product2.setStockQuantity(0); // Out of stock

        CartItem cartItem2 = new CartItem();
        cartItem2.setId(2L);
        cartItem2.setCart(cart);
        cartItem2.setProduct(product2);
        cartItem2.setQuantity(1);
        cartItem2.setUnitPrice(BigDecimal.valueOf(699.99));

        cart.getItems().add(cartItem2);

        ShippingOptionResponse shippingOption = new ShippingOptionResponse("1", "Standard", "5-7 days", 
                BigDecimal.valueOf(10.00), "USD");
        
        when(shippingService.getOption("1"))
                .thenReturn(shippingOption);
        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(user));
        when(cartService.getOrCreateActiveCartForUserEmail("test@example.com"))
                .thenReturn(cart);

        // When & Then
        assertThatThrownBy(() -> orderService.checkout(checkoutRequest, null, "test@example.com"))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Bass Guitar")
                .hasMessageContaining("available 0")
                .hasMessageContaining("requested 1");
    }

    @Test
    @DisplayName("Checkout with null stock quantity defaults to 0 and throws exception")
    void testCheckoutWithNullStockQuantity() {
        // Given
        product.setStockQuantity(null); // Null stock
        
        ShippingOptionResponse shippingOption = new ShippingOptionResponse("1", "Standard", "5-7 days", 
                BigDecimal.valueOf(10.00), "USD");
        
        when(shippingService.getOption("1"))
                .thenReturn(shippingOption);
        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(user));
        when(cartService.getOrCreateActiveCartForUserEmail("test@example.com"))
                .thenReturn(cart);

        // When & Then
        assertThatThrownBy(() -> orderService.checkout(checkoutRequest, null, "test@example.com"))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Electric Guitar")
                .hasMessageContaining("available 0");
    }
}
