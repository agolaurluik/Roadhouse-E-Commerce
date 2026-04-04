package com.roadhousestrings.ecommerce_app.modules.payment.dto;

import jakarta.validation.constraints.NotNull;

public class StripeIntentRequest {

    @NotNull
    private Long orderId;

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }
}
