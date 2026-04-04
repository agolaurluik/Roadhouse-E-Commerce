package com.roadhousestrings.ecommerce_app.modules.payment;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.roadhousestrings.ecommerce_app.modules.payment.dto.PaymentConfirmRequest;
import com.roadhousestrings.ecommerce_app.modules.payment.dto.RefundResponse;
import com.roadhousestrings.ecommerce_app.modules.payment.dto.StripeIntentRequest;
import com.roadhousestrings.ecommerce_app.modules.payment.dto.StripeIntentResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

	private final PaymentService paymentService;
	private final RefundService refundService;

	public PaymentController(PaymentService paymentService, RefundService refundService) {
		this.paymentService = paymentService;
		this.refundService = refundService;
	}

	@PostMapping("/stripe/intent")
	public ResponseEntity<StripeIntentResponse> createStripeIntent(@Valid @RequestBody StripeIntentRequest request)
			throws Exception {
		String clientSecret = paymentService.createStripePaymentIntent(request.getOrderId());
		return ResponseEntity.ok(new StripeIntentResponse(clientSecret));
	}

	@PostMapping("/confirm")
	public ResponseEntity<Payment> confirmPayment(@Valid @RequestBody PaymentConfirmRequest request) {
		return ResponseEntity.ok(paymentService.confirmPayment(request));
	}

	@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
	@GetMapping("/refunds")
	public ResponseEntity<List<RefundResponse>> listAllRefunds() {
		return ResponseEntity.ok(refundService.getAllRefunds());
	}
}

