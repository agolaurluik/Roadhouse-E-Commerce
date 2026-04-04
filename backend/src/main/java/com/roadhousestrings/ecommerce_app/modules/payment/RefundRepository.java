package com.roadhousestrings.ecommerce_app.modules.payment;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RefundRepository extends JpaRepository<Refund, Long> {
	List<Refund> findByOrderId(Long orderId);
	Optional<Refund> findByPaymentTransactionLookupHash(String paymentTransactionLookupHash);
}
