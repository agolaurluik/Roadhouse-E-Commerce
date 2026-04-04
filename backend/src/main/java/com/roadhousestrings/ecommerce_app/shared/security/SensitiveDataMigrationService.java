package com.roadhousestrings.ecommerce_app.shared.security;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.roadhousestrings.ecommerce_app.modules.cart.Cart;
import com.roadhousestrings.ecommerce_app.modules.cart.CartRepository;
import com.roadhousestrings.ecommerce_app.modules.order.Order;
import com.roadhousestrings.ecommerce_app.modules.order.OrderAddress;
import com.roadhousestrings.ecommerce_app.modules.order.OrderRepository;
import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;
import com.roadhousestrings.ecommerce_app.modules.user.token.PasswordResetToken;
import com.roadhousestrings.ecommerce_app.modules.user.token.PasswordResetTokenRepository;
import com.roadhousestrings.ecommerce_app.modules.user.token.RefreshToken;
import com.roadhousestrings.ecommerce_app.modules.user.token.RefreshTokenRepository;

@Service
public class SensitiveDataMigrationService {

    private static final Logger log = LoggerFactory.getLogger(SensitiveDataMigrationService.class);

    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final JdbcTemplate jdbcTemplate;

    public SensitiveDataMigrationService(UserRepository userRepository,
            OrderRepository orderRepository,
            CartRepository cartRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            JdbcTemplate jdbcTemplate) {
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void migrateAllSensitiveData() {
        backfillNullVersions();
        migrateUsers();
        migrateOrders();
        migrateCarts();
        migrateRefreshTokens();
        migratePasswordResetTokens();
    }

    private void backfillNullVersions() {
        String[] versionedTables = {
                "users",
                "orders",
                "payments",
                "order_items",
                "carts",
                "cart_items",
                "product",
                "products"
        };

        for (String table : versionedTables) {
            if (!hasVersionColumn(table)) {
                continue;
            }

            int updated = jdbcTemplate.update("UPDATE " + table + " SET version = 0 WHERE version IS NULL");
            if (updated > 0) {
                log.info("Backfilled {} null version values in {}", updated, table);
            }
        }
    }

    private boolean hasVersionColumn(String table) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.columns " +
                        "WHERE table_schema = current_schema() AND table_name = ? AND column_name = 'version'",
                Integer.class,
                table);

        return count != null && count > 0;
    }

    private void migrateUsers() {
        List<User> users = userRepository.findAll();
        for (User user : users) {
            if (user.getVersion() == null) {
                user.setVersion(0L);
            }
            user.setEmail(SensitiveDataProtection.normalizeEmail(user.getEmail()));
            user.setEmailLookupHash(SensitiveDataProtection.emailLookupHash(user.getEmail()));
        }
        if (!users.isEmpty()) {
            userRepository.saveAll(users);
        }
    }

    private void migrateOrders() {
        List<Order> orders = orderRepository.findAll();
        for (Order order : orders) {
            if (order.getVersion() == null) {
                order.setVersion(0L);
            }
            order.setEmail(SensitiveDataProtection.normalizeEmail(order.getEmail()));
            order.setEmailLookupHash(SensitiveDataProtection.emailLookupHash(order.getEmail()));

            if ((order.getGuestTokenHash() == null || order.getGuestTokenHash().isBlank())
                    && order.getGuestToken() != null
                    && !order.getGuestToken().isBlank()) {
                order.setGuestTokenHash(TokenHasher.hashToken(order.getGuestToken()));
            }

            OrderAddress address = order.getShippingAddress();
            if (address != null) {
                address.setLine1(address.getLine1());
                address.setLine2(address.getLine2());
                address.setCity(address.getCity());
                address.setRegion(address.getRegion());
                address.setPostalCode(address.getPostalCode());
                address.setCountry(address.getCountry());
                order.setShippingAddress(address);
            }
        }
        if (!orders.isEmpty()) {
            orderRepository.saveAll(orders);
        }
    }

    private void migrateCarts() {
        List<Cart> carts = cartRepository.findAll();
        for (Cart cart : carts) {
            if (cart.getVersion() == null) {
                cart.setVersion(0L);
            }
            if ((cart.getGuestTokenHash() == null || cart.getGuestTokenHash().isBlank())
                    && cart.getGuestToken() != null
                    && !cart.getGuestToken().isBlank()) {
                cart.setGuestTokenHash(TokenHasher.hashToken(cart.getGuestToken()));
                cart.setGuestToken(null);
            }
        }
        if (!carts.isEmpty()) {
            cartRepository.saveAll(carts);
        }
    }

    private void migrateRefreshTokens() {
        List<RefreshToken> refreshTokens = refreshTokenRepository.findAll();
        for (RefreshToken token : refreshTokens) {
            token.setRefreshTokenHash(token.getRefreshTokenHash());
        }
        if (!refreshTokens.isEmpty()) {
            refreshTokenRepository.saveAll(refreshTokens);
        }
    }

    private void migratePasswordResetTokens() {
        List<PasswordResetToken> tokens = passwordResetTokenRepository.findAll();
        for (PasswordResetToken token : tokens) {
            token.setToken(token.getToken());
        }
        if (!tokens.isEmpty()) {
            passwordResetTokenRepository.saveAll(tokens);
        }
    }
}