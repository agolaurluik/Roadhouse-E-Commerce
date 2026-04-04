package com.roadhousestrings.ecommerce_app.shared.messaging;

import java.time.Instant;
import java.util.UUID;

import com.roadhousestrings.ecommerce_app.modules.payment.Payment.PaymentStatus;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment.PaymentProvider;

public class PaymentStatusEvent {

    private String eventId;
    private Long orderId;
    private PaymentStatus status;
    private PaymentProvider provider;
    private String paymentIntentId;
    private Instant occurredAt;

    public PaymentStatusEvent() {
        this.eventId = UUID.randomUUID().toString();
        this.occurredAt = Instant.now();
    }

    public PaymentStatusEvent(Long orderId, PaymentStatus status, PaymentProvider provider) {
        this();
        this.orderId = orderId;
        this.status = status;
        this.provider = provider;
    }

    public PaymentStatusEvent(Long orderId, PaymentStatus status, PaymentProvider provider, String paymentIntentId) {
        this(orderId, status, provider);
        this.paymentIntentId = paymentIntentId;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public void setStatus(PaymentStatus status) {
        this.status = status;
    }

    public PaymentProvider getProvider() {
        return provider;
    }

    public void setProvider(PaymentProvider provider) {
        this.provider = provider;
    }

    public String getPaymentIntentId() {
        return paymentIntentId;
    }

    public void setPaymentIntentId(String paymentIntentId) {
        this.paymentIntentId = paymentIntentId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(Instant occurredAt) {
        this.occurredAt = occurredAt;
    }
}
