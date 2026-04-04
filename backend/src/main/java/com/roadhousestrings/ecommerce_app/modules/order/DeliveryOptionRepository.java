package com.roadhousestrings.ecommerce_app.modules.order;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryOptionRepository extends JpaRepository<DeliveryOption, Long> {

    List<DeliveryOption> findByActiveTrue();

    Optional<DeliveryOption> findByCode(String code);
}
