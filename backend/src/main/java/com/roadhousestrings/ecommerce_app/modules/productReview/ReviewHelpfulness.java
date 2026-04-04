package com.roadhousestrings.ecommerce_app.modules.productReview;

import java.time.Instant;

import com.roadhousestrings.ecommerce_app.modules.user.User;

import jakarta.persistence.*;

@Entity
@Table(
	name = "review_helpfulness",
	uniqueConstraints = @UniqueConstraint(columnNames = {"review_id", "user_id"})
)
public class ReviewHelpfulness {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "review_id", nullable = false)
	private ProductReview review;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@Column(nullable = false)
	private Boolean isHelpful; // true = helpful, false = not helpful

	@Column(nullable = false)
	private Instant createdAt = Instant.now();

	@PreUpdate
	public void onUpdate() {
		// helpfulness votes don't change, but keeping for consistency
	}

	public ReviewHelpfulness() {
	}

	public ReviewHelpfulness(ProductReview review, User user, Boolean isHelpful) {
		this.review = review;
		this.user = user;
		this.isHelpful = isHelpful;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public ProductReview getReview() {
		return review;
	}

	public void setReview(ProductReview review) {
		this.review = review;
	}

	public User getUser() {
		return user;
	}

	public void setUser(User user) {
		this.user = user;
	}

	public Boolean getIsHelpful() {
		return isHelpful;
	}

	public void setIsHelpful(Boolean isHelpful) {
		this.isHelpful = isHelpful;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
