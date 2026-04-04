package com.roadhousestrings.ecommerce_app.modules.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.roadhousestrings.ecommerce_app.modules.cart.Cart;
import com.roadhousestrings.ecommerce_app.modules.cart.CartItem;
import com.roadhousestrings.ecommerce_app.modules.cart.CartService;
import com.roadhousestrings.ecommerce_app.modules.order.Order.OrderStatus;
import com.roadhousestrings.ecommerce_app.modules.order.dto.AddressRequest;
import com.roadhousestrings.ecommerce_app.modules.order.dto.CheckoutRequest;
import com.roadhousestrings.ecommerce_app.modules.order.dto.CheckoutResponse;
import com.roadhousestrings.ecommerce_app.modules.order.dto.OrderItemResponse;
import com.roadhousestrings.ecommerce_app.modules.order.dto.OrderResponse;
import com.roadhousestrings.ecommerce_app.modules.order.dto.PaginatedOrderResponse;
import com.roadhousestrings.ecommerce_app.modules.order.dto.ReservationResponse;
import com.roadhousestrings.ecommerce_app.modules.order.dto.ShippingOptionResponse;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment.PaymentStatus;
import com.roadhousestrings.ecommerce_app.modules.payment.PaymentRepository;
import com.roadhousestrings.ecommerce_app.modules.product.Product;
import com.roadhousestrings.ecommerce_app.modules.product.ProductRepository;
import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;
import com.roadhousestrings.ecommerce_app.shared.messaging.PaymentEventReceipt;
import com.roadhousestrings.ecommerce_app.shared.messaging.PaymentEventReceiptRepository;
import com.roadhousestrings.ecommerce_app.shared.messaging.PaymentStatusEvent;
import com.roadhousestrings.ecommerce_app.shared.utils.EmailService;
import com.roadhousestrings.ecommerce_app.shared.exception.custom.InsufficientStockException;

@Service
public class OrderService {
	private static final Logger logger = Logger.getLogger(OrderService.class.getName());

	private final OrderRepository orderRepository;
	private final UserRepository userRepository;
	private final CartService cartService;
	private final PaymentRepository paymentRepository;
	private final ProductRepository productRepository;
	private final OrderItemRepository orderItemRepository;
	private final OrderStockReservationService reservationService;

	private final ShippingService shippingService;
	private final EmailService emailService;
	private com.roadhousestrings.ecommerce_app.modules.payment.PaymentService paymentService;
	private com.roadhousestrings.ecommerce_app.modules.payment.RefundRepository refundRepository;
	private PaymentEventReceiptRepository paymentEventReceiptRepository;

	public OrderService(OrderRepository orderRepository,
			UserRepository userRepository,
			CartService cartService,
			PaymentRepository paymentRepository,
			ProductRepository productRepository,
			OrderItemRepository orderItemRepository,
			OrderStockReservationService reservationService,
			ShippingService shippingService,
			EmailService emailService) {
		this.orderRepository = orderRepository;
		this.userRepository = userRepository;
		this.cartService = cartService;
		this.paymentRepository = paymentRepository;
		this.productRepository = productRepository;
		this.orderItemRepository = orderItemRepository;
		this.reservationService = reservationService;
		this.shippingService = shippingService;
		this.emailService = emailService;
	}

	@Autowired
	@Lazy
	public void setPaymentService(com.roadhousestrings.ecommerce_app.modules.payment.PaymentService paymentService) {
		this.paymentService = paymentService;
	}

	@Autowired
	public void setRefundRepository(com.roadhousestrings.ecommerce_app.modules.payment.RefundRepository refundRepository) {
		this.refundRepository = refundRepository;
	}

	@Autowired
	public void setPaymentEventReceiptRepository(PaymentEventReceiptRepository paymentEventReceiptRepository) {
		this.paymentEventReceiptRepository = paymentEventReceiptRepository;
	}

	@Transactional
	public ReservationResponse reserveCheckout(String guestToken, String authEmail) {
		User user = null;
		if (authEmail != null && !authEmail.isBlank()) {
			user = userRepository.findByEmail(authEmail)
					.orElseThrow(() -> new NoSuchElementException("User not found with email: " + authEmail));
		}

		if (user == null && (guestToken == null || guestToken.isBlank())) {
		    throw new IllegalArgumentException("Guest token is required for guest checkout");
		}

		Cart cart = (user != null)
			? cartService.getOrCreateActiveCartForUserEmail(authEmail)
			: cartService.getOrCreateActiveCartForGuest(guestToken);

		if (cart.getItems().isEmpty()) {
			throw new IllegalStateException("Cart is empty");
		}

		Instant expiresAt = reservationService.reserveForCart(cart);
		return new ReservationResponse(expiresAt);
	}

