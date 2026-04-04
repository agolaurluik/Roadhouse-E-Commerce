package com.roadhousestrings.ecommerce_app.modules.cart;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.roadhousestrings.ecommerce_app.modules.cart.dto.CartItemRequest;
import com.roadhousestrings.ecommerce_app.modules.cart.dto.GuestCartTokenResponse;

@RestController
@RequestMapping("/api/cart")
public class CartController {

	private final CartService cartService;

	public CartController(CartService cartService) {
		this.cartService = cartService;
	}

	@GetMapping("/me")
	public ResponseEntity<Cart> getMyCart(Authentication authentication) {
		return ResponseEntity.ok(cartService.getOrCreateActiveCartForUserEmail(authentication.getName()));
	}

	@PostMapping("/me/items")
	public ResponseEntity<Cart> addItemForUser(@RequestBody CartItemRequest request, Authentication authentication) {
		return ResponseEntity.ok(cartService.addItemForUser(authentication.getName(), request.getProductId(), request.getQuantity()));
	}

	@PutMapping("/me/items")
	public ResponseEntity<Cart> updateItemForUser(@RequestBody CartItemRequest request, Authentication authentication) {
		return ResponseEntity.ok(cartService.updateItemQuantityForUser(authentication.getName(), request.getProductId(), request.getQuantity()));
	}

	@DeleteMapping("/me/items/{productId}")
	public ResponseEntity<Cart> removeItemForUser(@PathVariable Long productId, Authentication authentication) {
		return ResponseEntity.ok(cartService.removeItemForUser(authentication.getName(), productId));
	}

	@DeleteMapping("/me/items")
	public ResponseEntity<Void> clearCartForUser(Authentication authentication) {
		cartService.clearCartForUser(authentication.getName());
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/guest")
	public ResponseEntity<GuestCartTokenResponse> createGuestCart() {
		String guestToken = cartService.createGuestCartAndReturnToken();
		return ResponseEntity.ok(new GuestCartTokenResponse(guestToken));
	}

	@GetMapping("/guest")
	public ResponseEntity<Cart> getGuestCart(@RequestHeader("X-Guest-Token") String guestToken) {
		return ResponseEntity.ok(cartService.getOrCreateActiveCartForGuest(guestToken));
	}

	@PostMapping("/guest/items")
	public ResponseEntity<Cart> addItemForGuest(@RequestHeader("X-Guest-Token") String guestToken,
			@RequestBody CartItemRequest request) {
		return ResponseEntity.ok(cartService.addItemForGuest(guestToken, request.getProductId(), request.getQuantity()));
	}

	@PutMapping("/guest/items")
	public ResponseEntity<Cart> updateItemForGuest(@RequestHeader("X-Guest-Token") String guestToken,
			@RequestBody CartItemRequest request) {
		return ResponseEntity.ok(cartService.updateItemQuantityForGuest(guestToken, request.getProductId(), request.getQuantity()));
	}

	@DeleteMapping("/guest/items/{productId}")
	public ResponseEntity<Cart> removeItemForGuest(@RequestHeader("X-Guest-Token") String guestToken,
			@PathVariable Long productId) {
		return ResponseEntity.ok(cartService.removeItemForGuest(guestToken, productId));
	}

	@DeleteMapping("/guest/items")
	public ResponseEntity<Void> clearCartForGuest(@RequestHeader("X-Guest-Token") String guestToken) {
		cartService.clearCartForGuest(guestToken);
		return ResponseEntity.noContent().build();
	}
}
