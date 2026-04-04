package com.roadhousestrings.ecommerce_app.shared.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Utility class for hashing guest tokens.
 * 
 * Guest tokens are long pseudo-random strings used to identify guest sessions.
 * Instead of storing them in plain text in the database, we hash them before persisting.
 * This prevents session hijacking if the database is compromised.
 *
 * Current strategy uses deterministic SHA-256 hashes (prefixed with "sha256:") so
 * lookups can use indexed equality queries. Legacy BCrypt hashes are still supported
 * during verification for backward compatibility and lazy migration.
 */
public class TokenHasher {

    private static final BCryptPasswordEncoder BCRYPT_ENCODER = new BCryptPasswordEncoder(10);
    private static final String SHA256_PREFIX = "sha256:";
    private static final HexFormat HEX = HexFormat.of();
    
    /**
     * Hash a guest token using deterministic SHA-256.
     * 
     * @param plainToken The plain text guest token (typically 64+ characters)
     * @return A deterministic hash formatted as "sha256:<hex>"
     */
    public static String hashToken(String plainToken) {
        if (plainToken == null || plainToken.isBlank()) {
            return null;
        }
        return SHA256_PREFIX + sha256Hex(plainToken);
    }

    /**
     * Verify that a plain text token matches its hash.
     * 
     * This is used during lookup and validation operations.
     * 
     * @param plainToken The plain text guest token (from request header)
     * @param tokenHash The stored hash from the database
     * @return true if the token matches the hash, false otherwise
     */
    public static boolean verifyToken(String plainToken, String tokenHash) {
        if (plainToken == null || plainToken.isBlank() || tokenHash == null) {
            return false;
        }

        if (isDeterministicHash(tokenHash)) {
            String expected = hashToken(plainToken);
            return MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.UTF_8),
                    tokenHash.getBytes(StandardCharsets.UTF_8));
        }

        return BCRYPT_ENCODER.matches(plainToken, tokenHash);
    }

    /**
     * @param tokenHash persisted token hash
     * @return true when hash uses deterministic SHA-256 format
     */
    public static boolean isDeterministicHash(String tokenHash) {
        return tokenHash != null && tokenHash.startsWith(SHA256_PREFIX);
    }

    /**
     * @param tokenHash persisted token hash
     * @return true when hash appears to be a legacy BCrypt hash
     */
    public static boolean isLegacyBcryptHash(String tokenHash) {
        return tokenHash != null
                && (tokenHash.startsWith("$2a$")
                        || tokenHash.startsWith("$2b$")
                        || tokenHash.startsWith("$2y$"));
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HEX.formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }
}
