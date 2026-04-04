package com.roadhousestrings.ecommerce_app.service.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.roadhousestrings.ecommerce_app.modules.order.Order;
import com.roadhousestrings.ecommerce_app.modules.order.OrderRepository;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment.PaymentProvider;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment.PaymentStatus;
import com.roadhousestrings.ecommerce_app.modules.payment.PaymentRepository;
import com.roadhousestrings.ecommerce_app.modules.payment.PaymentService;
import com.roadhousestrings.ecommerce_app.modules.payment.RefundRepository;
import com.roadhousestrings.ecommerce_app.modules.payment.dto.PaymentConfirmRequest;
import com.roadhousestrings.ecommerce_app.shared.messaging.PaymentStatusPublisher;
import com.roadhousestrings.ecommerce_app.shared.security.SensitiveDataProtection;

@ExtendWith(MockitoExtension.class)
@DisplayName("PaymentService Idempotency Tests")
class PaymentServiceIdempotencyTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private RefundRepository refundRepository;

    @Mock
    private PaymentStatusPublisher paymentStatusPublisher;

    @InjectMocks
    private PaymentService paymentService;

    @Test
    @DisplayName("confirmPayment is no-op when already successful and retried with same intent")
    void confirmPaymentAlreadySuccessfulRetryNoOp() {
        Payment payment = buildPayment(10L, 101L, PaymentStatus.SUCCESS, "pi_same");
        PaymentConfirmRequest request = buildRequest(101L, PaymentStatus.SUCCESS, "pi_same");

        when(paymentRepository.findByOrderIdForUpdate(101L)).thenReturn(Optional.of(payment));
        when(paymentRepository.findByPaymentIntentLookupHash(hash("pi_same"))).thenReturn(Optional.of(payment));

        Payment result = paymentService.confirmPayment(request);

        assertThat(result.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(result.getPaymentIntentId()).isEqualTo("pi_same");

        verify(paymentRepository, never()).save(org.mockito.ArgumentMatchers.<Payment>any());
        verify(paymentStatusPublisher, never()).publish(any());
    }

    @Test
    @DisplayName("confirmPayment updates and publishes once on first success")
    void confirmPaymentFirstSuccessPublishesOnce() {
        Payment payment = buildPayment(11L, 202L, PaymentStatus.PENDING, null);
        PaymentConfirmRequest request = buildRequest(202L, PaymentStatus.SUCCESS, "pi_new");

        when(paymentRepository.findByOrderIdForUpdate(202L)).thenReturn(Optional.of(payment));
        when(paymentRepository.findByPaymentIntentLookupHash(hash("pi_new"))).thenReturn(Optional.empty());
        when(paymentRepository.save(org.mockito.ArgumentMatchers.<Payment>any())).thenAnswer(inv -> inv.getArgument(0));

        Payment result = paymentService.confirmPayment(request);

        assertThat(result.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(result.getPaymentIntentId()).isEqualTo("pi_new");

        verify(paymentRepository, times(1)).save(org.mockito.ArgumentMatchers.<Payment>any());
        verify(paymentStatusPublisher, times(1)).publish(any());
    }

    @Test
    @DisplayName("confirmPayment rejects intent already linked to another order")
    void confirmPaymentRejectsPaymentIntentCollision() {
        Payment currentOrderPayment = buildPayment(12L, 303L, PaymentStatus.PENDING, null);
        Payment otherOrderPayment = buildPayment(99L, 404L, PaymentStatus.SUCCESS, "pi_collision");
        PaymentConfirmRequest request = buildRequest(303L, PaymentStatus.SUCCESS, "pi_collision");

        when(paymentRepository.findByOrderIdForUpdate(303L)).thenReturn(Optional.of(currentOrderPayment));
        when(paymentRepository.findByPaymentIntentLookupHash(hash("pi_collision"))).thenReturn(Optional.of(otherOrderPayment));

        assertThatThrownBy(() -> paymentService.confirmPayment(request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("different order");

        verify(paymentRepository, never()).save(org.mockito.ArgumentMatchers.<Payment>any());
        verify(paymentStatusPublisher, never()).publish(any());
    }

    private Payment buildPayment(Long paymentId, Long orderId, PaymentStatus status, String paymentIntentId) {
        Order order = new Order();
        order.setId(orderId);

        Payment payment = new Payment();
        payment.setId(paymentId);
        payment.setOrder(order);
        payment.setProvider(PaymentProvider.STRIPE);
        payment.setStatus(status);
        payment.setPaymentIntentId(paymentIntentId);
        return payment;
    }

    private PaymentConfirmRequest buildRequest(Long orderId, PaymentStatus status, String paymentIntentId) {
        PaymentConfirmRequest request = new PaymentConfirmRequest();
        request.setOrderId(orderId);
        request.setProvider(PaymentProvider.STRIPE);
        request.setStatus(status);
        request.setPaymentIntentId(paymentIntentId);
        return request;
    }

    private String hash(String paymentIntentId) {
        return SensitiveDataProtection.opaqueLookupHash("payment-intent", paymentIntentId);
    }
}
