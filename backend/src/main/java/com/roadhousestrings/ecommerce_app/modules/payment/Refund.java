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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

@Entity
@JsonIgnoreProperties({ "hibernateLazyInitializer", "handler" })
@Table(name = "refunds", indexes = {
		@Index(name = "idx_refunds_tx_lookup_hash", columnList = "payment_transaction_lookup_hash")
})
public class Refund {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "order_id", nullable = false)
	private Order order;

	@Convert(converter = EncryptedStringConverter.class)
	@Column(nullable = false, length = 512)
	private String paymentTransactionId;

	@Column(name = "payment_transaction_lookup_hash", length = 96)
	private String paymentTransactionLookupHash;

	@Column(nullable = false)
	private BigDecimal amount = BigDecimal.ZERO;

	@Column(nullable = false, length = 8)
	private String currency = "EUR";

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private RefundType type = RefundType.FULL;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private RefundMethod method = RefundMethod.STRIPE;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private RefundStatus status = RefundStatus.PENDING;

	@Convert(converter = EncryptedStringConverter.class)
	@Column(length = 1024)
	private String reason;

	@Convert(converter = EncryptedStringConverter.class)
	@Column(length = 512)
	private String createdBy;

	@Column(nullable = false)
	private Instant createdAt = Instant.now();

	@Column(nullable = false)
	private Instant updatedAt = Instant.now();

	public enum RefundType {
		FULL,
		PARTIAL
	}

	public enum RefundMethod {
		STRIPE,
		MANUAL
	}

	public enum RefundStatus {
		PENDING,
		SUCCEEDED,
		FAILED
	}

	@PrePersist
	public void onCreate() {
		createdAt = Instant.now();
		updatedAt = createdAt;
		paymentTransactionLookupHash = SensitiveDataProtection.opaqueLookupHash("payment-transaction",
				paymentTransactionId);
	}

	@PreUpdate
	public void onUpdate() {
		updatedAt = Instant.now();
		paymentTransactionLookupHash = SensitiveDataProtection.opaqueLookupHash("payment-transaction",
				paymentTransactionId);
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public Order getOrder() {
		return order;
	}

	public void setOrder(Order order) {
		this.order = order;
	}

	public String getPaymentTransactionId() {
		return paymentTransactionId;
	}

	public void setPaymentTransactionId(String paymentTransactionId) {
		this.paymentTransactionId = trimToNull(paymentTransactionId);
		this.paymentTransactionLookupHash = SensitiveDataProtection.opaqueLookupHash("payment-transaction",
				this.paymentTransactionId);
	}

	public String getPaymentTransactionLookupHash() {
		return paymentTransactionLookupHash;
	}

	public void setPaymentTransactionLookupHash(String paymentTransactionLookupHash) {
		this.paymentTransactionLookupHash = paymentTransactionLookupHash;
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

	public RefundType getType() {
		return type;
	}

	public void setType(RefundType type) {
		this.type = type;
	}

	public RefundMethod getMethod() {
		return method;
	}

	public void setMethod(RefundMethod method) {
		this.method = method;
	}

	public RefundStatus getStatus() {
		return status;
	}

	public void setStatus(RefundStatus status) {
		this.status = status;
	}

	public String getReason() {
		return reason;
	}

	public void setReason(String reason) {
		this.reason = trimToNull(reason);
	}

	public String getCreatedBy() {
		return createdBy;
	}

	public void setCreatedBy(String createdBy) {
		this.createdBy = trimToNull(createdBy);
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	private String trimToNull(String value) {
		if (value == null) {
			return null;
		}
		String normalized = value.trim();
		return normalized.isEmpty() ? null : normalized;
	}
}
