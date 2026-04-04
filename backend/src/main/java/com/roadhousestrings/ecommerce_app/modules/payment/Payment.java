package com.roadhousestrings.ecommerce_app.modules.payment;

import java.math.BigDecimal;
import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.roadhousestrings.ecommerce_app.modules.order.Order;
import com.roadhousestrings.ecommerce_app.shared.security.EncryptedStringConverter;
import com.roadhousestrings.ecommerce_app.shared.security.SensitiveDataProtection;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@JsonIgnoreProperties({ "hibernateLazyInitializer", "handler" })
@Table(name = "payments", indexes = {
		@Index(name = "idx_payments_intent_lookup_hash", columnList = "payment_intent_lookup_hash", unique = true)
})
public class Payment {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Version
	private Long version;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "order_id", nullable = false)
	private Order order;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private PaymentProvider provider = PaymentProvider.STRIPE;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private PaymentStatus status = PaymentStatus.PENDING;

	@Column(nullable = false)
	private BigDecimal amount = BigDecimal.ZERO;

	@Column(nullable = false, length = 8)
	private String currency = "EUR";

	@Convert(converter = EncryptedStringConverter.class)
	@Column(length = 1024)
	private String failureReason;

	@Convert(converter = EncryptedStringConverter.class)
	@Column(length = 512)
	private String paymentIntentId;

	@Column(name = "payment_intent_lookup_hash", length = 96, unique = true)
	private String paymentIntentLookupHash;

	@Column(nullable = false)
	private Instant createdAt = Instant.now();

	@Column(nullable = false)
	private Instant updatedAt = Instant.now();

	public enum PaymentStatus {
		PENDING,
		SUCCESS,
		FAILURE,
		REFUNDED
	}

	public enum PaymentProvider {
		STRIPE,
		PAYPAL
	}

	@PrePersist
	public void onCreate() {
		createdAt = Instant.now();
		updatedAt = createdAt;
		paymentIntentLookupHash = SensitiveDataProtection.opaqueLookupHash("payment-intent", paymentIntentId);
	}

	@PreUpdate
	public void onUpdate() {
		updatedAt = Instant.now();
		paymentIntentLookupHash = SensitiveDataProtection.opaqueLookupHash("payment-intent", paymentIntentId);
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public Long getVersion() {
		return version;
	}

	public void setVersion(Long version) {
		this.version = version;
	}

	public Order getOrder() {
		return order;
	}

	public void setOrder(Order order) {
		this.order = order;
	}

	public PaymentProvider getProvider() {
		return provider;
	}

	public void setProvider(PaymentProvider provider) {
		this.provider = provider;
	}

	public PaymentStatus getStatus() {
		return status;
	}

	public void setStatus(PaymentStatus status) {
		this.status = status;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public void setAmount(BigDecimal amount) {
		this.amount = amount;
	}

	public String getCurrency() {
		return currency;
	}

	public void setCurrency(String currency) {
		this.currency = currency;
	}

	public String getFailureReason() {
		return failureReason;
	}

	public void setFailureReason(String failureReason) {
		this.failureReason = trimToNull(failureReason);
	}

	public String getPaymentIntentId() {
		return paymentIntentId;
	}

	public void setPaymentIntentId(String paymentIntentId) {
		this.paymentIntentId = normalizePaymentIntentId(paymentIntentId);
		this.paymentIntentLookupHash = SensitiveDataProtection.opaqueLookupHash("payment-intent", this.paymentIntentId);
	}

	public String getPaymentIntentLookupHash() {
		return paymentIntentLookupHash;
	}

	public void setPaymentIntentLookupHash(String paymentIntentLookupHash) {
		this.paymentIntentLookupHash = paymentIntentLookupHash;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	private String normalizePaymentIntentId(String paymentIntentId) {
		if (paymentIntentId == null) {
			return null;
		}
		String normalized = paymentIntentId.trim();
		return normalized.isEmpty() ? null : normalized;
	}

	private String trimToNull(String value) {
		if (value == null) {
			return null;
		}
		String normalized = value.trim();
		return normalized.isEmpty() ? null : normalized;
	}
}
