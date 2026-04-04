package com.roadhousestrings.ecommerce_app.service.order;

import com.roadhousestrings.ecommerce_app.modules.cart.Cart;
import com.roadhousestrings.ecommerce_app.modules.cart.CartItem;
import com.roadhousestrings.ecommerce_app.modules.cart.CartService;
import com.roadhousestrings.ecommerce_app.modules.order.Order;
import com.roadhousestrings.ecommerce_app.modules.order.OrderItemRepository;
import com.roadhousestrings.ecommerce_app.modules.order.OrderRepository;
import com.roadhousestrings.ecommerce_app.modules.order.OrderService;
import com.roadhousestrings.ecommerce_app.modules.order.OrderStockReservationService;
import com.roadhousestrings.ecommerce_app.modules.order.ShippingService;
import com.roadhousestrings.ecommerce_app.modules.order.dto.AddressRequest;
import com.roadhousestrings.ecommerce_app.modules.order.dto.CheckoutRequest;
import com.roadhousestrings.ecommerce_app.modules.order.dto.ShippingOptionResponse;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment.PaymentProvider;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment.PaymentStatus;
import com.roadhousestrings.ecommerce_app.modules.payment.PaymentRepository;
import com.roadhousestrings.ecommerce_app.modules.product.Product;
import com.roadhousestrings.ecommerce_app.modules.product.ProductRepository;
import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;
import com.roadhousestrings.ecommerce_app.shared.utils.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Order Service - Checkout Flow and Calculation Tests")
class OrderServiceCheckoutFlowTest {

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
    private OrderItemRepository orderItemRepository;

    @Mock
    private OrderStockReservationService reservationService;

    @Mock
    private ShippingService shippingService;

    @Mock
    private EmailService emailService;

    @InjectMocks
    private OrderService orderService;

    private CheckoutRequest checkoutRequest;
    private ShippingOptionResponse shippingOption;

    @BeforeEach
    void setUp() {
        checkoutRequest = new CheckoutRequest();
        checkoutRequest.setEmail("guest@example.com");
        checkoutRequest.setFirstName("Guest");
        checkoutRequest.setLastName("Buyer");
        checkoutRequest.setPhone("+12025550123");
        checkoutRequest.setShippingAddress(validAddress());
        checkoutRequest.setShippingOptionId("ship-standard");
        checkoutRequest.setPaymentProvider(PaymentProvider.STRIPE);

        shippingOption = new ShippingOptionResponse(
                "ship-standard",
                "Standard",
                "3-5 business days",
                new BigDecimal("9.99"),
                "USD"
        );
    }

