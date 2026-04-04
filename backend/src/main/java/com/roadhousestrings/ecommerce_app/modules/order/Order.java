package com.roadhousestrings.ecommerce_app.modules.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.shared.security.EncryptedStringConverter;
import com.roadhousestrings.ecommerce_app.shared.security.SensitiveDataProtection;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Index;
import jakarta.persistence.Version;

@Entity
@JsonIgnoreProperties({ "hibernateLazyInitializer", "handler" })
@Table(name = "orders", indexes = {
		@Index(name = "idx_orders_email_lookup_hash", columnList = "email_lookup_hash"),
		@Index(name = "idx_orders_guest_token_hash", columnList = "guest_token_hash")
})
public class Order {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Version
	private Long version;

	@Column(nullable = false, unique = true, length = 32)
	private String orderNumber;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "user_id")
	private User user;

	@Convert(converter = EncryptedStringConverter.class)
	@Column(nullable = false, length = 512)
	private String email;

	@Column(name = "email_lookup_hash", length = 96)
	private String emailLookupHash;
	// For guest checkout, we can use a token to associate the order with the session without requiring a user account
	@Convert(converter = EncryptedStringConverter.class)
	@Column(length = 512)
	private String guestToken;
	// Hash of guest token for secure storage (BCrypt hashed, ~60 chars)
	@Column(length = 88)
	private String guestTokenHash;

	@Convert(converter = EncryptedStringConverter.class)
	private String firstName;

	@Convert(converter = EncryptedStringConverter.class)
	private String lastName;

	@Convert(converter = EncryptedStringConverter.class)
	private String phone;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private OrderStatus status = OrderStatus.PENDING_PAYMENT;

	@Embedded
	private OrderAddress shippingAddress;

	@Convert(converter = EncryptedStringConverter.class)
	@Column(nullable = false, length = 512)
	private String shippingOptionName;

	@Convert(converter = EncryptedStringConverter.class)
	@Column(nullable = false, length = 512)
	private String shippingEta;

	@Column(nullable = false)
	private BigDecimal shippingCost = BigDecimal.ZERO;

	@Column(nullable = false)
	private BigDecimal subtotal = BigDecimal.ZERO;

	@Column(nullable = false)
	private BigDecimal total = BigDecimal.ZERO;

	@Column(nullable = false, length = 8)
	private String currency = "EUR";

	@Column(nullable = false)
	private Instant createdAt = Instant.now();

	@Column(nullable = false)
	private Instant updatedAt = Instant.now();

	@OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<OrderItem> items = new ArrayList<>();

	public enum OrderStatus {
		PENDING_PAYMENT,
		PAYMENT_SUCCESSFUL,
		PAYMENT_FAILED,
		PROCESSING,
		SHIPPED,
		DELIVERED,
		CANCELLED,
		REFUNDED,
		PARTIALLY_REFUNDED
	}

	@PrePersist
	public void onCreate() {
		if (orderNumber == null || orderNumber.isBlank()) {
			orderNumber = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
		}
		createdAt = Instant.now();
		updatedAt = createdAt;
		emailLookupHash = SensitiveDataProtection.emailLookupHash(email);
	}

	@PreUpdate
	public void onUpdate() {
		updatedAt = Instant.now();
		emailLookupHash = SensitiveDataProtection.emailLookupHash(email);
	}

	public void addItem(OrderItem item) {
		items.add(item);
		item.setOrder(this);
	}

	public void removeItem(OrderItem item) {
		items.remove(item);
		item.setOrder(null);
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

	public String getOrderNumber() {
		return orderNumber;
	}

	public void setOrderNumber(String orderNumber) {
		this.orderNumber = orderNumber;
	}

	public User getUser() {
		return user;
	}

	public void setUser(User user) {
		this.user = user;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = SensitiveDataProtection.normalizeEmail(email);
		this.emailLookupHash = SensitiveDataProtection.emailLookupHash(this.email);
	}

	public String getEmailLookupHash() {
		return emailLookupHash;
	}

	public void setEmailLookupHash(String emailLookupHash) {
		this.emailLookupHash = emailLookupHash;
	}

	public String getGuestToken() {
		return guestToken;
	}

	public void setGuestToken(String guestToken) {
		this.guestToken = guestToken;
	}

	public String getGuestTokenHash() {
		return guestTokenHash;
	}

	public void setGuestTokenHash(String guestTokenHash) {
		this.guestTokenHash = guestTokenHash;
	}

	public String getFirstName() {
		return firstName;
	}

	public void setFirstName(String firstName) {
		this.firstName = firstName;
	}

	public String getLastName() {
		return lastName;
	}

	public void setLastName(String lastName) {
		this.lastName = lastName;
	}

	public String getPhone() {
		return phone;
	}

	public void setPhone(String phone) {
		this.phone = phone;
	}

	public OrderStatus getStatus() {
		return status;
	}

	public void setStatus(OrderStatus status) {
		this.status = status;
	}

	public OrderAddress getShippingAddress() {
		return shippingAddress;
	}

	public void setShippingAddress(OrderAddress shippingAddress) {
		this.shippingAddress = shippingAddress;
	}

	public String getShippingOptionName() {
		return shippingOptionName;
	}

	public void setShippingOptionName(String shippingOptionName) {
		this.shippingOptionName = shippingOptionName;
	}

	public String getShippingEta() {
		return shippingEta;
	}

	public void setShippingEta(String shippingEta) {
		this.shippingEta = shippingEta;
	}

	public BigDecimal getShippingCost() {
		return shippingCost;
	}

	public void setShippingCost(BigDecimal shippingCost) {
		this.shippingCost = shippingCost;
	}

	public BigDecimal getSubtotal() {
		return subtotal;
	}

	public void setSubtotal(BigDecimal subtotal) {
		this.subtotal = subtotal;
	}

	public BigDecimal getTotal() {
		return total;
	}

	public void setTotal(BigDecimal total) {
		this.total = total;
	}

	public String getCurrency() {
		return currency;
	}

	public void setCurrency(String currency) {
		this.currency = currency;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public List<OrderItem> getItems() {
		return items;
	}

	public void setItems(List<OrderItem> items) {
		this.items = items;
	}
}
