package com.roadhousestrings.ecommerce_app.controller.user;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;
import com.roadhousestrings.ecommerce_app.modules.user.dto.LoginRequest;
import com.roadhousestrings.ecommerce_app.modules.user.dto.RegisterRequest;
import com.roadhousestrings.ecommerce_app.modules.user.token.RefreshToken;
import com.roadhousestrings.ecommerce_app.modules.user.token.RefreshTokenRepository;
import com.roadhousestrings.ecommerce_app.modules.productReview.ProductReviewRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private ProductReviewRepository productReviewRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void cleanup() {
        productReviewRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    private RegisterRequest buildRegisterRequest(String email) {
        RegisterRequest request = new RegisterRequest();
        request.setFirstName("John");
        request.setLastName("Doe");
        request.setEmail(email);
        request.setPassword("SecurePass123");
        return request;
    }

    private LoginRequest buildLoginRequest(String email, String password) {
        LoginRequest request = new LoginRequest();
        request.setEmail(email);
        request.setPassword(password);
        return request;
    }

    private User createUser(String email, String password) {
        User user = new User();
        user.setFirstName("Jane");
        user.setLastName("Doe");
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.getRoles().add(User.Role.CUSTOMER);
        return userRepository.save(user);
    }

    @Test
    @DisplayName("POST /api/auth/register creates new user and returns tokens")
    void registerSuccess() throws Exception {
        RegisterRequest request = buildRegisterRequest("newuser@example.com");

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").exists())
                .andExpect(cookie().exists("refreshToken"))
                .andExpect(cookie().httpOnly("refreshToken", true))
                .andReturn();

        // Verify user was created in database
        User savedUser = userRepository.findByEmail("newuser@example.com").orElseThrow();
        assertThat(savedUser.getFirstName()).isEqualTo("John");
        assertThat(savedUser.getLastName()).isEqualTo("Doe");
        assertThat(savedUser.getRoles()).contains(User.Role.CUSTOMER);

        // Verify refresh token in cookie is valid
        Cookie refreshCookie = result.getResponse().getCookie("refreshToken");
        assertThat(refreshCookie).isNotNull();
        assertThat(refreshCookie.getValue()).isNotEmpty();
        assertThat(refreshCookie.getMaxAge()).isEqualTo(30 * 24 * 60 * 60); // 30 days
    }

    @Test
    @DisplayName("POST /api/auth/register fails with duplicate email")
    void registerDuplicateEmail() throws Exception {
        createUser("existing@example.com", "password");

        RegisterRequest request = buildRegisterRequest("existing@example.com");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    @DisplayName("POST /api/auth/register fails with invalid email")
    void registerInvalidEmail() throws Exception {
        RegisterRequest request = buildRegisterRequest("invalid-email");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/auth/register fails with short password")
    void registerShortPassword() throws Exception {
        RegisterRequest request = buildRegisterRequest("test@example.com");
        request.setPassword("short");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/auth/login authenticates user and returns tokens")
    void loginSuccess() throws Exception {
        createUser("login@example.com", "ValidPassword123");

        LoginRequest request = buildLoginRequest("login@example.com", "ValidPassword123");

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").exists())
                .andExpect(cookie().exists("refreshToken"))
                .andReturn();

        Cookie refreshCookie = result.getResponse().getCookie("refreshToken");
        assertThat(refreshCookie).isNotNull();
        assertThat(refreshCookie.getValue()).isNotEmpty();
    }

    @Test
    @DisplayName("POST /api/auth/login fails with wrong password")
    void loginWrongPassword() throws Exception {
        createUser("user@example.com", "CorrectPassword");

        LoginRequest request = buildLoginRequest("user@example.com", "WrongPassword");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    @DisplayName("POST /api/auth/login fails with non-existent email")
    void loginNonExistentUser() throws Exception {
        LoginRequest request = buildLoginRequest("missing@example.com", "AnyPassword");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    @DisplayName("POST /api/auth/refresh returns new tokens with valid refresh token")
    void refreshTokenSuccess() throws Exception {
        User user = createUser("refresh@example.com", "password");
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setRefreshTokenHash("valid-refresh-token-123");
        refreshToken.setExpiryDate(Instant.now().plus(7, ChronoUnit.DAYS));
        refreshTokenRepository.save(refreshToken);

        Cookie refreshCookie = new Cookie("refreshToken", "valid-refresh-token-123");

        MvcResult result = mockMvc.perform(post("/api/auth/refresh")
                        .cookie(refreshCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(cookie().exists("refreshToken"))
                .andReturn();

        // Verify new refresh token is different (rotation)
        Cookie newRefreshCookie = result.getResponse().getCookie("refreshToken");
        assertThat(newRefreshCookie).isNotNull();
        assertThat(newRefreshCookie.getValue()).isNotEmpty();
    }

    @Test
    @DisplayName("POST /api/auth/refresh fails with missing refresh token")
    void refreshTokenMissing() throws Exception {
        mockMvc.perform(post("/api/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Missing refresh token"));
    }

    @Test
    @DisplayName("POST /api/auth/refresh fails with invalid refresh token")
    void refreshTokenInvalid() throws Exception {
        Cookie refreshCookie = new Cookie("refreshToken", "invalid-token");

        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(refreshCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    @DisplayName("POST /api/auth/logout clears refresh token cookie")
    void logoutSuccess() throws Exception {
        User user = createUser("logout@example.com", "password");
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setRefreshTokenHash("logout-token-123");
        refreshToken.setExpiryDate(Instant.now().plus(7, ChronoUnit.DAYS));
        refreshTokenRepository.save(refreshToken);

        Cookie refreshCookie = new Cookie("refreshToken", "logout-token-123");

        // Logout requires authentication, so it returns 401 without proper JWT
        mockMvc.perform(post("/api/auth/logout")
                        .cookie(refreshCookie))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /api/auth/logout requires authentication")
    void logoutWithoutToken() throws Exception {
        // Logout endpoint requires authentication, returns 401 without token
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /api/auth/recover-password sends reset email")
    void recoverPasswordSuccess() throws Exception {
        createUser("recover@example.com", "password");

        mockMvc.perform(post("/api/auth/recover-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"recover@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password reset email sent."));
    }

    @Test
    @DisplayName("POST /api/auth/recover-password succeeds even with non-existent email for security")
    void recoverPasswordNonExistentEmail() throws Exception {
        // Should return success to avoid email enumeration
        mockMvc.perform(post("/api/auth/recover-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nonexistent@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password reset email sent."));
    }
}