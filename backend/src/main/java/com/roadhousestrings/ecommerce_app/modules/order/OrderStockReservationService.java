package com.roadhousestrings.ecommerce_app.modules.order;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.roadhousestrings.ecommerce_app.modules.cart.Cart;
import com.roadhousestrings.ecommerce_app.modules.cart.CartItem;
import com.roadhousestrings.ecommerce_app.modules.order.Order.OrderStatus;
import com.roadhousestrings.ecommerce_app.modules.order.OrderStockReservation.ReservationStatus;
import com.roadhousestrings.ecommerce_app.modules.order.dto.ProductReservationSummary;
import com.roadhousestrings.ecommerce_app.modules.order.dto.ReservationDebugInfo;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment.PaymentStatus;
import com.roadhousestrings.ecommerce_app.modules.payment.PaymentRepository;
import com.roadhousestrings.ecommerce_app.modules.product.Product;
import com.roadhousestrings.ecommerce_app.modules.product.ProductRepository;
import com.roadhousestrings.ecommerce_app.shared.exception.custom.InsufficientStockException;
import java.util.stream.Collectors;

@Service
public class OrderStockReservationService {
    private static final Duration RESERVATION_DURATION = Duration.ofMinutes(15);
    private static final String SHA256_PREFIX = "sha256:";
    private static final HexFormat HEX = HexFormat.of();

    private final OrderStockReservationRepository reservationRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;

    public OrderStockReservationService(OrderStockReservationRepository reservationRepository,
            ProductRepository productRepository,
            OrderRepository orderRepository,
            PaymentRepository paymentRepository) {
        this.reservationRepository = reservationRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
    }

    public int getAvailableStock(Product product) {
        int stock = product.getStockQuantity() != null ? product.getStockQuantity() : 0;
        int reserved = reservationRepository.sumActiveQuantityByProductId(product.getId(), ReservationStatus.ACTIVE, Instant.now());
        return Math.max(0, stock - reserved);
    }

    public int getAvailableStockForCart(Product product, Cart cart) {
        int stock = product.getStockQuantity() != null ? product.getStockQuantity() : 0;
        Instant now = Instant.now();
        int totalReserved = reservationRepository.sumActiveQuantityByProductId(product.getId(), ReservationStatus.ACTIVE, now);

        String cartIdentifier = cart != null
                ? resolveCartIdentifier(cart)
                : null;

        int ownReserved = 0;
        if (cartIdentifier != null && !cartIdentifier.isBlank()) {
            ownReserved = reservationRepository.sumActiveQuantityByProductIdAndCartIdentifier(
                    product.getId(), cartIdentifier, ReservationStatus.ACTIVE, now);
        }

        return Math.max(0, stock - totalReserved + ownReserved);
    }

    @Transactional
    public Instant reserveForCart(Cart cart) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(RESERVATION_DURATION);
        String cartIdentifier = resolveCartIdentifier(cart);

        // Release any existing active reservations for this cart
        List<OrderStockReservation> existing = reservationRepository.findByCartIdentifierAndStatus(
                cartIdentifier, ReservationStatus.ACTIVE);
        for (OrderStockReservation reservation : existing) {
            reservation.setStatus(ReservationStatus.RELEASED);
        }
        if (!existing.isEmpty()) {
            reservationRepository.saveAll(existing);
        }

        // Create new reservations with pessimistic locking to prevent race conditions
        List<OrderStockReservation> reservations = new ArrayList<>();
        for (CartItem item : cart.getItems()) {
            // ✅ PESSIMISTIC LOCKING: Lock product while checking and reserving stock
            // This ensures no other transaction can modify stockQuantity until we're done
            Product product = productRepository.findByIdForUpdate(item.getProduct().getId())
                    .orElseThrow(() -> new IllegalArgumentException("Product not found for reservation"));
            int available = getAvailableStock(product);
            int requested = item.getQuantity();
            if (available < requested) {
                throw new InsufficientStockException(product.getName(), available, requested);
            }
            OrderStockReservation reservation = new OrderStockReservation();
            reservation.setCartIdentifier(cartIdentifier);
            reservation.setProduct(product);
            reservation.setQuantity(requested);
            reservation.setStatus(ReservationStatus.ACTIVE);
            reservation.setExpiresAt(expiresAt);
            reservations.add(reservation);
        }

