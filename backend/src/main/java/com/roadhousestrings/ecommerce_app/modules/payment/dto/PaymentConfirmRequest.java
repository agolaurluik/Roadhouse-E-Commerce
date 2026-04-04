package com.roadhousestrings.ecommerce_app.modules.payment.dto;

import com.roadhousestrings.ecommerce_app.modules.payment.Payment.PaymentProvider;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment.PaymentStatus;

import jakarta.validation.constraints.NotNull;

public class PaymentConfirmRequest {

    @NotNull
    private Long orderId;

    @NotNull
    private PaymentProvider provider;

    @NotNull
    private PaymentStatus status;

    private String failureReason;

    private String paymentIntentId;

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }

    public PaymentProvider getProvider() {
        return provider;
    }

    public void setProvider(PaymentProvider provider) {
        this.provider = provider;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public void setStatus(PaymentStatus status) {
        this.status = status;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public String getPaymentIntentId() {
        return paymentIntentId;
    }

    public void setPaymentIntentId(String paymentIntentId) {
        this.paymentIntentId = paymentIntentId;
    }
}
