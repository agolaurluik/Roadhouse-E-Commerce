package com.roadhousestrings.ecommerce_app.modules.cart;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.roadhousestrings.ecommerce_app.modules.product.Product;
import com.roadhousestrings.ecommerce_app.modules.product.ProductRepository;
import com.roadhousestrings.ecommerce_app.modules.order.OrderStockReservationService;
import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;
import com.roadhousestrings.ecommerce_app.shared.exception.custom.InsufficientStockException;
import com.roadhousestrings.ecommerce_app.shared.security.TokenHasher;

@Service
public class CartService {
	private static final Duration GUEST_CART_RETENTION = Duration.ofDays(7);

	@Autowired
	private CartRepository cartRepository;

	@Autowired
	private CartItemRepository cartItemRepository;

	@Autowired
	private ProductRepository productRepository;

	@Autowired
	private OrderStockReservationService reservationService;

	@Autowired
	private UserRepository userRepository;

	public Cart getActiveCartForUser(Long userId) {
		return cartRepository.findByUserIdAndStatusWithItems(userId, Cart.CartStatus.ACTIVE)
				.orElseThrow(() -> new NoSuchElementException("Active cart not found for user id: " + userId));
	}

	@Transactional
	public Cart getActiveCartForGuest(String guestToken) {
		return findActiveGuestCartByToken(requireGuestToken(guestToken))
				.orElseThrow(() -> new NoSuchElementException("Active cart not found for guest token"));
	}

	@Transactional
	public Cart getOrCreateActiveCartForUser(Long userId) {
		return cartRepository.findByUserIdAndStatusWithItems(userId, Cart.CartStatus.ACTIVE)
				.orElseGet(() -> createUserCart(userId));
	}

	@Transactional
	public Cart getOrCreateActiveCartForGuest(String guestToken) {
		if (guestToken != null && !guestToken.isBlank()) {
			return findActiveGuestCartByToken(guestToken)
					.orElseGet(() -> createGuestCart(guestToken));
		}
		return createGuestCart(null);
	}

	@Transactional
	public Cart getOrCreateActiveCartForUserEmail(String email) {
		User user = userRepository.findByEmail(Objects.requireNonNull(email, "email"))
				.orElseThrow(() -> new NoSuchElementException("User not found with email: " + email));
		return getOrCreateActiveCartForUser(user.getId());
	}

	@Transactional
	public Cart createGuestCart(String guestToken) {
		Cart cart = new Cart();
		String finalToken = guestToken != null && !guestToken.isBlank() ? guestToken : generateGuestToken();
		cart.setGuestToken(null);
		cart.setGuestTokenHash(TokenHasher.hashToken(finalToken));
		cart.setStatus(Cart.CartStatus.ACTIVE);
		cart.setCreatedAt(Instant.now());
		cart.setUpdatedAt(Instant.now());
		return cartRepository.save(cart);
	}

	@Transactional
	public String createGuestCartAndReturnToken() {
		String guestToken = generateGuestToken();
		createGuestCart(guestToken);
		return guestToken;
	}

	@Transactional
	public Cart createUserCart(Long userId) {
		User user = userRepository.findById(Objects.requireNonNull(userId, "userId"))
				.orElseThrow(() -> new NoSuchElementException("User not found with id: " + userId));
		Cart cart = new Cart();
		cart.setUser(user);
		cart.setStatus(Cart.CartStatus.ACTIVE);
		cart.setCreatedAt(Instant.now());
		cart.setUpdatedAt(Instant.now());
		return cartRepository.save(cart);
	}

	@Transactional
	public Cart addItemForUser(String email, Long productId, int quantity) {
		Cart cart = getOrCreateActiveCartForUserEmail(email);
		return addItemToCart(cart, productId, quantity);
	}

	@Transactional
	public Cart addItemForGuest(String guestToken, Long productId, int quantity) {
		Cart cart = getOrCreateActiveCartForGuest(requireGuestToken(guestToken));
		return addItemToCart(cart, productId, quantity);
	}

