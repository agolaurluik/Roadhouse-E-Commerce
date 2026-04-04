package com.roadhousestrings.ecommerce_app.modules.productReview;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface ReviewHelpfulnessRepository extends JpaRepository<ReviewHelpfulness, Long> {
	Optional<ReviewHelpfulness> findByReviewIdAndUserId(Long reviewId, Long userId);

	@Query("SELECT COUNT(rh) FROM ReviewHelpfulness rh WHERE rh.review.id = :reviewId AND rh.isHelpful = true")
	long countHelpfulByReviewId(@Param("reviewId") Long reviewId);

	@Query("SELECT COUNT(rh) FROM ReviewHelpfulness rh WHERE rh.review.id = :reviewId AND rh.isHelpful = false")
	long countNotHelpfulByReviewId(@Param("reviewId") Long reviewId);

	@Modifying
	@Transactional
	@Query("DELETE FROM ReviewHelpfulness rh WHERE rh.review.id = :reviewId")
	void deleteByReviewId(@Param("reviewId") Long reviewId);
}
