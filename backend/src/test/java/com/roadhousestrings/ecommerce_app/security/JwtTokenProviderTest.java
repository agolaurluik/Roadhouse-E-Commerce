package com.roadhousestrings.ecommerce_app.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Nested;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import com.roadhousestrings.ecommerce_app.shared.security.CustomUserDetails;
import com.roadhousestrings.ecommerce_app.shared.security.JwtTokenProvider;

import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Collections;
import java.util.Date;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@DisplayName("JWT Token Provider Tests")
class JwtTokenProviderTest {

    private JwtTokenProvider jwtTokenProvider;
    private String testSecret;
    private long accessTokenExpiration = 900000; // 15 minutes
    private long refreshTokenExpiration = 604800000; // 7 days

    @BeforeEach
    void setUp() {
        jwtTokenProvider = new JwtTokenProvider();
        
        // Generate a valid 256-bit key for HS256
        SecretKey key = Keys.secretKeyFor(io.jsonwebtoken.SignatureAlgorithm.HS256);
        testSecret = Base64.getEncoder().encodeToString(key.getEncoded());
        
        // Use reflection to set private fields
        ReflectionTestUtils.setField(jwtTokenProvider, "jwtSecret", testSecret);
        ReflectionTestUtils.setField(jwtTokenProvider, "accessTokenExpirationMs", accessTokenExpiration);
        ReflectionTestUtils.setField(jwtTokenProvider, "refreshTokenExpirationMs", refreshTokenExpiration);
    }

    @Nested
    @DisplayName("Token Generation Tests")
    class TokenGenerationTests {

        @Test
        @DisplayName("Should generate valid access token from Authentication")
        void shouldGenerateAccessTokenFromAuthentication() {
            // Arrange
            CustomUserDetails userDetails = new CustomUserDetails(
                    1L,
                    "test@example.com",
                    "password",
                    true,
                    Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER"))
            );
            Authentication authentication = mock(Authentication.class);
            when(authentication.getPrincipal()).thenReturn(userDetails);

            // Act
            String token = jwtTokenProvider.generateAccessToken(authentication);

            // Assert
            assertThat(token).isNotNull();
            assertThat(token).isNotEmpty();
            assertThat(token.split("\\.")).hasSize(3); // JWT has 3 parts: header.payload.signature
        }

        @Test
        @DisplayName("Should generate valid access token from username")
        void shouldGenerateAccessTokenFromUsername() {
            // Arrange
            String username = "test@example.com";

            // Act
            String token = jwtTokenProvider.generateAccessToken(username);

            // Assert
            assertThat(token).isNotNull();
            assertThat(token).isNotEmpty();
            assertThat(token.split("\\.")).hasSize(3);
        }

        @Test
        @DisplayName("Should generate valid refresh token")
        void shouldGenerateRefreshToken() {
            // Arrange
            String username = "test@example.com";

            // Act
            String token = jwtTokenProvider.generateRefreshToken(username);

            // Assert
            assertThat(token).isNotNull();
            assertThat(token).isNotEmpty();
            assertThat(token.split("\\.")).hasSize(3);
        }

        @Test
        @DisplayName("Should generate different tokens for different users")
        void shouldGenerateDifferentTokensForDifferentUsers() {
            // Arrange
            String user1 = "user1@example.com";
            String user2 = "user2@example.com";

            // Act
            String token1 = jwtTokenProvider.generateAccessToken(user1);
            String token2 = jwtTokenProvider.generateAccessToken(user2);

            // Assert
            assertThat(token1).isNotEqualTo(token2);
        }

        @Test
        @DisplayName("Should generate different tokens on subsequent calls for same user")
        void shouldGenerateDifferentTokensForSameUser() throws InterruptedException {
            // Arrange
            String username = "test@example.com";

            // Act
            String token1 = jwtTokenProvider.generateAccessToken(username);
            Thread.sleep(1100); // Wait long enough to ensure different timestamp (JWT uses seconds)
            String token2 = jwtTokenProvider.generateAccessToken(username);

            // Assert
            assertThat(token1).isNotEqualTo(token2);
        }

