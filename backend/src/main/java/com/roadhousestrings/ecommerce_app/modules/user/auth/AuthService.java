package com.roadhousestrings.ecommerce_app.modules.user.auth;

import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;

import com.roadhousestrings.ecommerce_app.modules.user.dto.AuthResponse;
import com.roadhousestrings.ecommerce_app.modules.user.dto.Enable2faResponse;
import com.roadhousestrings.ecommerce_app.modules.user.dto.LoginRequest;
import com.roadhousestrings.ecommerce_app.modules.user.dto.Pending2faResponse;
import com.roadhousestrings.ecommerce_app.modules.user.dto.RegisterRequest;
import com.roadhousestrings.ecommerce_app.modules.user.dto.Verify2faRequest;
import com.roadhousestrings.ecommerce_app.modules.user.token.PasswordResetToken;
import com.roadhousestrings.ecommerce_app.modules.user.token.PasswordResetTokenRepository;
import com.roadhousestrings.ecommerce_app.modules.user.token.RefreshToken;
import com.roadhousestrings.ecommerce_app.modules.user.token.RefreshTokenService;
import com.roadhousestrings.ecommerce_app.shared.security.JwtTokenProvider;
import com.roadhousestrings.ecommerce_app.shared.security.RecaptchaService;
import com.roadhousestrings.ecommerce_app.shared.utils.EmailService;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private RecaptchaService recaptchaService;

    @Autowired
    private TwoFactorService twoFactorService;

    @Autowired(required = false)
    private OAuthAccountRepository oauthAccountRepository;

    @Value("${app.jwt.access-token-expiration-ms}")
    private long accessTokenExpirationMs;

    @Value("${app.frontend.base-url:http://localhost:5173}")
    private String frontendBaseUrl;

     @Autowired private EmailService emailService;

     @Autowired private PasswordResetTokenRepository passwordResetTokenRepository;


     

    @Transactional
    public AuthResponse registerUser(RegisterRequest registerRequest) {
        // Check if email already exists
        if (userRepository.findByEmail(registerRequest.getEmail()).isPresent()) {
            throw new RuntimeException("Email already in use");
        }

        // Validate reCAPTCHA token
        if (recaptchaService.isRecaptchaEnabled()) {
            if (registerRequest.getRecaptchaToken() == null || registerRequest.getRecaptchaToken().isEmpty()) {
                throw new RuntimeException("reCAPTCHA verification failed: token missing");
            }

            boolean recaptchaValid = recaptchaService.verifyToken(registerRequest.getRecaptchaToken());
            if (!recaptchaValid) {
                throw new RuntimeException("reCAPTCHA verification failed: invalid or expired token");
            }
        }

        // Create new user with firstName and lastName
        User user = new User(
                registerRequest.getFirstName(),
                registerRequest.getLastName(),
                registerRequest.getEmail(),
                passwordEncoder.encode(registerRequest.getPassword()),
                registerRequest.getPhone());
        user.setTwoFactorEnabled(false);
        user.getRoles().add(User.Role.CUSTOMER);

        User savedUser = userRepository.save(user);

        // Generate tokens
        String accessToken = tokenProvider.generateAccessToken(savedUser.getEmail());
        RefreshToken refreshToken = refreshTokenService.createRefreshToken(savedUser.getId());

        return new AuthResponse(accessToken, refreshToken.getRawToken(), accessTokenExpirationMs / 1000);
    }

    @Transactional
    public AuthResponse authenticateUser(LoginRequest loginRequest) {
        User user = userRepository.findByEmail(loginRequest.getEmail())
                .orElseThrow(() -> new RuntimeException("Invalid credentials"));

        // Check if 2FA is enabled
        if (user.isTwoFactorEnabled()) {
            // If TOTP code is not provided, return response indicating 2FA is required
            if (loginRequest.getTotpCode() == null || loginRequest.getTotpCode().isEmpty()) {
                return new AuthResponse(true); // requiresTwoFactor = true
            }

            // Try to verify TOTP code first
            boolean validTotp = twoFactorService.verifyCode(user.getTwoFactorSecret(), loginRequest.getTotpCode());
            
            // If TOTP fails, check if it's a backup code
            if (!validTotp && !verifyAndConsumeBackupCode(user, loginRequest.getTotpCode())) {
                throw new RuntimeException("Invalid 2FA code or backup code");
            }
        }

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        loginRequest.getEmail(),
                        loginRequest.getPassword()));

        SecurityContextHolder.getContext().setAuthentication(authentication);

        String accessToken = tokenProvider.generateAccessToken(authentication);
        RefreshToken refreshToken = refreshTokenService.createRefreshToken(user.getId());

        return new AuthResponse(accessToken, refreshToken.getRawToken(), accessTokenExpirationMs / 1000);
    }

    @Transactional
    public Enable2faResponse enable2fa(Long userId) throws Exception {
        rejectIfOAuthUser(userId);

        User user = userRepository.findById(java.util.Objects.requireNonNull(userId, "userId"))
                .orElseThrow(() -> new RuntimeException("User not found"));
        String secret = twoFactorService.generateSecret();
        user.setTwoFactorSecret(secret);
        user.setTwoFactorEnabled(false); // enable only after verification
        
        // Generate backup codes
        List<String> backupCodes = twoFactorService.generateBackupCodes(10);
        
        // Hash and store backup codes
        Set<String> hashedBackupCodes = new HashSet<>();
        for (String code : backupCodes) {
            hashedBackupCodes.add(passwordEncoder.encode(code));
        }
        user.setBackupCodes(hashedBackupCodes);
        
        userRepository.save(user);
        String qr = twoFactorService.generateQrDataUri("RoadhouseStrings", user.getEmail(), secret);
        
        // Return plain-text backup codes to user (only shown once)
        return new Enable2faResponse(secret, qr, backupCodes);
    }

    @Transactional
    public AuthResponse verify2fa(Long userId, Verify2faRequest request) {
        rejectIfOAuthUser(userId);

        User user = userRepository.findById(java.util.Objects.requireNonNull(userId, "userId"))
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (!twoFactorService.verifyCode(user.getTwoFactorSecret(), request.code())) {
            throw new RuntimeException("Invalid 2FA code");
        }
        user.setTwoFactorEnabled(true);
        userRepository.save(user);

        String accessToken = tokenProvider.generateAccessToken(user.getEmail());
        RefreshToken refreshToken = refreshTokenService.createRefreshToken(user.getId());
        return new AuthResponse(accessToken, refreshToken.getRawToken(), accessTokenExpirationMs / 1000);
    }

    @Transactional
    public void disable2fa(Long userId) {
        rejectIfOAuthUser(userId);

        User user = userRepository.findById(java.util.Objects.requireNonNull(userId, "userId"))
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setTwoFactorEnabled(false);
        user.setTwoFactorSecret(null);
        user.getBackupCodes().clear();
        userRepository.save(user);
    }

    public Object login(LoginRequest request) {
        // Step 1: Authenticate with password
        User user = authenticate(request.getEmail(), request.getPassword());

        // Step 2: Check if 2FA is enabled
        if (Boolean.TRUE.equals(user.isTwoFactorEnabled())) {
            // If totpCode is missing, return pending response
            if (request.getTotpCode() == null || request.getTotpCode().isBlank()) {
                return new Pending2faResponse(true, user.getId());
            }

            // Verify the TOTP code or backup code
            boolean validTotp = twoFactorService.verifyCode(user.getTwoFactorSecret(), request.getTotpCode());
            if (!validTotp && !verifyAndConsumeBackupCode(user, request.getTotpCode())) {
                throw new RuntimeException("Invalid 2FA code or backup code");
            }
        }

        // Step 3: Issue tokens (either 2FA verified or not enabled)
        String accessToken = tokenProvider.generateAccessToken(user.getEmail());
        RefreshToken refreshToken = refreshTokenService.createRefreshToken(user.getId());
        return new AuthResponse(accessToken, refreshToken.getRawToken(), accessTokenExpirationMs / 1000);
    }

    @Transactional
    public AuthResponse refreshToken(String refreshTokenStr) {
        return refreshTokenService.findByToken(refreshTokenStr)
                .map(refreshTokenService::verifyExpiration)
                .map(refreshToken -> {
                    if (refreshToken.isRevoked()) {
                        throw new RuntimeException("Refresh token has been revoked");
                    }

                    User user = refreshToken.getUser();

                    // Revoke old refresh token
                    refreshTokenService.revokeToken(refreshTokenStr);

                    // Generate new tokens (rotation)
                    String newAccessToken = tokenProvider.generateAccessToken(user.getEmail());
                    RefreshToken newRefreshToken = refreshTokenService.createRefreshToken(user.getId());

                        return new AuthResponse(newAccessToken, newRefreshToken.getRawToken(),
                            accessTokenExpirationMs / 1000);
                })
                .orElseThrow(() -> new RuntimeException("Invalid refresh token"));
    }

    @Transactional
    public void logout(String refreshToken) {
        refreshTokenService.revokeToken(refreshToken);
    }

    @Transactional
    public void initiatePasswordReset(String email) {
        // Silent on non-existent email to avoid user enumeration
        var userOpt = userRepository.findByEmail(email);
        if (userOpt.isEmpty())
            return;

        User user = userOpt.get();
        if (isOAuthUser(user)) {
            // Keep this endpoint behavior silent to avoid user-account enumeration.
            return;
        }

        String tokenValue = UUID.randomUUID().toString();

        PasswordResetToken token = new PasswordResetToken(tokenValue, user);
        passwordResetTokenRepository.save(token);

        String resetLink = frontendBaseUrl + "/reset-password?token=" + tokenValue;
        
        try {
            Map<String, Object> templateVars = new HashMap<>();
            templateVars.put("resetLink", resetLink);
            
            emailService.sendHtmlEmail(user.getEmail(), "Reset Your Password", "email/password-reset", templateVars);
        } catch (Exception ex) {
            // Log error but don't throw - password reset should not fail due to email issues
            System.err.println("Failed to send password reset email: " + ex.getMessage());
        }
    }

    @Transactional
    public void resetPassword(String tokenValue, String newPassword) {
        PasswordResetToken token = passwordResetTokenRepository.findByToken(tokenValue)
                .orElseThrow(() -> new RuntimeException("Invalid or expired token."));
        if (token.isExpired()) {
            throw new RuntimeException("Invalid or expired token.");
        }

        User user = token.getUser();
        if (isOAuthUser(user)) {
            passwordResetTokenRepository.delete(token);
            throw new IllegalArgumentException("Password reset is unavailable for OAuth accounts.");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        // Invalidate all refresh tokens to force re-authentication
        refreshTokenService.revokeAllForUser(user);

        passwordResetTokenRepository.delete(token);
    }

    private User authenticate(String email, String password) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Invalid credentials"));

        // Authenticate via AuthenticationManager
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, password));

        return user;
    }

    /**
     * Verifies a backup code and removes it from the user's backup codes if valid (one-time use)
     * @param user The user to verify the backup code for
     * @param code The backup code to verify
     * @return true if the backup code was valid and consumed, false otherwise
     */
    private boolean verifyAndConsumeBackupCode(User user, String code) {
        if (code == null || code.isEmpty() || user.getBackupCodes() == null || user.getBackupCodes().isEmpty()) {
            return false;
        }

        // Find and remove the matching backup code
        for (String hashedCode : user.getBackupCodes()) {
            if (passwordEncoder.matches(code, hashedCode)) {
                user.getBackupCodes().remove(hashedCode);
                userRepository.save(user);
                return true;
            }
        }

        return false;
    }

    private boolean isOAuthUser(User user) {
        return oauthAccountRepository != null
            && user != null
            && user.getId() != null
            && oauthAccountRepository.existsByUserId(user.getId());
    }

    private void rejectIfOAuthUser(Long userId) {
        if (userId == null) {
            return;
        }

        if (oauthAccountRepository != null && oauthAccountRepository.existsByUserId(userId)) {
            throw new IllegalArgumentException("2FA is managed by your OAuth provider for this account.");
        }
    }
}
