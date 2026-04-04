package com.roadhousestrings.ecommerce_app.modules.order.dto;

import java.time.Instant;

public class ReservationResponse {

    private Instant expiresAt;

    public ReservationResponse(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
