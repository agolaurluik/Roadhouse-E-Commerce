package com.roadhousestrings.ecommerce_app.modules.order;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.roadhousestrings.ecommerce_app.modules.order.OrderStockReservation.ReservationStatus;

public interface OrderStockReservationRepository extends JpaRepository<OrderStockReservation, Long> {

    @Query("select coalesce(sum(r.quantity), 0) from OrderStockReservation r where r.product.id = :productId and r.status = :status and r.expiresAt > :now")
    int sumActiveQuantityByProductId(
            @Param("productId") Long productId,
            @Param("status") ReservationStatus status,
            @Param("now") Instant now);

    @Query("select coalesce(sum(r.quantity), 0) from OrderStockReservation r where r.product.id = :productId and r.cartIdentifier = :cartIdentifier and r.status = :status and r.expiresAt > :now")
    int sumActiveQuantityByProductIdAndCartIdentifier(
            @Param("productId") Long productId,
            @Param("cartIdentifier") String cartIdentifier,
            @Param("status") ReservationStatus status,
            @Param("now") Instant now);

    List<OrderStockReservation> findByOrderIdAndStatus(Long orderId, ReservationStatus status);

    List<OrderStockReservation> findByCartIdentifierAndStatus(String cartIdentifier, ReservationStatus status);

    List<OrderStockReservation> findByStatusAndExpiresAtBefore(ReservationStatus status, Instant now);
}
