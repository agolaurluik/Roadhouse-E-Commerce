package com.roadhousestrings.ecommerce_app.modules.payment;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT p FROM Payment p WHERE p.order.id = :orderId")
	Optional<Payment> findByOrderIdForUpdate(@Param("orderId") Long orderId);

	Optional<Payment> findByOrderId(Long orderId);

	Optional<Payment> findByPaymentIntentLookupHash(String paymentIntentLookupHash);
}