        @Test
        @DisplayName("Should set correct expiration time for access token")
        void shouldSetCorrectExpirationForAccessToken() {
            // Arrange
            String username = "test@example.com";
            long beforeTime = System.currentTimeMillis();

            // Act
            String token = jwtTokenProvider.generateAccessToken(username);
            long afterTime = System.currentTimeMillis();

            // Assert
            Claims claims = Jwts.parser()
                    .verifyWith(Keys.hmacShaKeyFor(Base64.getDecoder().decode(testSecret)))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            Date expiration = claims.getExpiration();
            long expectedMinExpiration = beforeTime + accessTokenExpiration - 1000; // Allow 1 second tolerance
            long expectedMaxExpiration = afterTime + accessTokenExpiration + 1000;

            assertThat(expiration.getTime()).isBetween(expectedMinExpiration, expectedMaxExpiration);
        }

        @Test
        @DisplayName("Should set correct expiration time for refresh token")
        void shouldSetCorrectExpirationForRefreshToken() {
            // Arrange
            String username = "test@example.com";
            long beforeTime = System.currentTimeMillis();

            // Act
            String token = jwtTokenProvider.generateRefreshToken(username);
            long afterTime = System.currentTimeMillis();

            // Assert
            Claims claims = Jwts.parser()
                    .verifyWith(Keys.hmacShaKeyFor(Base64.getDecoder().decode(testSecret)))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            Date expiration = claims.getExpiration();
            long expectedMinExpiration = beforeTime + refreshTokenExpiration - 1000; // Allow 1 second tolerance
            long expectedMaxExpiration = afterTime + refreshTokenExpiration + 1000;

            assertThat(expiration.getTime()).isBetween(expectedMinExpiration, expectedMaxExpiration);
        }
    }

    @Nested
    @DisplayName("Token Validation Tests")
    class TokenValidationTests {

        @Test
        @DisplayName("Should validate correct token successfully")
        void shouldValidateCorrectToken() {
            // Arrange
            String username = "test@example.com";
            String token = jwtTokenProvider.generateAccessToken(username);

            // Act
            boolean isValid = jwtTokenProvider.validateToken(token);

            // Assert
            assertThat(isValid).isTrue();
        }

        @Test
        @DisplayName("Should reject token with invalid signature")
        void shouldRejectTokenWithInvalidSignature() {
            // Arrange
            String username = "test@example.com";
            String token = jwtTokenProvider.generateAccessToken(username);
            
            // Tamper with the token by modifying the signature
            String[] parts = token.split("\\.");
            String tamperedToken = parts[0] + "." + parts[1] + "." + Base64.getUrlEncoder().withoutPadding().encodeToString("invalid".getBytes());

            // Act
            boolean isValid = jwtTokenProvider.validateToken(tamperedToken);

            // Assert
            assertThat(isValid).isFalse();
        }

        @Test
        @DisplayName("Should reject malformed token")
        void shouldRejectMalformedToken() {
            // Act & Assert
            assertThat(jwtTokenProvider.validateToken("not.a.valid.jwt.token")).isFalse();
            assertThat(jwtTokenProvider.validateToken("invalid")).isFalse();
            assertThat(jwtTokenProvider.validateToken("")).isFalse();
        }

        @Test
        @DisplayName("Should reject null token")
        void shouldRejectNullToken() {
            // Act & Assert
            assertThat(jwtTokenProvider.validateToken(null)).isFalse();
        }

        @Test
        @DisplayName("Should reject expired token")
        void shouldRejectExpiredToken() throws InterruptedException {
            // Arrange
            JwtTokenProvider shortLivedTokenProvider = new JwtTokenProvider();
            ReflectionTestUtils.setField(shortLivedTokenProvider, "jwtSecret", testSecret);
            ReflectionTestUtils.setField(shortLivedTokenProvider, "accessTokenExpirationMs", 100L); // 100ms
            
            String username = "test@example.com";
            String token = shortLivedTokenProvider.generateAccessToken(username);
            
            // Wait for token to expire
            Thread.sleep(200);

            // Act
            boolean isValid = shortLivedTokenProvider.validateToken(token);

            // Assert
            assertThat(isValid).isFalse();
        }

        @Test
        @DisplayName("Should reject token signed with different secret")
        void shouldRejectTokenWithDifferentSecret() {
            // Arrange
            JwtTokenProvider otherProvider = new JwtTokenProvider();
            SecretKey differentKey = Keys.secretKeyFor(io.jsonwebtoken.SignatureAlgorithm.HS256);
            String differentSecret = Base64.getEncoder().encodeToString(differentKey.getEncoded());
            
            ReflectionTestUtils.setField(otherProvider, "jwtSecret", differentSecret);
            ReflectionTestUtils.setField(otherProvider, "accessTokenExpirationMs", accessTokenExpiration);
            
            String token = otherProvider.generateAccessToken("test@example.com");

            // Act
            boolean isValid = jwtTokenProvider.validateToken(token);

            // Assert
            assertThat(isValid).isFalse();
        }
    }

