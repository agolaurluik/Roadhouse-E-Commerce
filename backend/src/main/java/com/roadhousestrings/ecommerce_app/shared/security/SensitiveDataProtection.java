package com.roadhousestrings.ecommerce_app.shared.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Centralized application-layer protection for sensitive data stored in the database.
 *
 * <p>Human-readable fields use AES-GCM encryption so the application can decrypt them when needed.
 * Searchable identifiers and bearer tokens use keyed HMAC hashes so they are never stored in raw form.
 */
public final class SensitiveDataProtection {
    private static final String DEFAULT_MASTER_KEY = "RoadhouseStrings-Dev-Only-Encryption-Key-2026";
    private static final String ENCRYPTED_PREFIX = "enc:";
    private static final String LOOKUP_HASH_PREFIX = "idx:";
    private static final String TOKEN_HASH_PREFIX = "tok:";
    private static final int GCM_TAG_LENGTH_BITS = 128;
    private static final int GCM_IV_LENGTH_BYTES = 12;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final AtomicReference<KeyMaterial> ACTIVE_KEY_MATERIAL = new AtomicReference<>(
            KeyMaterial.fromEncoded(DEFAULT_MASTER_KEY));

    private SensitiveDataProtection() {
    }

    public static void configure(String encodedMasterKey) {
        if (encodedMasterKey == null || encodedMasterKey.isBlank()) {
            return;
        }
        ACTIVE_KEY_MATERIAL.set(KeyMaterial.fromEncoded(encodedMasterKey.trim()));
    }

    public static String encrypt(String plainText) {
        if (plainText == null) {
            return null;
        }
        if (isEncrypted(plainText)) {
            return plainText;
        }

        try {
            byte[] iv = new byte[GCM_IV_LENGTH_BYTES];
            SECURE_RANDOM.nextBytes(iv);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, ACTIVE_KEY_MATERIAL.get().encryptionKey(),
                    new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
            byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

            ByteBuffer buffer = ByteBuffer.allocate(1 + iv.length + encrypted.length);
            buffer.put((byte) 1);
            buffer.put(iv);
            buffer.put(encrypted);

            return ENCRYPTED_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(buffer.array());
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to encrypt sensitive data", ex);
        }
    }

    public static String decrypt(String storedValue) {
        if (storedValue == null) {
            return null;
        }
        if (!isEncrypted(storedValue)) {
            return storedValue;
        }

        try {
            byte[] payload = Base64.getUrlDecoder().decode(storedValue.substring(ENCRYPTED_PREFIX.length()));
            ByteBuffer buffer = ByteBuffer.wrap(payload);

            byte version = buffer.get();
            if (version != 1) {
                throw new IllegalStateException("Unsupported encrypted payload version: " + version);
            }

            byte[] iv = new byte[GCM_IV_LENGTH_BYTES];
            buffer.get(iv);
            byte[] ciphertext = new byte[buffer.remaining()];
            buffer.get(ciphertext);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, ACTIVE_KEY_MATERIAL.get().encryptionKey(),
                    new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
            byte[] decrypted = cipher.doFinal(ciphertext);
            return new String(decrypted, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new IllegalStateException("Failed to decrypt sensitive data", ex);
        }
    }

    public static boolean isEncrypted(String value) {
        return value != null && value.startsWith(ENCRYPTED_PREFIX);
    }

    public static String normalizeEmail(String email) {
        if (email == null) {
            return null;
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        return normalized.isEmpty() ? null : normalized;
    }

    public static String emailLookupHash(String email) {
        String normalized = normalizeEmail(email);
        if (normalized == null) {
            return null;
        }
        return LOOKUP_HASH_PREFIX + keyedHash("email:" + normalized);
    }

    public static String opaqueTokenHash(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        return TOKEN_HASH_PREFIX + keyedHash("token:" + token.trim());
    }

    public static String opaqueLookupHash(String namespace, String value) {
        String normalizedNamespace = normalizeOpaqueNamespace(namespace);
        String normalizedValue = normalizeOpaqueValue(value);
        if (normalizedNamespace == null || normalizedValue == null) {
            return null;
        }
        return LOOKUP_HASH_PREFIX + keyedHash(normalizedNamespace + ':' + normalizedValue);
    }

    public static boolean isOpaqueTokenHash(String storedValue) {
        return storedValue != null && storedValue.startsWith(TOKEN_HASH_PREFIX);
    }

    private static String keyedHash(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(ACTIVE_KEY_MATERIAL.get().hmacKey());
            return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to hash protected value", ex);
        }
    }

    private static String normalizeOpaqueNamespace(String namespace) {
        if (namespace == null) {
            return null;
        }
        String normalized = namespace.trim().toLowerCase(Locale.ROOT);
        return normalized.isEmpty() ? null : normalized;
    }

    private static String normalizeOpaqueValue(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }

    private record KeyMaterial(SecretKey encryptionKey, SecretKey hmacKey) {
        private static KeyMaterial fromEncoded(String encodedMasterKey) {
            byte[] masterKeyBytes = decodeMasterKey(encodedMasterKey);
            return new KeyMaterial(
                    deriveKey(masterKeyBytes, "db-encryption", "AES"),
                    deriveKey(masterKeyBytes, "db-hmac", "HmacSHA256"));
        }

        private static SecretKey deriveKey(byte[] masterKeyBytes, String purpose, String algorithm) {
            try {
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                digest.update(masterKeyBytes);
                digest.update((byte) ':');
                digest.update(purpose.getBytes(StandardCharsets.UTF_8));
                return new SecretKeySpec(digest.digest(), algorithm);
            } catch (GeneralSecurityException ex) {
                throw new IllegalStateException("Failed to derive key material", ex);
            }
        }

        private static byte[] decodeMasterKey(String encodedMasterKey) {
            try {
                return Base64.getDecoder().decode(encodedMasterKey);
            } catch (IllegalArgumentException ex) {
                try {
                    MessageDigest digest = MessageDigest.getInstance("SHA-256");
                    return digest.digest(encodedMasterKey.getBytes(StandardCharsets.UTF_8));
                } catch (GeneralSecurityException digestEx) {
                    throw new IllegalStateException("Failed to process encryption master key", digestEx);
                }
            }
        }
    }
}