	@Transactional
	public Cart updateItemQuantityForUser(String email, Long productId, int quantity) {
		Cart cart = getOrCreateActiveCartForUserEmail(email);
		return updateItemQuantityInCart(cart, productId, quantity);
	}

	@Transactional
	public Cart updateItemQuantityForGuest(String guestToken, Long productId, int quantity) {
		Cart cart = getOrCreateActiveCartForGuest(requireGuestToken(guestToken));
		return updateItemQuantityInCart(cart, productId, quantity);
	}

	@Transactional
	public Cart removeItemForUser(String email, Long productId) {
		Cart cart = getOrCreateActiveCartForUserEmail(email);
		return removeItemFromCart(cart, productId);
	}

	@Transactional
	public Cart removeItemForGuest(String guestToken, Long productId) {
		Cart cart = getOrCreateActiveCartForGuest(requireGuestToken(guestToken));
		return removeItemFromCart(cart, productId);
	}

	@Transactional
	public void clearCartForUser(String email) {
		Cart cart = getOrCreateActiveCartForUserEmail(email);
		clearCartItems(cart);
	}

	@Transactional
	public void clearCartForGuest(String guestToken) {
		findActiveGuestCartByToken(requireGuestToken(guestToken)).ifPresent(this::clearCartItems);
	}

	@Transactional
	public void clearCartForGuestHash(String guestTokenHash) {
		if (guestTokenHash == null || guestTokenHash.isBlank()) {
			return;
		}
		cartRepository.findByGuestTokenHashAndStatusWithItems(guestTokenHash, Cart.CartStatus.ACTIVE)
				.ifPresent(this::clearCartItems);
	}

	private Cart addItemToCart(Cart cart, Long productId, int quantity) {
		if (quantity <= 0) {
			throw new IllegalArgumentException("Quantity must be greater than zero");
		}
		Long cartId = cart.getId();
		Product product = productRepository.findById(Objects.requireNonNull(productId, "productId"))
				.orElseThrow(() -> new NoSuchElementException("Product not found with id: " + productId));

		CartItem item = cartItemRepository.findByCartIdAndProductId(cartId, productId)
				.orElseGet(() -> {
					CartItem newItem = new CartItem();
					newItem.setCart(cart);
					newItem.setProduct(product);
					newItem.setUnitPrice(resolveUnitPrice(product));
					newItem.setQuantity(0);
					return newItem;
				});

		int availableStock = reservationService.getAvailableStock(product);
		int desiredQuantity = item.getQuantity() + quantity;
		if (availableStock < desiredQuantity) {
			throw new InsufficientStockException(product.getName(), availableStock, desiredQuantity);
		}

		item.setQuantity(desiredQuantity);
		cart.addItem(item);
		cart.setUpdatedAt(Instant.now());
		return cartRepository.save(cart);
	}

	private Cart updateItemQuantityInCart(Cart cart, Long productId, int quantity) {
		Long cartId = cart.getId();
		CartItem item = cartItemRepository.findByCartIdAndProductId(cartId, productId)
				.orElseThrow(() -> new NoSuchElementException("Item not found in cart"));

		if (quantity <= 0) {
			cart.removeItem(item);
			cartItemRepository.delete(Objects.requireNonNull(item, "item"));
		} else {
			// Validate stock availability for the new quantity
			Product product = item.getProduct();
			int availableStock = reservationService.getAvailableStock(product);
			if (availableStock < quantity) {
				throw new InsufficientStockException(product.getName(), availableStock, quantity);
			}
			item.setQuantity(quantity);
		}
		cart.setUpdatedAt(Instant.now());
		return cartRepository.save(cart);
	}

	private Cart removeItemFromCart(Cart cart, Long productId) {
		Long cartId = cart.getId();
		CartItem item = cartItemRepository.findByCartIdAndProductId(cartId, productId)
				.orElseThrow(() -> new NoSuchElementException("Item not found in cart"));
		cart.removeItem(item);
		cartItemRepository.delete(Objects.requireNonNull(item, "item"));
		cart.setUpdatedAt(Instant.now());
		return cartRepository.save(cart);
	}

