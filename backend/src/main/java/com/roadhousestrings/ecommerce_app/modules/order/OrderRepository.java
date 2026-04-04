package com.roadhousestrings.ecommerce_app.modules.order;

import java.util.Set;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.roadhousestrings.ecommerce_app.shared.security.SensitiveDataProtection;

public interface OrderRepository extends JpaRepository<Order, Long>, JpaSpecificationExecutor<Order> {
	@Query("SELECT DISTINCT o FROM Order o " +
			"LEFT JOIN FETCH o.user " +
			"LEFT JOIN FETCH o.items oi " +
			"LEFT JOIN FETCH oi.product " +
			"WHERE o.id = :id")
	Optional<Order> findByIdWithItems(@Param("id") Long id);

	@Query("SELECT DISTINCT o FROM Order o " +
			"LEFT JOIN FETCH o.user " +
			"LEFT JOIN FETCH o.items oi " +
			"LEFT JOIN FETCH oi.product " +
			"WHERE o.orderNumber = :orderNumber")
	Optional<Order> findByOrderNumberWithItems(@Param("orderNumber") String orderNumber);

	@Query("SELECT DISTINCT o FROM Order o " +
			"LEFT JOIN FETCH o.user " +
			"LEFT JOIN FETCH o.items oi " +
			"LEFT JOIN FETCH oi.product " +
			"WHERE o.orderNumber = :orderNumber AND o.emailLookupHash = :emailLookupHash")
	Optional<Order> findByOrderNumberAndEmailLookupHashWithItems(@Param("orderNumber") String orderNumber,
			@Param("emailLookupHash") String emailLookupHash);

	default Optional<Order> findByOrderNumberAndEmail(String orderNumber, String email) {
		String normalizedEmail = SensitiveDataProtection.normalizeEmail(email);
		if (orderNumber == null || orderNumber.isBlank() || normalizedEmail == null) {
			return Optional.empty();
		}

		Optional<Order> protectedMatch = findByOrderNumberAndEmailLookupHashWithItems(orderNumber,
				SensitiveDataProtection.emailLookupHash(normalizedEmail));
		if (protectedMatch.isPresent()) {
			return protectedMatch;
		}

		return findByOrderNumberWithItems(orderNumber)
				.filter(order -> normalizedEmail.equalsIgnoreCase(SensitiveDataProtection.normalizeEmail(order.getEmail())));
	}

	Optional<Order> findByOrderNumber(String orderNumber);

	@Query("SELECT CASE WHEN COUNT(o) > 0 THEN true ELSE false END FROM Order o " +
			"JOIN o.items oi " +
			"WHERE o.user.id = :userId AND oi.product.id = :productId AND o.status IN :eligibleStatuses")
	boolean existsPurchasedProductByUser(@Param("userId") Long userId,
			@Param("productId") Long productId,
			@Param("eligibleStatuses") Set<Order.OrderStatus> eligibleStatuses);
}
