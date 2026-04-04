package com.roadhousestrings.ecommerce_app.modules.payment.dto;

public class StripeIntentResponse {

    private String clientSecret;

    public StripeIntentResponse(String clientSecret) {
        this.clientSecret = clientSecret;
    }

    public String getClientSecret() {
        return clientSecret;
    }
}