    @Nested
    @DisplayName("Username Extraction Tests")
    class UsernameExtractionTests {

        @Test
        @DisplayName("Should extract correct username from token")
        void shouldExtractCorrectUsernameFromToken() {
            // Arrange
            String username = "test@example.com";
            String token = jwtTokenProvider.generateAccessToken(username);

            // Act
            String extractedUsername = jwtTokenProvider.getUsernameFromToken(token);

            // Assert
            assertThat(extractedUsername).isEqualTo(username);
        }

        @Test
        @DisplayName("Should extract username from refresh token")
        void shouldExtractUsernameFromRefreshToken() {
            // Arrange
            String username = "refresh@example.com";
            String token = jwtTokenProvider.generateRefreshToken(username);

            // Act
            String extractedUsername = jwtTokenProvider.getUsernameFromToken(token);

            // Assert
            assertThat(extractedUsername).isEqualTo(username);
        }

        @Test
        @DisplayName("Should handle special characters in username")
        void shouldHandleSpecialCharactersInUsername() {
            // Arrange
            String username = "test+special@example.com";
            String token = jwtTokenProvider.generateAccessToken(username);

            // Act
            String extractedUsername = jwtTokenProvider.getUsernameFromToken(token);

            // Assert
            assertThat(extractedUsername).isEqualTo(username);
        }

        @Test
        @DisplayName("Should throw exception for invalid token when extracting username")
        void shouldThrowExceptionForInvalidToken() {
            // Act & Assert
            assertThatThrownBy(() -> jwtTokenProvider.getUsernameFromToken("invalid.token"))
                    .isInstanceOf(MalformedJwtException.class);
        }

        @Test
        @DisplayName("Should throw exception for expired token when extracting username")
        void shouldThrowExceptionForExpiredToken() throws InterruptedException {
            // Arrange
            JwtTokenProvider shortLivedTokenProvider = new JwtTokenProvider();
            ReflectionTestUtils.setField(shortLivedTokenProvider, "jwtSecret", testSecret);
            ReflectionTestUtils.setField(shortLivedTokenProvider, "accessTokenExpirationMs", 100L);
            
            String token = shortLivedTokenProvider.generateAccessToken("test@example.com");
            Thread.sleep(200);

            // Act & Assert
            assertThatThrownBy(() -> shortLivedTokenProvider.getUsernameFromToken(token))
                    .isInstanceOf(ExpiredJwtException.class);
        }

        @Test
        @DisplayName("Should throw exception for token with wrong signature when extracting username")
        void shouldThrowExceptionForWrongSignature() {
            // Arrange
            String token = jwtTokenProvider.generateAccessToken("test@example.com");
            String[] parts = token.split("\\.");
            String tamperedToken = parts[0] + "." + parts[1] + ".wrongsignature";

            // Act & Assert
            assertThatThrownBy(() -> jwtTokenProvider.getUsernameFromToken(tamperedToken))
                    .isInstanceOf(SignatureException.class);
        }
    }

    @Nested
    @DisplayName("Token Structure Tests")
    class TokenStructureTests {

        @Test
        @DisplayName("Should contain correct subject in token")
        void shouldContainCorrectSubject() {
            // Arrange
            String username = "test@example.com";
            String token = jwtTokenProvider.generateAccessToken(username);

            // Act
            Claims claims = Jwts.parser()
                    .verifyWith(Keys.hmacShaKeyFor(Base64.getDecoder().decode(testSecret)))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            // Assert
            assertThat(claims.getSubject()).isEqualTo(username);
        }

        @Test
        @DisplayName("Should contain issued at timestamp")
        void shouldContainIssuedAt() {
            // Arrange
            String username = "test@example.com";
            long beforeTime = System.currentTimeMillis() - 1000; // Allow 1 second tolerance
            
            // Act
            String token = jwtTokenProvider.generateAccessToken(username);
            long afterTime = System.currentTimeMillis() + 1000;
            
            Claims claims = Jwts.parser()
                    .verifyWith(Keys.hmacShaKeyFor(Base64.getDecoder().decode(testSecret)))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            // Assert
            assertThat(claims.getIssuedAt()).isNotNull();
            assertThat(claims.getIssuedAt().getTime()).isBetween(beforeTime, afterTime);
        }

