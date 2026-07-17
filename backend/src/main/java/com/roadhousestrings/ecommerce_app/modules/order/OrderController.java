package com.roadhousestrings.ecommerce_app.modules.order;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.roadhousestrings.ecommerce_app.modules.order.Order.OrderStatus;
import com.roadhousestrings.ecommerce_app.modules.order.dto.CheckoutRequest;
import com.roadhousestrings.ecommerce_app.modules.order.dto.CheckoutResponse;
import com.roadhousestrings.ecommerce_app.modules.order.dto.DeliveryOptionUpsertRequest;
import com.roadhousestrings.ecommerce_app.modules.order.dto.ManualRefundRequest;
import com.roadhousestrings.ecommerce_app.modules.order.dto.ManualRefundResponse;
import com.roadhousestrings.ecommerce_app.modules.order.dto.OrderResponse;
import com.roadhousestrings.ecommerce_app.modules.order.dto.OrderStatusUpdateRequest;
import com.roadhousestrings.ecommerce_app.modules.order.dto.PaginatedOrderResponse;
import com.roadhousestrings.ecommerce_app.modules.order.dto.ProductReservationSummary;
import com.roadhousestrings.ecommerce_app.modules.order.dto.ReservationResponse;
import com.roadhousestrings.ecommerce_app.modules.order.dto.ShippingOptionResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class OrderController {

	private final OrderService orderService;
	private final ShippingService shippingService;
	private final OrderStockReservationService reservationService;

	public OrderController(OrderService orderService,
			ShippingService shippingService,
			OrderStockReservationService reservationService) {
		this.orderService = orderService;
		this.shippingService = shippingService;
		this.reservationService = reservationService;
	}

	@PostMapping("/checkout")
	public ResponseEntity<CheckoutResponse> checkout(
			@Valid @RequestBody CheckoutRequest request,
			@RequestHeader(value = "X-Guest-Token", required = false) String guestToken,
			Authentication authentication) {
		String email = authentication != null ? authentication.getName() : null;
		return ResponseEntity.ok(orderService.checkout(request, guestToken, email));
	}

	@PostMapping("/checkout/reserve")
	public ResponseEntity<ReservationResponse> reserveCheckout(
			@RequestHeader(value = "X-Guest-Token", required = false) String guestToken,
			Authentication authentication) {
		String email = authentication != null ? authentication.getName() : null;
		return ResponseEntity.ok(orderService.reserveCheckout(guestToken, email));
	}

	@PostMapping("/checkout/release")
	public ResponseEntity<Void> releaseCheckoutReservation(
			@RequestHeader(value = "X-Guest-Token", required = false) String guestToken,
			Authentication authentication) {
		String email = authentication != null ? authentication.getName() : null;
		orderService.releaseCheckoutReservation(guestToken, email);
		return ResponseEntity.ok().build();
	}

	@GetMapping("/checkout/shipping-options")
	public ResponseEntity<List<ShippingOptionResponse>> shippingOptions() {
		return ResponseEntity.ok(shippingService.listOptions());
	}

	@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
	@GetMapping("/admin/delivery-options")
	public ResponseEntity<List<ShippingOptionResponse>> listDeliveryOptionsForAdmin() {
		return ResponseEntity.ok(shippingService.listAllOptions());
	}

	@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
	@PutMapping("/checkout/shipping-options/{id}")
	public ResponseEntity<ShippingOptionResponse> updateShippingOption(
			@PathVariable String id,
			@Valid @RequestBody DeliveryOptionUpsertRequest request) {
		return ResponseEntity.ok(shippingService.upsertOption(id, request));
	}

	@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
	@PostMapping("/admin/delivery-options")
	public ResponseEntity<ShippingOptionResponse> createOrUpdateDeliveryOption(
			@Valid @RequestBody DeliveryOptionUpsertRequest request) {
		return ResponseEntity.ok(shippingService.upsertOption(request));
	}

	@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
	@DeleteMapping("/admin/delivery-options/{id}")
	public ResponseEntity<Void> deleteDeliveryOption(@PathVariable String id) {
		shippingService.deleteOption(id);
		return ResponseEntity.noContent().build();
	}

	@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
	@GetMapping("/orders/admin")
	public ResponseEntity<PaginatedOrderResponse> listAllOrders(
			@RequestParam(value = "search", required = false) String search,
			@RequestParam(value = "status", required = false) OrderStatus status,
			@RequestParam(value = "from", required = false) Instant from,
			@RequestParam(value = "to", required = false) Instant to,
			@RequestParam(value = "page", defaultValue = "0") int page,
			@RequestParam(value = "size", defaultValue = "20") int size,
			@RequestParam(value = "sort", defaultValue = "createdAt,desc") String sort) {

		String[] sortParts = sort.split(",");
		Sort.Direction direction = sortParts.length > 1 && sortParts[1].equalsIgnoreCase("asc")
			? Sort.Direction.ASC
			: Sort.Direction.DESC;
		String sortField = sortParts[0];

		Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortField));
		return ResponseEntity.ok(orderService.listAllOrders(search, status, from, to, pageable));
	}

	@GetMapping("/orders/me")
	public ResponseEntity<PaginatedOrderResponse> listOrders(
			Authentication authentication,
			@RequestParam(value = "status", required = false) OrderStatus status,
			@RequestParam(value = "from", required = false) Instant from,
			@RequestParam(value = "to", required = false) Instant to,
			@RequestParam(value = "page", defaultValue = "0") int page,
			@RequestParam(value = "size", defaultValue = "10") int size,
			@RequestParam(value = "sort", defaultValue = "createdAt,desc") String sort) {
		
		// Parse sort parameter (format: "fieldName,direction")
		String[] sortParts = sort.split(",");
		Sort.Direction direction = sortParts.length > 1 && sortParts[1].equalsIgnoreCase("asc") 
			? Sort.Direction.ASC 
			: Sort.Direction.DESC;
		String sortField = sortParts[0];
		
		Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortField));
		return ResponseEntity.ok(orderService.listOrdersForUser(authentication.getName(), status, from, to, pageable));
	}

	@GetMapping("/orders/me/{orderId}")
	public ResponseEntity<OrderResponse> getOrder(
			@PathVariable Long orderId,
			Authentication authentication) {
		return ResponseEntity.ok(orderService.getOrderForUser(orderId, authentication.getName()));
	}

	@GetMapping("/orders/track")
	public ResponseEntity<OrderResponse> trackOrder(
			@RequestParam("orderNumber") String orderNumber,
			@RequestParam("email") String email) {
		return ResponseEntity.ok(orderService.getOrderForGuest(orderNumber, email));
	}

	@PostMapping("/orders/me/{orderId}/cancel")
	public ResponseEntity<OrderResponse> cancelOrder(
			@PathVariable Long orderId,
			Authentication authentication) {
		return ResponseEntity.ok(orderService.cancelOrder(orderId, authentication.getName()));
	}

	@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
	@PutMapping("/orders/{orderId}/status")
	public ResponseEntity<OrderResponse> updateOrderStatus(
			@PathVariable Long orderId,
			@Valid @RequestBody OrderStatusUpdateRequest request) {
		return ResponseEntity.ok(orderService.updateOrderStatus(orderId, request.getStatus()));
	}

	@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
	@GetMapping("/admin/reservations")
	public ResponseEntity<List<ProductReservationSummary>> getAllActiveReservations() {
		return ResponseEntity.ok(reservationService.getAllActiveReservations());
	}

	@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
	@GetMapping("/admin/reservations/product/{productId}")
	public ResponseEntity<ProductReservationSummary> getReservationsForProduct(@PathVariable Long productId) {
		return ResponseEntity.ok(reservationService.getReservationsForProduct(productId));
	}

	@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
	@PostMapping("/orders/{orderId}/refund/manual")
	public ResponseEntity<ManualRefundResponse> processManualRefund(
			@PathVariable Long orderId,
			@Valid @RequestBody ManualRefundRequest request,
			Authentication authentication) {
		String adminEmail = authentication != null ? authentication.getName() : "admin";
		return ResponseEntity.ok(orderService.processManualRefund(orderId, request, adminEmail));
	}
}
