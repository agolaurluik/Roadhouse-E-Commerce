package com.roadhousestrings.ecommerce_app.modules.order.dto;

import java.time.Instant;

import com.roadhousestrings.ecommerce_app.modules.order.Order.OrderStatus;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment.PaymentStatus;

public class CheckoutResponse {

    private Long orderId;
    private String orderNumber;
    private OrderStatus orderStatus;
    private PaymentStatus paymentStatus;
    private Instant reservationExpiresAt;

    public CheckoutResponse(Long orderId, String orderNumber, OrderStatus orderStatus, PaymentStatus paymentStatus,
            Instant reservationExpiresAt) {
        this.orderId = orderId;
        this.orderNumber = orderNumber;
        this.orderStatus = orderStatus;
        this.paymentStatus = paymentStatus;
        this.reservationExpiresAt = reservationExpiresAt;
    }

    public Long getOrderId() {
        return orderId;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public OrderStatus getOrderStatus() {
        return orderStatus;
    }

    public PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public Instant getReservationExpiresAt() {
        return reservationExpiresAt;
    }
}
