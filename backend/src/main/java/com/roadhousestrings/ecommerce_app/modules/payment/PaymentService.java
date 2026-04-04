package com.roadhousestrings.ecommerce_app.modules.payment;

import java.math.BigDecimal;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.roadhousestrings.ecommerce_app.modules.order.Order;
import com.roadhousestrings.ecommerce_app.modules.order.OrderRepository;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment.PaymentStatus;
import com.roadhousestrings.ecommerce_app.modules.payment.dto.PaymentConfirmRequest;
import com.roadhousestrings.ecommerce_app.shared.messaging.PaymentStatusEvent;
import com.roadhousestrings.ecommerce_app.shared.messaging.PaymentStatusPublisher;
import com.roadhousestrings.ecommerce_app.shared.security.SensitiveDataProtection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final RefundRepository refundRepository;
    private final PaymentStatusPublisher paymentStatusPublisher;
	private final RestTemplate restTemplate = new RestTemplate();

    @Value("${app.stripe.secret-key:}")
    private String stripeSecretKey;

    public PaymentService(PaymentRepository paymentRepository,
	    OrderRepository orderRepository,
	    RefundRepository refundRepository,
	    PaymentStatusPublisher paymentStatusPublisher) {
	this.paymentRepository = paymentRepository;
	this.orderRepository = orderRepository;
	this.refundRepository = refundRepository;
	this.paymentStatusPublisher = paymentStatusPublisher;
    }

    @Transactional
    public String createStripePaymentIntent(Long orderId) throws Exception {
	if (stripeSecretKey == null || stripeSecretKey.isBlank()) {
	    throw new IllegalStateException("Stripe secret key not configured");
	}

	Order order = orderRepository.findById(orderId)
		.orElseThrow(() -> new NoSuchElementException("Order not found"));

	BigDecimal total = order.getTotal();
	long amount = total.multiply(BigDecimal.valueOf(100)).longValue();

		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
		headers.setBearerAuth(stripeSecretKey);

		MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
		form.add("amount", String.valueOf(amount));
		form.add("currency", order.getCurrency().toLowerCase());
		form.add("automatic_payment_methods[enabled]", "true");
		form.add("metadata[order_id]", order.getId().toString());

		HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(form, headers);
		@SuppressWarnings("unchecked")
		var response = restTemplate.postForObject(
			"https://api.stripe.com/v1/payment_intents",
			request,
			java.util.Map.class);

		if (response == null || !response.containsKey("client_secret")) {
		    throw new IllegalStateException("Failed to create Stripe payment intent");
		}
		
		// Store the payment intent ID for future use (e.g., refunds)
		String paymentIntentId = (String) response.get("id");
		Payment payment = paymentRepository.findByOrderId(orderId).orElse(null);
		if (payment != null && paymentIntentId != null) {
			payment.setPaymentIntentId(paymentIntentId);
			paymentRepository.save(payment);
		}
		
		return response.get("client_secret").toString();
    }

    @Transactional
    public Payment confirmPayment(PaymentConfirmRequest request) {
	Long orderId = Objects.requireNonNull(request.getOrderId(), "orderId");
	Payment payment = paymentRepository.findByOrderIdForUpdate(orderId)
		.orElseThrow(() -> new NoSuchElementException("Payment not found"));

	String requestedIntentId = normalizePaymentIntentId(request.getPaymentIntentId());
	if (requestedIntentId != null) {
		paymentRepository.findByPaymentIntentLookupHash(paymentIntentLookupHash(requestedIntentId))
			.filter(existing -> !existing.getId().equals(payment.getId()))
			.ifPresent(existing -> {
				throw new IllegalStateException("Payment intent already linked to a different order");
			});
	}

	String existingIntentId = normalizePaymentIntentId(payment.getPaymentIntentId());

	if (payment.getStatus() == PaymentStatus.SUCCESS) {
		if (request.getStatus() != PaymentStatus.SUCCESS) {
			return payment;
		}
		if (requestedIntentId != null && existingIntentId != null && !existingIntentId.equals(requestedIntentId)) {
			throw new IllegalStateException("Conflicting payment intent for already successful payment");
		}
		if (existingIntentId == null && requestedIntentId != null) {
			payment.setPaymentIntentId(requestedIntentId);
			return paymentRepository.save(payment);
		}
		return payment;
	}

	if (payment.getStatus() == PaymentStatus.REFUNDED && request.getStatus() != PaymentStatus.REFUNDED) {
		return payment;
	}

	boolean statusChanged = payment.getStatus() != request.getStatus();
	boolean changed = false;

	if (payment.getProvider() != request.getProvider()) {
		payment.setProvider(request.getProvider());
		changed = true;
	}

	if (statusChanged) {
		payment.setStatus(request.getStatus());
		changed = true;
	}

	String normalizedFailureReason = request.getStatus() == PaymentStatus.FAILURE
		? request.getFailureReason()
		: null;
	if (!Objects.equals(payment.getFailureReason(), normalizedFailureReason)) {
		payment.setFailureReason(normalizedFailureReason);
		changed = true;
	}

	if (requestedIntentId != null && !Objects.equals(existingIntentId, requestedIntentId)) {
		payment.setPaymentIntentId(requestedIntentId);
		changed = true;
	}

	if (!changed) {
		return payment;
	}

	Payment saved = paymentRepository.save(payment);

	if (statusChanged) {
		PaymentStatusEvent event = new PaymentStatusEvent(
				orderId,
				saved.getStatus(),
				saved.getProvider(),
				saved.getPaymentIntentId());
		paymentStatusPublisher.publish(event);
	}

	return saved;
    }

	private String normalizePaymentIntentId(String paymentIntentId) {
		if (paymentIntentId == null) {
			return null;
		}
		String normalized = paymentIntentId.trim();
		return normalized.isEmpty() ? null : normalized;
	}

	private String paymentIntentLookupHash(String paymentIntentId) {
		return SensitiveDataProtection.opaqueLookupHash("payment-intent", paymentIntentId);
	}

    @Transactional
    public void processStripeRefund(Long orderId) throws Exception {
	if (stripeSecretKey == null || stripeSecretKey.isBlank()) {
	    throw new IllegalStateException("Stripe secret key not configured");
	}

	Payment payment = paymentRepository.findByOrderId(orderId)
		.orElseThrow(() -> new NoSuchElementException("Payment not found for order"));

	if (payment.getStatus() != PaymentStatus.SUCCESS) {
	    throw new IllegalStateException("Can only refund successful payments");
	}

	if (payment.getPaymentIntentId() == null || payment.getPaymentIntentId().isBlank()) {
	    throw new IllegalStateException("Payment intent ID not found for refund");
	}

	HttpHeaders headers = new HttpHeaders();
	headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
	headers.setBearerAuth(stripeSecretKey);

	MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
	form.add("payment_intent", payment.getPaymentIntentId());

	HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(form, headers);
	@SuppressWarnings("unchecked")
	var response = restTemplate.postForObject(
		"https://api.stripe.com/v1/refunds",
		request,
		java.util.Map.class);

	if (response == null || !response.containsKey("id")) {
	    throw new IllegalStateException("Failed to create Stripe refund");
	}

	// Create refund record in database
	createRefund(orderId, payment, Refund.RefundType.FULL, 
		"Cancelled by user", Refund.RefundMethod.STRIPE, Refund.RefundStatus.SUCCEEDED, "system");

	// Update payment status to REFUNDED
	payment.setStatus(PaymentStatus.REFUNDED);
	paymentRepository.save(payment);

	// Publish event
	paymentStatusPublisher.publish(
		new PaymentStatusEvent(orderId, PaymentStatus.REFUNDED, payment.getProvider(), payment.getPaymentIntentId()));
    }

    @Transactional
    public void createRefund(Long orderId, Payment payment, Refund.RefundType type,
									String reason, Refund.RefundMethod method, Refund.RefundStatus status, String createdBy) {
	Order order = orderRepository.findById(orderId)
		.orElseThrow(() -> new NoSuchElementException("Order not found"));

	Refund refund = new Refund();
	refund.setOrder(order);
	refund.setPaymentTransactionId(payment.getPaymentIntentId());
	refund.setAmount(payment.getAmount());
	refund.setCurrency(payment.getCurrency());
	refund.setType(type);
	refund.setReason(reason);
	refund.setMethod(method);
	refund.setStatus(status);
	refund.setCreatedBy(createdBy);

	refundRepository.save(refund);
    }
}
