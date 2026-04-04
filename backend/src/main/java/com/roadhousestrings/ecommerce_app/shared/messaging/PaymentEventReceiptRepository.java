package com.roadhousestrings.ecommerce_app.shared.messaging;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentEventReceiptRepository extends JpaRepository<PaymentEventReceipt, Long> {
    boolean existsByEventId(String eventId);
}
