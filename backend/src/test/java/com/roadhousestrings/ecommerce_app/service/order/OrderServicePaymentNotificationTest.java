package com.roadhousestrings.ecommerce_app.service.order;

import com.roadhousestrings.ecommerce_app.modules.order.Order;
import com.roadhousestrings.ecommerce_app.modules.order.OrderItemRepository;
import com.roadhousestrings.ecommerce_app.modules.order.OrderRepository;
import com.roadhousestrings.ecommerce_app.modules.order.OrderService;
import com.roadhousestrings.ecommerce_app.modules.order.OrderStockReservationService;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment;
import com.roadhousestrings.ecommerce_app.modules.payment.PaymentRepository;
import com.roadhousestrings.ecommerce_app.modules.product.Product;
import com.roadhousestrings.ecommerce_app.modules.product.ProductRepository;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;
import com.roadhousestrings.ecommerce_app.shared.messaging.PaymentEventReceipt;
import com.roadhousestrings.ecommerce_app.shared.messaging.PaymentEventReceiptRepository;
import com.roadhousestrings.ecommerce_app.shared.messaging.PaymentStatusEvent;
import com.roadhousestrings.ecommerce_app.shared.utils.EmailService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Order Service - Payment Notification Tests")
class OrderServicePaymentNotificationTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private com.roadhousestrings.ecommerce_app.modules.cart.CartService cartService;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private OrderItemRepository orderItemRepository;

    @Mock
    private OrderStockReservationService reservationService;

    @Mock
    private com.roadhousestrings.ecommerce_app.modules.order.ShippingService shippingService;

    @Mock
    private EmailService emailService;

    @Mock
    private PaymentEventReceiptRepository paymentEventReceiptRepository;

    @InjectMocks
    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService.setPaymentEventReceiptRepository(paymentEventReceiptRepository);
    }

    @Test
    @DisplayName("Payment failure status email includes failure reason")
    void paymentFailureEmailIncludesFailureReason() {
        Order order = new Order();
        order.setId(10L);
        order.setOrderNumber("ORD-FAIL-10");
        order.setEmail("buyer@example.com");
        order.setFirstName("Buyer");
        order.setTotal(new BigDecimal("54.96"));
        order.setShippingOptionName("Standard");
        order.setShippingEta("3-5 business days");

        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setStatus(Payment.PaymentStatus.PENDING);
        payment.setFailureReason("Card declined by issuer");

        when(orderRepository.findById(10L)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrderId(10L)).thenReturn(Optional.of(payment));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PaymentStatusEvent event = new PaymentStatusEvent(10L, Payment.PaymentStatus.FAILURE, Payment.PaymentProvider.STRIPE);

        orderService.handlePaymentStatusEvent(event);

        ArgumentCaptor<java.util.Map<String, Object>> varsCaptor = ArgumentCaptor.forClass(java.util.Map.class);
        verify(emailService).sendHtmlEmail(
                org.mockito.ArgumentMatchers.eq("buyer@example.com"),
                org.mockito.ArgumentMatchers.eq("Order Status Update"),
                org.mockito.ArgumentMatchers.eq("email/order-status-update"),
                varsCaptor.capture()
        );

        assertThat(varsCaptor.getValue().get("status")).isEqualTo(Order.OrderStatus.PAYMENT_FAILED);
        assertThat(varsCaptor.getValue().get("failureReason")).isEqualTo("Card declined by issuer");
    }

        @Test
        @DisplayName("Duplicate refunded event restores stock only once")
        void duplicateRefundedEventRestoresStockOnlyOnce() {
        Product product = new Product();
        product.setId(99L);
        product.setName("Stratocaster");
        product.setStockQuantity(10);

        com.roadhousestrings.ecommerce_app.modules.order.OrderItem item =
            new com.roadhousestrings.ecommerce_app.modules.order.OrderItem();
        item.setId(5L);
        item.setProduct(product);
        item.setQuantity(2);
        item.setUnitPrice(new BigDecimal("499.99"));
        item.setProductName("Stratocaster");

        Order order = new Order();
        order.setId(20L);
        order.setOrderNumber("ORD-REF-20");
        order.setEmail("buyer@example.com");
        order.setFirstName("Buyer");
        order.setTotal(new BigDecimal("999.98"));
        order.setShippingOptionName("Standard");
        order.setShippingEta("3-5 business days");
        order.setStatus(Order.OrderStatus.PAYMENT_SUCCESSFUL);
        order.addItem(item);

        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setStatus(Payment.PaymentStatus.SUCCESS);
        payment.setProvider(Payment.PaymentProvider.STRIPE);
        payment.setPaymentIntentId("pi_ref_123");

        PaymentStatusEvent duplicateEvent =
            new PaymentStatusEvent(20L, Payment.PaymentStatus.REFUNDED, Payment.PaymentProvider.STRIPE, "pi_ref_123");

        when(orderRepository.findById(20L)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrderId(20L)).thenReturn(Optional.of(payment));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(paymentEventReceiptRepository.save(any(PaymentEventReceipt.class)))
            .thenReturn(new PaymentEventReceipt(duplicateEvent.getEventId(), 20L, Payment.PaymentStatus.REFUNDED.name()))
            .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint"));

        orderService.handlePaymentStatusEvent(duplicateEvent);
        orderService.handlePaymentStatusEvent(duplicateEvent);

        assertThat(order.getStatus()).isEqualTo(Order.OrderStatus.REFUNDED);
        assertThat(payment.getStatus()).isEqualTo(Payment.PaymentStatus.REFUNDED);
        assertThat(product.getStockQuantity()).isEqualTo(12);

        verify(productRepository, times(1)).save(product);
        verify(orderRepository, times(1)).save(order);
        verify(paymentRepository, times(1)).save(payment);
        verify(emailService, times(1)).sendHtmlEmail(
            org.mockito.ArgumentMatchers.eq("buyer@example.com"),
            org.mockito.ArgumentMatchers.eq("Order Status Update"),
            org.mockito.ArgumentMatchers.eq("email/order-status-update"),
            org.mockito.ArgumentMatchers.anyMap());
        verify(paymentEventReceiptRepository, times(2)).save(any(PaymentEventReceipt.class));
        }

        @Test
        @DisplayName("Duplicate success event decrements stock only once")
        void duplicateSuccessEventDecrementsStockOnlyOnce() {
        Product product = new Product();
        product.setId(100L);
        product.setName("Telecaster");
        product.setStockQuantity(10);

        com.roadhousestrings.ecommerce_app.modules.order.OrderItem item =
            new com.roadhousestrings.ecommerce_app.modules.order.OrderItem();
        item.setId(6L);
        item.setProduct(product);
        item.setQuantity(2);
        item.setUnitPrice(new BigDecimal("799.99"));
        item.setProductName("Telecaster");

        Order order = new Order();
        order.setId(21L);
        order.setOrderNumber("ORD-SUCC-21");
        order.setEmail("buyer@example.com");
        order.setFirstName("Buyer");
        order.setTotal(new BigDecimal("1599.98"));
        order.setShippingOptionName("Express");
        order.setShippingEta("1-2 business days");
        order.setStatus(Order.OrderStatus.PENDING_PAYMENT);
        order.addItem(item);

        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setStatus(Payment.PaymentStatus.PENDING);
        payment.setProvider(Payment.PaymentProvider.STRIPE);
        payment.setPaymentIntentId("pi_succ_123");

        PaymentStatusEvent duplicateEvent =
            new PaymentStatusEvent(21L, Payment.PaymentStatus.SUCCESS, Payment.PaymentProvider.STRIPE, "pi_succ_123");

        when(orderRepository.findById(21L)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrderId(21L)).thenReturn(Optional.of(payment));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(reservationService.consumeForOrder(order)).thenReturn(true);
        when(paymentEventReceiptRepository.save(any(PaymentEventReceipt.class)))
            .thenReturn(new PaymentEventReceipt(duplicateEvent.getEventId(), 21L, Payment.PaymentStatus.SUCCESS.name()))
            .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint"));

        orderService.handlePaymentStatusEvent(duplicateEvent);
        orderService.handlePaymentStatusEvent(duplicateEvent);

        assertThat(order.getStatus()).isEqualTo(Order.OrderStatus.PAYMENT_SUCCESSFUL);
        assertThat(payment.getStatus()).isEqualTo(Payment.PaymentStatus.SUCCESS);
        assertThat(product.getStockQuantity()).isEqualTo(8);

        verify(reservationService, times(1)).consumeForOrder(order);
        verify(productRepository, times(1)).save(product);
        verify(orderRepository, times(1)).save(order);
        verify(paymentRepository, times(1)).save(payment);
        verify(emailService, times(1)).sendHtmlEmail(
            org.mockito.ArgumentMatchers.eq("buyer@example.com"),
            org.mockito.ArgumentMatchers.eq("Order Status Update"),
            org.mockito.ArgumentMatchers.eq("email/order-status-update"),
            org.mockito.ArgumentMatchers.anyMap());
        verify(paymentEventReceiptRepository, times(2)).save(any(PaymentEventReceipt.class));
        }
}
