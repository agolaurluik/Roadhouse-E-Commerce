package com.roadhousestrings.ecommerce_app.modules.productReview;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductReviewRepository extends JpaRepository<ProductReview, Long> {
    Optional<ProductReview> findByProductIdAndUserId(Long productId, Long userId);

    @Query("SELECT r FROM ProductReview r " +
        "JOIN FETCH r.product " +
        "JOIN FETCH r.user " +
        "WHERE r.id = :id")
    Optional<ProductReview> findByIdWithAssociations(@Param("id") Long id);

    @Query("SELECT r FROM ProductReview r " +
        "JOIN FETCH r.product " +
        "JOIN FETCH r.user " +
        "WHERE r.product.id = :productId")
    List<ProductReview> findByProductIdWithAssociations(@Param("productId") Long productId);

    @Query("SELECT r FROM ProductReview r " +
        "JOIN FETCH r.product " +
        "JOIN FETCH r.user")
    List<ProductReview> findAllWithAssociations();

    List<ProductReview> findByProductId(Long productId);

    long countByProductId(Long productId);

    @Query("select avg(r.rating) from ProductReview r where r.product.id = :productId")
    Double findAverageRating(@Param("productId") Long productId);
}