        @Test
        @DisplayName("Should contain expiration timestamp")
        void shouldContainExpiration() {
            // Arrange
            String username = "test@example.com";
            
            // Act
            String token = jwtTokenProvider.generateAccessToken(username);
            
            Claims claims = Jwts.parser()
                    .verifyWith(Keys.hmacShaKeyFor(Base64.getDecoder().decode(testSecret)))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            // Assert
            assertThat(claims.getExpiration()).isNotNull();
            assertThat(claims.getExpiration()).isAfter(claims.getIssuedAt());
        }

        @Test
        @DisplayName("Refresh token should have longer expiration than access token")
        void refreshTokenShouldHaveLongerExpiration() {
            // Arrange
            String username = "test@example.com";
            
            // Act
            String accessToken = jwtTokenProvider.generateAccessToken(username);
            String refreshToken = jwtTokenProvider.generateRefreshToken(username);
            
            Claims accessClaims = Jwts.parser()
                    .verifyWith(Keys.hmacShaKeyFor(Base64.getDecoder().decode(testSecret)))
                    .build()
                    .parseSignedClaims(accessToken)
                    .getPayload();
                    
            Claims refreshClaims = Jwts.parser()
                    .verifyWith(Keys.hmacShaKeyFor(Base64.getDecoder().decode(testSecret)))
                    .build()
                    .parseSignedClaims(refreshToken)
                    .getPayload();

            // Assert
            assertThat(refreshClaims.getExpiration()).isAfter(accessClaims.getExpiration());
        }
    }

    @Nested
    @DisplayName("Edge Cases and Security Tests")
    class EdgeCasesTests {

        @Test
        @DisplayName("Should handle very long username")
        void shouldHandleVeryLongUsername() {
            // Arrange
            String longUsername = "a".repeat(255) + "@example.com";
            
            // Act
            String token = jwtTokenProvider.generateAccessToken(longUsername);
            String extractedUsername = jwtTokenProvider.getUsernameFromToken(token);

            // Assert
            assertThat(extractedUsername).isEqualTo(longUsername);
        }

        @Test
        @DisplayName("Should handle username with unicode characters")
        void shouldHandleUnicodeUsername() {
            // Arrange
            String unicodeUsername = "用户@example.com";
            
            // Act
            String token = jwtTokenProvider.generateAccessToken(unicodeUsername);
            String extractedUsername = jwtTokenProvider.getUsernameFromToken(token);

            // Assert
            assertThat(extractedUsername).isEqualTo(unicodeUsername);
        }

        @Test
        @DisplayName("Should not validate token after it expires")
        void shouldNotValidateAfterExpiration() throws InterruptedException {
            // Arrange
            JwtTokenProvider shortLivedProvider = new JwtTokenProvider();
            ReflectionTestUtils.setField(shortLivedProvider, "jwtSecret", testSecret);
            ReflectionTestUtils.setField(shortLivedProvider, "accessTokenExpirationMs", 1000L); // 1 second
            
            String token = shortLivedProvider.generateAccessToken("test@example.com");

            Claims claims = Jwts.parser()
                    .verifyWith(Keys.hmacShaKeyFor(Base64.getDecoder().decode(testSecret)))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            assertThat(claims.getExpiration()).isAfterOrEqualTo(claims.getIssuedAt());

            // Wait past the short lifetime so token becomes invalid
            Thread.sleep(1500);

            assertThat(shortLivedProvider.validateToken(token)).isFalse();
        }

        @Test
        @DisplayName("Should handle concurrent token generation")
        void shouldHandleConcurrentTokenGeneration() throws InterruptedException {
            // Arrange
            int threadCount = 10;
            String[] tokens = new String[threadCount];
            Thread[] threads = new Thread[threadCount];
            
            // Act
            for (int i = 0; i < threadCount; i++) {
                final int index = i;
                threads[i] = new Thread(() -> {
                    tokens[index] = jwtTokenProvider.generateAccessToken("user" + index + "@example.com");
                });
                threads[i].start();
            }
            
            for (Thread thread : threads) {
                thread.join();
            }
            
            // Assert
            for (int i = 0; i < threadCount; i++) {
                assertThat(tokens[i]).isNotNull();
                assertThat(jwtTokenProvider.validateToken(tokens[i])).isTrue();
                
                // Verify each token is unique
                for (int j = i + 1; j < threadCount; j++) {
                    assertThat(tokens[i]).isNotEqualTo(tokens[j]);
                }
            }
        }
    }
}