        reservationRepository.saveAll(reservations);
        return expiresAt;
    }

    @Transactional
    public Instant reserveForOrder(Order order) {
        // Try to link existing cart reservations to this order
        String cartIdentifier = resolveOrderIdentifier(order);

        List<OrderStockReservation> cartReservations = reservationRepository.findByCartIdentifierAndStatus(
                cartIdentifier, ReservationStatus.ACTIVE);

        // If cart reservations exist and are still valid, link them to the order
        if (!cartReservations.isEmpty()) {
            Instant now = Instant.now();
            boolean allValid = cartReservations.stream().allMatch(r -> r.getExpiresAt().isAfter(now));
            if (allValid) {
                for (OrderStockReservation reservation : cartReservations) {
                    reservation.setOrder(order);
                    reservation.setCartIdentifier(null); // Clear cart identifier since it's now linked to order
                }
                reservationRepository.saveAll(cartReservations);
                // Return the earliest expiry time
                return cartReservations.get(0).getExpiresAt();
            }
        }

        // Otherwise, create new reservations (fallback for cases where cart reservation wasn't created)
        // ✅ PESSIMISTIC LOCKING: Lock products while checking and reserving stock
        Instant now = Instant.now();
        Instant expiresAt = now.plus(RESERVATION_DURATION);
        List<OrderStockReservation> reservations = new ArrayList<>();

        for (OrderItem item : order.getItems()) {
            // Lock product to prevent concurrent modifications to stockQuantity
            Product product = productRepository.findByIdForUpdate(item.getProduct().getId())
                    .orElseThrow(() -> new IllegalArgumentException("Product not found for reservation"));
            int available = getAvailableStock(product);
            int requested = item.getQuantity();
            if (available < requested) {
                throw new InsufficientStockException(product.getName(), available, requested);
            }
            OrderStockReservation reservation = new OrderStockReservation();
            reservation.setOrder(order);
            reservation.setProduct(product);
            reservation.setQuantity(requested);
            reservation.setStatus(ReservationStatus.ACTIVE);
            reservation.setExpiresAt(expiresAt);
            reservations.add(reservation);
        }

        reservationRepository.saveAll(reservations);
        return expiresAt;
    }

    @Transactional
    public void releaseForOrder(Order order) {
        List<OrderStockReservation> reservations = reservationRepository.findByOrderIdAndStatus(order.getId(), ReservationStatus.ACTIVE);
        if (reservations.isEmpty()) {
            return;
        }
        for (OrderStockReservation reservation : reservations) {
            reservation.setStatus(ReservationStatus.RELEASED);
        }
        reservationRepository.saveAll(reservations);
    }

    @Transactional
    public void releaseForCart(Cart cart) {
        String cartIdentifier = resolveCartIdentifier(cart);

        List<OrderStockReservation> reservations = reservationRepository.findByCartIdentifierAndStatus(
                cartIdentifier, ReservationStatus.ACTIVE);
        if (reservations.isEmpty()) {
            return;
        }
        for (OrderStockReservation reservation : reservations) {
            reservation.setStatus(ReservationStatus.RELEASED);
        }
        reservationRepository.saveAll(reservations);
    }

    @Transactional
    public boolean consumeForOrder(Order order) {
        List<OrderStockReservation> reservations = reservationRepository.findByOrderIdAndStatus(order.getId(), ReservationStatus.ACTIVE);
        if (reservations.isEmpty()) {
            return false;
        }
        for (OrderStockReservation reservation : reservations) {
            reservation.setStatus(ReservationStatus.CONSUMED);
        }
        reservationRepository.saveAll(reservations);
        return true;
    }

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void releaseExpiredReservations() {
        Instant now = Instant.now();
        List<OrderStockReservation> expired = reservationRepository.findByStatusAndExpiresAtBefore(ReservationStatus.ACTIVE, now);
        if (expired.isEmpty()) {
            return;
        }

        Set<Long> orderIds = new HashSet<>();
        for (OrderStockReservation reservation : expired) {
            reservation.setStatus(ReservationStatus.RELEASED);
            if (reservation.getOrder() != null) {
                orderIds.add(reservation.getOrder().getId());
            }
        }
        reservationRepository.saveAll(expired);

        for (Long orderId : orderIds) {
            orderRepository.findById(Objects.requireNonNull(orderId, "orderId")).ifPresent(order -> {
                if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
                    Payment payment = paymentRepository.findByOrderId(orderId).orElse(null);
                    
                    // Only mark as failed if payment hasn't succeeded
                    // (payment could have succeeded just before reservation expired)
                    if (payment == null || payment.getStatus() != PaymentStatus.SUCCESS) {
                        order.setStatus(OrderStatus.PAYMENT_FAILED);
                        orderRepository.save(order);
                        if (payment != null && payment.getStatus() == PaymentStatus.PENDING) {
                            payment.setStatus(PaymentStatus.FAILURE);
                            payment.setFailureReason("Payment reservation expired");
                            paymentRepository.save(payment);
                        }
                    }
                }
            });
        }
    }

    public List<ProductReservationSummary> getAllActiveReservations() {
        Instant now = Instant.now();
        List<Product> products = productRepository.findAll();
        
        return products.stream()
            .map(product -> {
                int totalStock = product.getStockQuantity() != null ? product.getStockQuantity() : 0;
                int activeReservations = reservationRepository.sumActiveQuantityByProductId(
                    product.getId(), ReservationStatus.ACTIVE, now);
                int availableStock = Math.max(0, totalStock - activeReservations);
                
                List<OrderStockReservation> productReservations = reservationRepository
                    .findAll()
                    .stream()
                    .filter(r -> r.getProduct().getId().equals(product.getId()) 
                              && r.getStatus() == ReservationStatus.ACTIVE
                              && r.getExpiresAt().isAfter(now))
                    .collect(Collectors.toList());
                
                List<ReservationDebugInfo> reservationInfos = productReservations.stream()
                    .map(r -> new ReservationDebugInfo(
                        r.getId(),
                        product.getId(),
                        product.getName(),
                        r.getQuantity(),
                        r.getStatus().name(),
                        r.getCartIdentifier(),
                        r.getOrder() != null ? r.getOrder().getId() : null,
                        r.getReservedAt(),
                        r.getExpiresAt()
                    ))
                    .collect(Collectors.toList());
                
                return new ProductReservationSummary(
                    product.getId(),
                    product.getName(),
                    totalStock,
                    activeReservations,
                    availableStock,
                    reservationInfos
                );
            })
            .filter(summary -> summary.activeReservations() > 0)
            .collect(Collectors.toList());
    }

    public ProductReservationSummary getReservationsForProduct(Long productId) {
        Product product = productRepository.findById(Objects.requireNonNull(productId, "productId"))
            .orElseThrow(() -> new IllegalArgumentException("Product not found"));
        
        Instant now = Instant.now();
        int totalStock = product.getStockQuantity() != null ? product.getStockQuantity() : 0;
        int activeReservations = reservationRepository.sumActiveQuantityByProductId(
            product.getId(), ReservationStatus.ACTIVE, now);
        int availableStock = Math.max(0, totalStock - activeReservations);
        
        List<OrderStockReservation> productReservations = reservationRepository
            .findAll()
            .stream()
            .filter(r -> r.getProduct().getId().equals(productId) 
                      && r.getStatus() == ReservationStatus.ACTIVE
                      && r.getExpiresAt().isAfter(now))
            .collect(Collectors.toList());
        
        List<ReservationDebugInfo> reservationInfos = productReservations.stream()
            .map(r -> new ReservationDebugInfo(
                r.getId(),
                product.getId(),
                product.getName(),
                r.getQuantity(),
                r.getStatus().name(),
                r.getCartIdentifier(),
                r.getOrder() != null ? r.getOrder().getId() : null,
                r.getReservedAt(),
                r.getExpiresAt()
            ))
            .collect(Collectors.toList());
        
        return new ProductReservationSummary(
            product.getId(),
            product.getName(),
            totalStock,
            activeReservations,
            availableStock,
            reservationInfos
        );
    }

    private String resolveCartIdentifier(Cart cart) {
        if (cart.getUser() != null) {
            return "user:" + cart.getUser().getId();
        }

        return resolveGuestIdentifier(cart.getGuestTokenHash(), cart.getGuestToken());
    }

    private String resolveOrderIdentifier(Order order) {
        if (order.getUser() != null) {
            return "user:" + order.getUser().getId();
        }

        return resolveGuestIdentifier(order.getGuestTokenHash(), order.getGuestToken());
    }

    private String resolveGuestIdentifier(String guestTokenHash, String guestToken) {
        if (guestTokenHash != null && !guestTokenHash.isBlank()) {
            if (guestTokenHash.startsWith(SHA256_PREFIX) && guestTokenHash.length() == SHA256_PREFIX.length() + 64) {
                // Strip the algorithm prefix so deterministic guest identifiers fit cart_identifier varchar(64).
                return guestTokenHash.substring(SHA256_PREFIX.length());
            }
            return sha256Hex("hash:" + guestTokenHash);
        }

        if (guestToken != null && !guestToken.isBlank()) {
            return sha256Hex("token:" + guestToken);
        }

        throw new IllegalArgumentException("Guest identifier is required");
    }

    private String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HEX.formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }
}
