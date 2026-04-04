package com.roadhousestrings.ecommerce_app.modules.payment;

import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.roadhousestrings.ecommerce_app.modules.payment.Payment.PaymentProvider;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment.PaymentStatus;
import com.roadhousestrings.ecommerce_app.modules.payment.dto.PaymentConfirmRequest;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.PaymentIntent;
import com.stripe.model.StripeObject;
import com.stripe.net.Webhook;

@RestController
@RequestMapping("/api/payments/stripe")
public class StripeWebhookController {
    private static final Logger logger = Logger.getLogger(StripeWebhookController.class.getName());

    private final PaymentService paymentService;

    @Value("${app.stripe.webhook-secret:}")
    private String stripeWebhookSecret;

    public StripeWebhookController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/webhook")
    public ResponseEntity<String> handleWebhook(@RequestBody String payload,
            @RequestHeader("Stripe-Signature") String signatureHeader) {
        if (stripeWebhookSecret == null || stripeWebhookSecret.isBlank()) {
            logger.warning("Stripe webhook secret not configured");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Webhook secret not configured");
        }

        Event event;
        try {
            event = Webhook.constructEvent(payload, signatureHeader, stripeWebhookSecret);
        } catch (SignatureVerificationException ex) {
            logger.log(Level.WARNING, "Invalid Stripe signature", ex);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid signature");
        }

        if ("payment_intent.succeeded".equals(event.getType())) {
            handlePaymentIntent(event, PaymentStatus.SUCCESS, null);
        } else if ("payment_intent.payment_failed".equals(event.getType())) {
            handlePaymentIntent(event, PaymentStatus.FAILURE, "payment_intent.payment_failed");
        }

        return ResponseEntity.ok("received");
    }

    private void handlePaymentIntent(Event event, PaymentStatus status, String fallbackFailureReason) {
        EventDataObjectDeserializer deserializer = event.getDataObjectDeserializer();
        Optional<StripeObject> dataObject = deserializer.getObject();
        if (dataObject.isEmpty() || !(dataObject.get() instanceof PaymentIntent)) {
            logger.warning("Stripe webhook payload missing PaymentIntent");
            return;
        }

        PaymentIntent intent = (PaymentIntent) dataObject.get();
        String orderIdValue = intent.getMetadata() != null ? intent.getMetadata().get("order_id") : null;
        if (orderIdValue == null || orderIdValue.isBlank()) {
            logger.warning("Stripe PaymentIntent missing metadata.order_id");
            return;
        }

        long orderId;
        try {
            orderId = Long.parseLong(orderIdValue);
        } catch (NumberFormatException ex) {
            logger.log(Level.WARNING, "Invalid order_id metadata: " + orderIdValue, ex);
            return;
        }

        PaymentConfirmRequest request = new PaymentConfirmRequest();
        request.setOrderId(orderId);
        request.setProvider(PaymentProvider.STRIPE);
        request.setStatus(status);
        request.setPaymentIntentId(intent.getId());
        if (status == PaymentStatus.FAILURE) {
            String reason = fallbackFailureReason;
            if (intent.getLastPaymentError() != null && intent.getLastPaymentError().getMessage() != null) {
                reason = intent.getLastPaymentError().getMessage();
            }
            request.setFailureReason(reason);
        }

        paymentService.confirmPayment(request);
    }
}
