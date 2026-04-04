package com.roadhousestrings.ecommerce_app.modules.cart;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface CartRepository extends JpaRepository<Cart, Long> {
	@Query("SELECT DISTINCT c FROM Cart c " +
			"LEFT JOIN FETCH c.user " +
			"LEFT JOIN FETCH c.items ci " +
			"LEFT JOIN FETCH ci.product p " +
			"LEFT JOIN FETCH p.brand " +
			"LEFT JOIN FETCH p.category " +
			"WHERE c.user.id = :userId AND c.status = :status")
	Optional<Cart> findByUserIdAndStatusWithItems(@Param("userId") Long userId,
			@Param("status") Cart.CartStatus status);

	Optional<Cart> findByUserIdAndStatus(Long userId, Cart.CartStatus status);

	@Query("SELECT DISTINCT c FROM Cart c " +
			"LEFT JOIN FETCH c.items ci " +
			"LEFT JOIN FETCH ci.product p " +
			"LEFT JOIN FETCH p.brand " +
			"LEFT JOIN FETCH p.category " +
			"WHERE c.guestToken = :guestToken AND c.status = :status")
	Optional<Cart> findByGuestTokenAndStatusWithItems(@Param("guestToken") String guestToken,
			@Param("status") Cart.CartStatus status);

	Optional<Cart> findByGuestTokenAndStatus(String guestToken, Cart.CartStatus status);

	List<Cart> findByStatusAndGuestTokenHashIsNotNullAndUserIsNull(Cart.CartStatus status);

	boolean existsByGuestToken(String guestToken);

	@Query("SELECT DISTINCT c FROM Cart c " +
			"LEFT JOIN FETCH c.user " +
			"LEFT JOIN FETCH c.items ci " +
			"LEFT JOIN FETCH ci.product p " +
			"LEFT JOIN FETCH p.brand " +
			"LEFT JOIN FETCH p.category " +
			"WHERE c.id = :id")
	Optional<Cart> findByIdWithItems(@Param("id") Long id);

	@Query("SELECT DISTINCT c FROM Cart c " +
			"LEFT JOIN FETCH c.items ci " +
			"LEFT JOIN FETCH ci.product p " +
			"LEFT JOIN FETCH p.brand " +
			"LEFT JOIN FETCH p.category " +
			"WHERE c.guestTokenHash = :guestTokenHash AND c.status = :status")
	Optional<Cart> findByGuestTokenHashAndStatusWithItems(@Param("guestTokenHash") String guestTokenHash,
			@Param("status") Cart.CartStatus status);

	Optional<Cart> findByGuestTokenHash(String guestTokenHash);

	boolean existsByGuestTokenHash(String guestTokenHash);

	List<Cart> findByStatusAndUserIsNullAndUpdatedAtBefore(Cart.CartStatus status, Instant cutoff);
}