    @Test
    @DisplayName("Guest checkout requires guest token")
    void checkoutGuestRequiresGuestToken() {
        when(shippingService.getOption("ship-standard")).thenReturn(shippingOption);

        assertThatThrownBy(() -> orderService.checkout(checkoutRequest, " ", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Guest token is required for guest checkout");
    }

    @Test
    @DisplayName("Authenticated checkout fails when active cart is empty")
    void checkoutFailsWhenAuthenticatedCartIsEmpty() {
        User user = new User();
        user.setEmail("member@example.com");

        Cart emptyCart = new Cart();
        emptyCart.setUser(user);
        emptyCart.setItems(new ArrayList<>());

        when(shippingService.getOption("ship-standard")).thenReturn(shippingOption);
        when(userRepository.findByEmail("member@example.com")).thenReturn(Optional.of(user));
        when(cartService.getOrCreateActiveCartForUserEmail("member@example.com")).thenReturn(emptyCart);

        assertThatThrownBy(() -> orderService.checkout(checkoutRequest, null, "member@example.com"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Cart is empty");

        verify(orderRepository, never()).save(any(Order.class));
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    @DisplayName("Checkout calculates subtotal total and payment amount from cart and shipping")
    void checkoutCalculatesTotalsAndPaymentAmount() {
        Cart guestCart = guestCartWithItems("guest-token-hash-abc");

        when(shippingService.getOption("ship-standard")).thenReturn(shippingOption);
        when(cartService.getOrCreateActiveCartForGuest("guest-token-123")).thenReturn(guestCart);
        when(reservationService.getAvailableStockForCart(any(Product.class), any(Cart.class))).thenReturn(999);
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(101L);
            order.setOrderNumber("ORD-CALC-101");
            return order;
        });
        when(reservationService.reserveForOrder(any(Order.class))).thenReturn(Instant.parse("2026-03-26T10:15:30Z"));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = orderService.checkout(checkoutRequest, "guest-token-123", null);

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(orderCaptor.capture());
        Order savedOrder = orderCaptor.getValue();

        assertThat(savedOrder.getSubtotal()).isEqualByComparingTo(new BigDecimal("44.97"));
        assertThat(savedOrder.getShippingCost()).isEqualByComparingTo(new BigDecimal("9.99"));
        assertThat(savedOrder.getTotal()).isEqualByComparingTo(new BigDecimal("54.96"));
        assertThat(savedOrder.getItems()).hasSize(2);

        ArgumentCaptor<Payment> paymentCaptor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(paymentCaptor.capture());
        Payment savedPayment = paymentCaptor.getValue();

        assertThat(savedPayment.getAmount()).isEqualByComparingTo(new BigDecimal("54.96"));
        assertThat(savedPayment.getCurrency()).isEqualTo("USD");
        assertThat(savedPayment.getStatus()).isEqualTo(PaymentStatus.PENDING);

        assertThat(response.getOrderId()).isEqualTo(101L);
        assertThat(response.getOrderNumber()).isEqualTo("ORD-CALC-101");
    }

    @Test
    @DisplayName("Checkout with authenticated user persists user email and updated phone")
    void checkoutAuthenticatedUserPersistsUserDetails() {
        User user = new User();
        user.setId(7L);
        user.setEmail("member@example.com");
        user.setPhone("+12025550000");

        checkoutRequest.setEmail("ignored-for-auth@example.com");
        checkoutRequest.setPhone("+12025558888");

        Cart userCart = userCartWithItems(user);

        when(shippingService.getOption("ship-standard")).thenReturn(shippingOption);
        when(userRepository.findByEmail("member@example.com")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(cartService.getOrCreateActiveCartForUserEmail("member@example.com")).thenReturn(userCart);
        when(reservationService.getAvailableStockForCart(any(Product.class), any(Cart.class))).thenReturn(999);
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(202L);
            order.setOrderNumber("ORD-AUTH-202");
            return order;
        });
        when(reservationService.reserveForOrder(any(Order.class))).thenReturn(Instant.parse("2026-03-26T11:30:00Z"));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        orderService.checkout(checkoutRequest, null, "member@example.com");

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getPhone()).isEqualTo("+12025558888");

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(orderCaptor.capture());
        Order savedOrder = orderCaptor.getValue();

        assertThat(savedOrder.getUser()).isSameAs(user);
        assertThat(savedOrder.getEmail()).isEqualTo("member@example.com");
        assertThat(savedOrder.getGuestToken()).isNull();
        assertThat(savedOrder.getGuestTokenHash()).isNull();
    }

    @Test
    @DisplayName("Authenticated checkout fails when user is not found")
    void checkoutFailsWhenAuthenticatedUserNotFound() {
        when(shippingService.getOption("ship-standard")).thenReturn(shippingOption);
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.checkout(checkoutRequest, null, "missing@example.com"))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("User not found with email: missing@example.com");

        verify(cartService, never()).getOrCreateActiveCartForUserEmail(any(String.class));
    }

    private AddressRequest validAddress() {
        AddressRequest address = new AddressRequest();
        address.setLine1("123 Test St");
        address.setLine2("Suite 4");
        address.setCity("Springfield");
        address.setRegion("IL");
        address.setPostalCode("62701");
        address.setCountry("US");
        return address;
    }

    private Cart guestCartWithItems(String guestTokenHash) {
        Cart cart = new Cart();
        cart.setGuestToken("guest-token-123");
        cart.setGuestTokenHash(guestTokenHash);
        cart.setStatus(Cart.CartStatus.ACTIVE);

        Product picks = new Product();
        picks.setId(11L);
        picks.setName("Guitar Picks Pack");
        picks.setStockQuantity(1000);

        CartItem item1 = new CartItem();
        item1.setProduct(picks);
        item1.setQuantity(3);
        item1.setUnitPrice(new BigDecimal("4.99"));

        Product strap = new Product();
        strap.setId(12L);
        strap.setName("Guitar Strap");
        strap.setStockQuantity(1000);

        CartItem item2 = new CartItem();
        item2.setProduct(strap);
        item2.setQuantity(2);
        item2.setUnitPrice(new BigDecimal("15.00"));

        List<CartItem> items = new ArrayList<>();
        items.add(item1);
        items.add(item2);
        cart.setItems(items);

        return cart;
    }

    private Cart userCartWithItems(User user) {
        Cart cart = new Cart();
        cart.setUser(user);
        cart.setStatus(Cart.CartStatus.ACTIVE);

        Product strings = new Product();
        strings.setId(21L);
        strings.setName("Electric Strings");
        strings.setStockQuantity(1000);

        CartItem item = new CartItem();
        item.setProduct(strings);
        item.setQuantity(1);
        item.setUnitPrice(new BigDecimal("19.99"));

        List<CartItem> items = new ArrayList<>();
        items.add(item);
        cart.setItems(items);

        return cart;
    }
}
