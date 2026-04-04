package com.roadhousestrings.ecommerce_app.modules.order.dto;

import java.time.Instant;

public record ReservationDebugInfo(
    Long reservationId,
    Long productId,
    String productName,
    Integer quantity,
    String status,
    String cartIdentifier,
    Long orderId,
    Instant reservedAt,
    Instant expiresAt
) {}