	@Transactional
	public void releaseCheckoutReservation(String guestToken, String authEmail) {
		User user = null;
		if (authEmail != null && !authEmail.isBlank()) {
			user = userRepository.findByEmail(authEmail)
					.orElseThrow(() -> new NoSuchElementException("User not found with email: " + authEmail));
		}

		if (user == null && (guestToken == null || guestToken.isBlank())) {
		    throw new IllegalArgumentException("Guest token is required for guest checkout");
		}

		Cart cart = (user != null)
			? cartService.getOrCreateActiveCartForUserEmail(authEmail)
			: cartService.getOrCreateActiveCartForGuest(guestToken);

		reservationService.releaseForCart(cart);
	}

	@Transactional
	public CheckoutResponse checkout(CheckoutRequest request, String guestToken, String authEmail) {
		ShippingOptionResponse shippingOption = shippingService.getOption(request.getShippingOptionId());

		User user = null;
		String email = request.getEmail();
		if (authEmail != null && !authEmail.isBlank()) {
			user = userRepository.findByEmail(authEmail)
					.orElseThrow(() -> new NoSuchElementException("User not found with email: " + authEmail));
			email = user.getEmail();
			
			// Update phone number for user profile
			user.setPhone(request.getPhone());
			userRepository.save(user);
		}

		if (user == null && (guestToken == null || guestToken.isBlank())) {
		    throw new IllegalArgumentException("Guest token is required for guest checkout");
		}

		Cart cart = (user != null)
			? cartService.getOrCreateActiveCartForUserEmail(email)
			: cartService.getOrCreateActiveCartForGuest(guestToken);

		if (cart.getItems().isEmpty()) {
			throw new IllegalStateException("Cart is empty");
		}

		// Validate stock availability for all items in cart
		validateCheckoutStockAvailability(cart);

		Order order = new Order();
		order.setUser(user);
		order.setEmail(email);
		if (user == null) {
			order.setGuestToken(guestToken);
			order.setGuestTokenHash(cart.getGuestTokenHash());
		}
		order.setFirstName(request.getFirstName());
		order.setLastName(request.getLastName());
		order.setPhone(request.getPhone());
		order.setShippingAddress(toOrderAddress(request.getShippingAddress()));
		order.setShippingOptionName(shippingOption.getName());
		order.setShippingEta(shippingOption.getEta());
		order.setShippingCost(shippingOption.getPrice());
		order.setCurrency(shippingOption.getCurrency());

		BigDecimal subtotal = BigDecimal.ZERO;
		for (CartItem cartItem : cart.getItems()) {
			Product product = cartItem.getProduct();
			OrderItem orderItem = new OrderItem();
			orderItem.setProduct(product);
			orderItem.setProductName(product.getName());
			orderItem.setProductImageUrl(product.getImageUrl());
			orderItem.setQuantity(cartItem.getQuantity());
			orderItem.setUnitPrice(cartItem.getUnitPrice());
			order.addItem(orderItem);
			subtotal = subtotal.add(cartItem.getUnitPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity())));
		}

		order.setSubtotal(subtotal);
		order.setTotal(subtotal.add(shippingOption.getPrice()));
		order.setStatus(OrderStatus.PENDING_PAYMENT);

		Order savedOrder = orderRepository.save(order);
		Instant reservationExpiresAt = reservationService.reserveForOrder(savedOrder);

		Payment payment = new Payment();
		payment.setOrder(savedOrder);
		payment.setProvider(request.getPaymentProvider());
		payment.setStatus(PaymentStatus.PENDING);
		payment.setAmount(savedOrder.getTotal());
		payment.setCurrency(savedOrder.getCurrency());
		paymentRepository.save(payment);

		try {
			Map<String, Object> templateVars = new HashMap<>();
			templateVars.put("orderNumber", savedOrder.getOrderNumber());
			templateVars.put("status", savedOrder.getStatus());
			templateVars.put("email", email);
			templateVars.put("firstName", request.getFirstName());
			templateVars.put("lastName", request.getLastName());
			templateVars.put("shippingOptionName", savedOrder.getShippingOptionName());
			templateVars.put("shippingEta", savedOrder.getShippingEta());
			templateVars.put("shippingCost", savedOrder.getShippingCost());
			templateVars.put("shippingAddress", savedOrder.getShippingAddress());
			templateVars.put("subtotal", savedOrder.getSubtotal());
			templateVars.put("total", savedOrder.getTotal());
			templateVars.put("items", savedOrder.getItems().stream()
					.map(item -> new OrderItemResponse(item.getId(), item.getProduct().getId(), 
						item.getProductName(), item.getProductImageUrl(), item.getQuantity(), item.getUnitPrice()))
					.collect(Collectors.toList()));
			
			emailService.sendHtmlEmail(email, "Order Confirmation", "email/order-confirmation", templateVars);
		} catch (Exception ex) {
			logger.log(Level.WARNING, "Failed to send order email", ex);
		}

		return new CheckoutResponse(savedOrder.getId(), savedOrder.getOrderNumber(), savedOrder.getStatus(),
				payment.getStatus(), reservationExpiresAt);
	}

	@Transactional(readOnly = true)
	public PaginatedOrderResponse listOrdersForUser(String email, OrderStatus status, Instant from, Instant to, Pageable pageable) {
		User user = userRepository.findByEmail(Objects.requireNonNull(email, "email"))
				.orElseThrow(() -> new NoSuchElementException("User not found with email: " + email));

		Specification<Order> spec = Specification.allOf(OrderSpecifications.hasUserId(user.getId()));
		if (status != null) {
			spec = spec.and(OrderSpecifications.hasStatus(status));
		}
		if (from != null) {
			spec = spec.and(OrderSpecifications.createdAfter(from));
		}
		if (to != null) {
			spec = spec.and(OrderSpecifications.createdBefore(to));
		}

		Page<Order> page = orderRepository.findAll(spec, Objects.requireNonNull(pageable, "pageable"));
		List<OrderResponse> content = page.getContent().stream()
				.map(this::toResponse)
				.collect(Collectors.toList());

		return new PaginatedOrderResponse(
				content,
				page.getNumber(),
				page.getSize(),
				page.getTotalElements(),
				page.getTotalPages()
		);
	}

	@Transactional(readOnly = true)
	public PaginatedOrderResponse listAllOrders(String search, OrderStatus status, Instant from, Instant to, Pageable pageable) {
		Specification<Order> spec = Specification.allOf();

		if (status != null) {
			spec = spec.and(OrderSpecifications.hasStatus(status));
		}
		if (from != null) {
			spec = spec.and(OrderSpecifications.createdAfter(from));
		}
		if (to != null) {
			spec = spec.and(OrderSpecifications.createdBefore(to));
		}

		List<Order> filteredOrders = orderRepository.findAll(spec).stream()
				.filter(order -> matchesAdminSearch(order, search))
				.sorted(resolveAdminSort(pageable))
				.toList();

		Page<Order> page = toPage(filteredOrders, pageable);
		List<OrderResponse> content = page.getContent().stream()
				.map(this::toResponse)
				.collect(Collectors.toList());

		return new PaginatedOrderResponse(
				content,
				page.getNumber(),
				page.getSize(),
				page.getTotalElements(),
				page.getTotalPages()
		);
	}

	@Transactional(readOnly = true)
	public OrderResponse getOrderForUser(Long orderId, String email) {
		Order order = orderRepository.findByIdWithItems(Objects.requireNonNull(orderId, "orderId"))
				.orElseThrow(() -> new NoSuchElementException("Order not found"));
		if (order.getUser() == null || !order.getUser().getEmail().equals(email)) {
			throw new IllegalArgumentException("Order does not belong to user");
		}
		return toResponse(order);
	}

	@Transactional(readOnly = true)
	public OrderResponse getOrderForGuest(String orderNumber, String email) {
		Order order = orderRepository.findByOrderNumberAndEmail(orderNumber, email)
				.orElseThrow(() -> new NoSuchElementException("Order not found"));
		return toResponse(order);
	}

	@Transactional
	public OrderResponse cancelOrder(Long orderId, String email) {
		Order order = orderRepository.findById(Objects.requireNonNull(orderId, "orderId"))
				.orElseThrow(() -> new NoSuchElementException("Order not found"));
		if (order.getUser() == null || !order.getUser().getEmail().equals(email)) {
			throw new IllegalArgumentException("Order does not belong to user");
		}
		if (order.getStatus() == OrderStatus.PROCESSING || order.getStatus() == OrderStatus.SHIPPED
				|| order.getStatus() == OrderStatus.DELIVERED) {
			throw new IllegalStateException("Order already processed and cannot be cancelled");
		}

		// Process Stripe refund if payment was successful
		Payment payment = paymentRepository.findByOrderId(orderId).orElse(null);
		if (payment != null && payment.getStatus() == PaymentStatus.SUCCESS) {
			try {
				paymentService.processStripeRefund(orderId);
			} catch (Exception ex) {
				logger.log(Level.SEVERE, "Failed to process Stripe refund for order " + orderId, ex);
				throw new IllegalStateException("Failed to process refund: " + ex.getMessage());
			}
		}

		order.setStatus(OrderStatus.CANCELLED);
		Order saved = orderRepository.save(order);

		try {
			Map<String, Object> templateVars = new HashMap<>();
			templateVars.put("orderNumber", order.getOrderNumber());
			templateVars.put("email", order.getEmail());
			templateVars.put("firstName", order.getFirstName());
			templateVars.put("total", order.getTotal());
			templateVars.put("createdAt", order.getCreatedAt());
			
			emailService.sendHtmlEmail(order.getEmail(), "Order Cancelled", "email/order-cancelled", templateVars);
		} catch (Exception ex) {
			logger.log(Level.WARNING, "Failed to send cancellation email", ex);
		}
		return toResponse(saved);
	}

	@Transactional
	public OrderResponse updateOrderStatus(Long orderId, OrderStatus newStatus) {
		Order order = orderRepository.findById(Objects.requireNonNull(orderId, "orderId"))
				.orElseThrow(() -> new NoSuchElementException("Order not found"));
		order.setStatus(newStatus);
		Order saved = orderRepository.save(order);
		return toResponse(saved);
	}

	@Transactional
	public void handlePaymentStatusEvent(PaymentStatusEvent event) {
		Objects.requireNonNull(event, "event");
		if (isDuplicatePaymentEvent(event)) {
			return;
		}

		Order order = orderRepository.findById(Objects.requireNonNull(event.getOrderId(), "orderId"))
				.orElseThrow(() -> new NoSuchElementException("Order not found"));
		Payment payment = paymentRepository.findByOrderId(order.getId()).orElse(null);

		if (!isTransitionAllowed(order.getStatus(), event.getStatus())) {
			return;
		}

		if (event.getStatus() == PaymentStatus.SUCCESS) {
			if (order.getStatus() == OrderStatus.PAYMENT_SUCCESSFUL || order.getStatus() == OrderStatus.PROCESSING
					|| order.getStatus() == OrderStatus.SHIPPED || order.getStatus() == OrderStatus.DELIVERED) {
				if (payment != null && payment.getStatus() != PaymentStatus.SUCCESS) {
					payment.setStatus(PaymentStatus.SUCCESS);
					payment.setFailureReason(null);
					paymentRepository.save(payment);
				}
				return;
			}
		}

		if (event.getStatus() == PaymentStatus.FAILURE) {
			if (order.getStatus() == OrderStatus.PAYMENT_SUCCESSFUL || order.getStatus() == OrderStatus.PROCESSING
					|| order.getStatus() == OrderStatus.SHIPPED || order.getStatus() == OrderStatus.DELIVERED
					|| order.getStatus() == OrderStatus.REFUNDED) {
				return;
			}
		}

		if (event.getStatus() == PaymentStatus.SUCCESS) {
			boolean consumed = reservationService.consumeForOrder(order);
			if (!consumed) {
				if (payment != null && payment.getStatus() == PaymentStatus.SUCCESS) {
					order.setStatus(OrderStatus.PAYMENT_SUCCESSFUL);
					payment.setFailureReason(null);
				} else {
					order.setStatus(OrderStatus.PAYMENT_FAILED);
					if (payment != null) {
						payment.setStatus(PaymentStatus.FAILURE);
						payment.setFailureReason("Reservation expired before payment");
					}
				}
			} else {
				order.setStatus(OrderStatus.PAYMENT_SUCCESSFUL);
				adjustInventory(order, true);
				if (order.getUser() != null) {
					cartService.clearCartForUser(order.getUser().getEmail());
				} else if (order.getGuestTokenHash() != null && !order.getGuestTokenHash().isBlank()) {
					cartService.clearCartForGuestHash(order.getGuestTokenHash());
				} else if (order.getGuestToken() != null && !order.getGuestToken().isBlank()) {
					cartService.clearCartForGuest(order.getGuestToken());
				}
				if (payment != null) {
					payment.setStatus(PaymentStatus.SUCCESS);
					payment.setFailureReason(null);
				}
			}
		} else if (event.getStatus() == PaymentStatus.FAILURE) {
			order.setStatus(OrderStatus.PAYMENT_FAILED);
			reservationService.releaseForOrder(order);
			if (payment != null) {
				payment.setStatus(PaymentStatus.FAILURE);
			}
		} else if (event.getStatus() == PaymentStatus.REFUNDED) {
			if (order.getStatus() == OrderStatus.REFUNDED || order.getStatus() == OrderStatus.PARTIALLY_REFUNDED) {
				return;
			}
			order.setStatus(OrderStatus.REFUNDED);
			adjustInventory(order, false);
			if (payment != null) {
				payment.setStatus(PaymentStatus.REFUNDED);
			}
		}

		orderRepository.save(Objects.requireNonNull(order, "order"));
		if (payment != null) {
			paymentRepository.save(payment);
		}
		
		try {
			Map<String, Object> templateVars = new HashMap<>();
			templateVars.put("orderNumber", order.getOrderNumber());
			templateVars.put("email", order.getEmail());
			templateVars.put("firstName", order.getFirstName());
			templateVars.put("status", order.getStatus());
			templateVars.put("failureReason", payment != null ? payment.getFailureReason() : null);
			templateVars.put("total", order.getTotal());
			templateVars.put("shippingOptionName", order.getShippingOptionName());
			templateVars.put("shippingEta", order.getShippingEta());
			templateVars.put("createdAt", order.getCreatedAt());
			
			emailService.sendHtmlEmail(order.getEmail(), "Order Status Update", "email/order-status-update", templateVars);
		} catch (Exception ex) {
			logger.log(Level.WARNING, "Failed to send order status email", ex);
		}
	}

	private boolean isDuplicatePaymentEvent(PaymentStatusEvent event) {
		if (paymentEventReceiptRepository == null || event.getEventId() == null || event.getEventId().isBlank()) {
			return false;
		}

		try {
			paymentEventReceiptRepository.save(new PaymentEventReceipt(
					event.getEventId(),
					event.getOrderId(),
					event.getStatus() != null ? event.getStatus().name() : "UNKNOWN"));
			return false;
		} catch (DataIntegrityViolationException ex) {
			logger.log(Level.FINE, "Duplicate payment event ignored: " + event.getEventId(), ex);
			return true;
		}
	}

	private boolean isTransitionAllowed(OrderStatus currentStatus, PaymentStatus eventStatus) {
		if (eventStatus == null) {
			return false;
		}

		if (eventStatus == PaymentStatus.SUCCESS) {
			return currentStatus == OrderStatus.PENDING_PAYMENT || currentStatus == OrderStatus.PAYMENT_FAILED;
		}

		if (eventStatus == PaymentStatus.FAILURE) {
			return currentStatus == OrderStatus.PENDING_PAYMENT || currentStatus == OrderStatus.PAYMENT_FAILED;
		}

		if (eventStatus == PaymentStatus.REFUNDED) {
			return currentStatus == OrderStatus.PAYMENT_SUCCESSFUL
					|| currentStatus == OrderStatus.PROCESSING
					|| currentStatus == OrderStatus.SHIPPED
					|| currentStatus == OrderStatus.DELIVERED;
		}

		return true;
	}

	@Transactional
	public com.roadhousestrings.ecommerce_app.modules.order.dto.ManualRefundResponse processManualRefund(
			Long orderId, com.roadhousestrings.ecommerce_app.modules.order.dto.ManualRefundRequest request, String adminEmail) {
		
		Order order = orderRepository.findById(Objects.requireNonNull(orderId, "orderId"))
				.orElseThrow(() -> new NoSuchElementException("Order not found"));

		BigDecimal refundAmount = BigDecimal.ZERO;
		String refundType = request.getType();
		com.roadhousestrings.ecommerce_app.modules.payment.Refund.RefundMethod method = 
			com.roadhousestrings.ecommerce_app.modules.payment.Refund.RefundMethod.MANUAL;

		if ("FULL".equalsIgnoreCase(refundType)) {
			// Full refund: all items are refunded and stock restored
			for (OrderItem item : order.getItems()) {
				Product product = item.getProduct();
				int current = product.getStockQuantity() != null ? product.getStockQuantity() : 0;
				product.setStockQuantity(current + item.getQuantity());
				productRepository.save(product);
				
				refundAmount = refundAmount.add(
					item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()))
				);
			}
		} else if ("PARTIAL".equalsIgnoreCase(refundType)) {
			// Partial refund: only specified items are refunded
			if (request.getItems() == null || request.getItems().isEmpty()) {
				throw new IllegalArgumentException("Items must be specified for partial refund");
			}

			for (com.roadhousestrings.ecommerce_app.modules.order.dto.ManualRefundRequest.RefundLineItem lineItem : request.getItems()) {
				OrderItem orderItem = orderItemRepository.findById(Objects.requireNonNull(lineItem.getOrderItemId(), "orderItemId"))
					.orElseThrow(() -> new NoSuchElementException("Order item not found: " + lineItem.getOrderItemId()));

				if (!orderItem.getOrder().getId().equals(order.getId())) {
					throw new IllegalArgumentException("Order item does not belong to this order");
				}

				int refundQty = lineItem.getQuantity();
				if (refundQty > orderItem.getQuantity()) {
					throw new IllegalArgumentException("Cannot refund more than ordered quantity for item: " + orderItem.getProductName());
				}

				Product product = orderItem.getProduct();
				int current = product.getStockQuantity() != null ? product.getStockQuantity() : 0;
				product.setStockQuantity(current + refundQty);
				productRepository.save(product);

				refundAmount = refundAmount.add(
					orderItem.getUnitPrice().multiply(BigDecimal.valueOf(refundQty))
				);
			}
		} else {
			throw new IllegalArgumentException("Invalid refund type. Must be FULL or PARTIAL");
		}

		// Create refund record
		Payment payment = paymentRepository.findByOrderId(order.getId()).orElse(null);
		String paymentTransactionId = payment != null && payment.getPaymentIntentId() != null 
			? payment.getPaymentIntentId() 
			: "MANUAL_" + order.getOrderNumber();

		if (refundRepository != null) {
			com.roadhousestrings.ecommerce_app.modules.payment.Refund refund = 
				new com.roadhousestrings.ecommerce_app.modules.payment.Refund();
			refund.setOrder(order);
			refund.setPaymentTransactionId(paymentTransactionId);
			refund.setAmount(refundAmount);
			refund.setCurrency(order.getCurrency());
			refund.setType(com.roadhousestrings.ecommerce_app.modules.payment.Refund.RefundType.valueOf(refundType));
			refund.setMethod(method);
			refund.setStatus(com.roadhousestrings.ecommerce_app.modules.payment.Refund.RefundStatus.SUCCEEDED);
			refund.setReason("Manual refund by admin");
			refund.setCreatedBy(adminEmail != null ? adminEmail : "admin");
			refundRepository.save(refund);
		}

		// Update order status based on refund type
		if ("FULL".equalsIgnoreCase(refundType)) {
			order.setStatus(OrderStatus.REFUNDED);
		} else {
			order.setStatus(OrderStatus.PARTIALLY_REFUNDED);
		}
		orderRepository.save(order);

		return new com.roadhousestrings.ecommerce_app.modules.order.dto.ManualRefundResponse(
			order.getId(), refundType, refundAmount, order.getCurrency()
		);
	}

	private void adjustInventory(Order order, boolean decrease) {
		for (OrderItem item : order.getItems()) {
			Product product = item.getProduct();
			int qty = item.getQuantity();
			int current = product.getStockQuantity() != null ? product.getStockQuantity() : 0;
			product.setStockQuantity(decrease ? Math.max(0, current - qty) : current + qty);
			productRepository.save(product);
		}
	}

	private OrderAddress toOrderAddress(AddressRequest request) {
		OrderAddress address = new OrderAddress();
		address.setLine1(request.getLine1());
		address.setLine2(request.getLine2());
		address.setCity(request.getCity());
		address.setRegion(request.getRegion());
		address.setPostalCode(request.getPostalCode());
		address.setCountry(request.getCountry());
		return address;
	}

	private OrderResponse toResponse(Order order) {
		AddressRequest address = new AddressRequest();
		OrderAddress source = order.getShippingAddress();
		if (source != null) {
			address.setLine1(source.getLine1());
			address.setLine2(source.getLine2());
			address.setCity(source.getCity());
			address.setRegion(source.getRegion());
			address.setPostalCode(source.getPostalCode());
			address.setCountry(source.getCountry());
		}

		List<OrderItemResponse> items = order.getItems().stream()
				.map(item -> new OrderItemResponse(
						item.getId(),
						item.getProduct().getId(),
						item.getProductName(),
						item.getProductImageUrl(),
						item.getQuantity(),
						item.getUnitPrice()))
				.collect(Collectors.toList());

		return new OrderResponse(
				order.getId(),
				order.getOrderNumber(),
				order.getStatus(),
				order.getEmail(),
				order.getFirstName(),
				order.getLastName(),
				order.getPhone(),
				address,
				order.getShippingOptionName(),
				order.getShippingEta(),
				order.getShippingCost(),
				order.getSubtotal(),
				order.getTotal(),
				order.getCurrency(),
				order.getCreatedAt(),
				items);
	}

	private void validateCheckoutStockAvailability(Cart cart) {
		for (CartItem cartItem : cart.getItems()) {
			Product product = cartItem.getProduct();
			int availableStock = reservationService.getAvailableStockForCart(product, cart);
			int requestedQuantity = cartItem.getQuantity();
			
			if (availableStock < requestedQuantity) {
				throw new InsufficientStockException(product.getName(), availableStock, requestedQuantity);
			}
		}
	}

	private boolean matchesAdminSearch(Order order, String search) {
		if (search == null || search.isBlank()) {
			return true;
		}

		String needle = search.trim().toLowerCase(Locale.ROOT);
		return contains(order.getOrderNumber(), needle)
				|| contains(order.getEmail(), needle)
				|| contains(order.getFirstName(), needle)
				|| contains(order.getLastName(), needle)
				|| contains(order.getPhone(), needle);
	}

	private Comparator<Order> resolveAdminSort(Pageable pageable) {
		Comparator<Order> comparator = null;
		for (org.springframework.data.domain.Sort.Order sortOrder : pageable.getSort()) {
			Comparator<Order> next = comparatorFor(sortOrder.getProperty());
			if (sortOrder.isDescending()) {
				next = next.reversed();
			}
			comparator = comparator == null ? next : comparator.thenComparing(next);
		}

		return comparator != null ? comparator
				: Comparator.comparing(Order::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder())).reversed();
	}

	private Comparator<Order> comparatorFor(String property) {
		return switch (property == null ? "createdAt" : property) {
			case "orderNumber" -> Comparator.comparing(Order::getOrderNumber,
					Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
			case "status" -> Comparator.comparing(Order::getStatus,
					Comparator.nullsLast(Comparator.naturalOrder()));
			case "email" -> Comparator.comparing(Order::getEmail,
					Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
			case "firstName" -> Comparator.comparing(Order::getFirstName,
					Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
			case "lastName" -> Comparator.comparing(Order::getLastName,
					Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
			case "total" -> Comparator.comparing(Order::getTotal,
					Comparator.nullsLast(Comparator.naturalOrder()));
			case "createdAt" -> Comparator.comparing(Order::getCreatedAt,
					Comparator.nullsLast(Comparator.naturalOrder()));
			default -> Comparator.comparing(Order::getCreatedAt,
					Comparator.nullsLast(Comparator.naturalOrder()));
		};
	}

	@SuppressWarnings("null")
	private Page<Order> toPage(List<Order> orders, Pageable pageable) {
		int start = (int) pageable.getOffset();
		if (start >= orders.size()) {
			return new PageImpl<>(Collections.emptyList(), pageable, orders.size());
		}

		int end = Math.min(start + pageable.getPageSize(), orders.size());
		List<Order> pageContent = orders.subList(start, end);
		return new PageImpl<>(pageContent, pageable, orders.size());
	}

	private boolean contains(String value, String needle) {
		return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
	}
}
