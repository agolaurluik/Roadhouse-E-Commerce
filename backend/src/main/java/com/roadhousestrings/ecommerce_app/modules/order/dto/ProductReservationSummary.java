package com.roadhousestrings.ecommerce_app.modules.order.dto;

import java.util.List;

public record ProductReservationSummary(
    Long productId,
    String productName,
    Integer totalStock,
    Integer activeReservations,
    Integer availableStock,
    List<ReservationDebugInfo> reservations
) {}