	private void clearCartItems(Cart cart) {
		Long cartId = cart.getId();
		cartItemRepository.deleteByCartId(cartId);
		cart.getItems().clear();
		cart.setUpdatedAt(Instant.now());
		cartRepository.save(cart);
	}

	private String requireGuestToken(String guestToken) {
		if (guestToken == null || guestToken.isBlank()) {
			throw new IllegalArgumentException("Guest token is required");
		}
		return guestToken;
	}

	private Optional<Cart> findActiveGuestCartByToken(String guestToken) {
		String guestTokenHash = TokenHasher.hashToken(guestToken);
		Optional<Cart> hashedCart = cartRepository.findByGuestTokenHashAndStatusWithItems(guestTokenHash,
				Cart.CartStatus.ACTIVE);
		if (hashedCart.isPresent()) {
			return filterExpiredGuestCart(hashedCart.get());
		}

		Optional<Cart> legacyCart = cartRepository.findByGuestTokenAndStatusWithItems(guestToken, Cart.CartStatus.ACTIVE);
		if (legacyCart.isPresent()) {
			Optional<Cart> activeLegacyCart = filterExpiredGuestCart(legacyCart.get());
			if (activeLegacyCart.isPresent()) {
				return Optional.of(migrateLegacyGuestToken(activeLegacyCart.get(), guestToken));
			}
			return Optional.empty();
		}

		List<Cart> candidates = cartRepository.findByStatusAndGuestTokenHashIsNotNullAndUserIsNull(Cart.CartStatus.ACTIVE);
		for (Cart candidate : candidates) {
			if (TokenHasher.verifyToken(guestToken, candidate.getGuestTokenHash())) {
				if (isExpiredGuestCart(candidate)) {
					cartRepository.delete(candidate);
					return Optional.empty();
				}
				Cart migrated = migrateLegacyGuestToken(candidate, guestToken);
				return cartRepository.findByIdWithItems(migrated.getId());
			}
		}

		return Optional.empty();
	}

	private Cart migrateLegacyGuestToken(Cart cart, String guestToken) {
		boolean needsHashUpgrade = cart.getGuestTokenHash() == null
				|| cart.getGuestTokenHash().isBlank()
				|| TokenHasher.isLegacyBcryptHash(cart.getGuestTokenHash());

		boolean hasLegacyPlainToken = cart.getGuestToken() != null && !cart.getGuestToken().isBlank();

		if (needsHashUpgrade || hasLegacyPlainToken) {
			cart.setGuestTokenHash(TokenHasher.hashToken(guestToken));
			cart.setGuestToken(null);
			cart.setUpdatedAt(Instant.now());
			return cartRepository.save(cart);
		}
		return cart;
	}

	private String generateGuestToken() {
		return UUID.randomUUID().toString().replace("-", "");
	}

	@Scheduled(fixedDelayString = "${cart.guest.cleanup-interval-ms:3600000}")
	@Transactional
	public void cleanupExpiredGuestCarts() {
		Instant cutoff = Instant.now().minus(GUEST_CART_RETENTION);
		List<Cart> expiredGuestCarts = cartRepository.findByStatusAndUserIsNullAndUpdatedAtBefore(Cart.CartStatus.ACTIVE,
				cutoff);
		if (!expiredGuestCarts.isEmpty()) {
			cartRepository.deleteAll(expiredGuestCarts);
		}
	}

	private Optional<Cart> filterExpiredGuestCart(Cart cart) {
		if (isExpiredGuestCart(cart)) {
			cartRepository.delete(cart);
			return Optional.empty();
		}
		return Optional.of(cart);
	}

	private boolean isExpiredGuestCart(Cart cart) {
		if (cart.getUser() != null) {
			return false;
		}
		Instant updatedAt = cart.getUpdatedAt();
		if (updatedAt == null) {
			return false;
		}
		return updatedAt.isBefore(Instant.now().minus(GUEST_CART_RETENTION));
	}

	private BigDecimal resolveUnitPrice(Product product) {
		return product.getSalePrice() != null ? product.getSalePrice() : product.getPrice();
	}
}
