package com.roadhousestrings.ecommerce_app.modules.user.auth;

import org.springframework.http.ResponseCookie;
import java.time.Duration;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import com.roadhousestrings.ecommerce_app.shared.ratelimit.AuthIpFailureRateLimiter;

import com.roadhousestrings.ecommerce_app.modules.user.dto.AuthResponse;
import com.roadhousestrings.ecommerce_app.modules.user.dto.Enable2faResponse;
import com.roadhousestrings.ecommerce_app.modules.user.dto.LoginRequest;
import com.roadhousestrings.ecommerce_app.modules.user.dto.RecoverPasswordRequest;
import com.roadhousestrings.ecommerce_app.modules.user.dto.RegisterRequest;
import com.roadhousestrings.ecommerce_app.modules.user.dto.ResetPasswordRequest;
import com.roadhousestrings.ecommerce_app.modules.user.dto.Verify2faRequest;
import com.roadhousestrings.ecommerce_app.shared.security.CustomUserDetails;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private AuthService authService;

    @Autowired
    private AuthIpFailureRateLimiter authIpFailureRateLimiter;

    @Value("${app.cookies.secure:true}")
    private boolean cookiesSecure;

    @PostMapping("/register")
    public ResponseEntity<?> registerUser(
        @Valid @RequestBody RegisterRequest registerRequest,
        HttpServletRequest request,
        HttpServletResponse servletResponse
    ) {
        String clientIp = resolveClientIp(request);
        ResponseEntity<ErrorResponse> lockout = checkAuthIpLockout(clientIp);
        if (lockout != null) {
            return lockout;
        }

        try {
            AuthResponse response = authService.registerUser(registerRequest);
            authIpFailureRateLimiter.clearFailures(clientIp);
            // Set HttpOnly refresh token cookie
            setRefreshCookie(servletResponse, response.getRefreshToken());
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            authIpFailureRateLimiter.recordFailure(clientIp);
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> authenticateUser(
        @Valid @RequestBody LoginRequest loginRequest,
        HttpServletRequest request,
        HttpServletResponse servletResponse
    ) {
        String clientIp = resolveClientIp(request);
        ResponseEntity<ErrorResponse> lockout = checkAuthIpLockout(clientIp);
        if (lockout != null) {
            return lockout;
        }

        try {
            AuthResponse response = authService.authenticateUser(loginRequest);
            authIpFailureRateLimiter.clearFailures(clientIp);
            setRefreshCookie(servletResponse, response.getRefreshToken());
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            authIpFailureRateLimiter.recordFailure(clientIp);
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @PostMapping("/refresh")
    public ResponseEntity<?> refreshToken(@CookieValue(value = "refreshToken", required = false) String refreshToken,
                                          @RequestBody(required = false) com.roadhousestrings.ecommerce_app.modules.user.dto.RefreshTokenRequest body,
                                          HttpServletResponse servletResponse) {
        try {
            String resolvedToken = refreshToken;
            if ((resolvedToken == null || resolvedToken.isEmpty()) && body != null) {
                resolvedToken = body.getRefreshToken();
            }
            if (resolvedToken == null || resolvedToken.isEmpty()) {
                return ResponseEntity.status(401).body(new ErrorResponse("Missing refresh token"));
            }
            AuthResponse response = authService.refreshToken(resolvedToken);
            // Rotate cookie with new refresh token
            setRefreshCookie(servletResponse, response.getRefreshToken());
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(@CookieValue(value = "refreshToken", required = false) String refreshToken,
                                    HttpServletResponse servletResponse) {
        try {
            if (refreshToken != null && !refreshToken.isEmpty()) {
                authService.logout(refreshToken);
            }
            // Clear cookie
            ResponseCookie cookie = ResponseCookie.from("refreshToken", "")
                    .httpOnly(true)
                    .secure(isSecure())
                    .sameSite(isSecure() ? "None" : "Lax")
                    .path("/")
                    .maxAge(Duration.ZERO)
                    .build();
            servletResponse.addHeader("Set-Cookie", cookie.toString());
            return ResponseEntity.ok(new MessageResponse("Logged out successfully"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @GetMapping("/oauth2/success")
    public ResponseEntity<?> oauth2Success() {
        // TODO: Handle OAuth2 success
        // Generate JWT tokens for OAuth2 authenticated user
        return ResponseEntity.ok(new MessageResponse("OAuth2 login successful"));
    }


    @PostMapping("/2fa/enable")
    public Enable2faResponse enable2fa(@AuthenticationPrincipal CustomUserDetails userDetails) throws Exception {
        return authService.enable2fa(userDetails.getId());
    }

    @PostMapping("/2fa/verify")
    public AuthResponse verify2fa(@AuthenticationPrincipal CustomUserDetails userDetails, 
                                   @RequestBody Verify2faRequest request) {
        return authService.verify2fa(userDetails.getId(), request);
    }

    @PostMapping("/2fa/disable")
    public void disable2fa(@AuthenticationPrincipal CustomUserDetails userDetails) {
        authService.disable2fa(userDetails.getId());
    }

    // Helper response classes
    static class ErrorResponse {
        private String error;

        public ErrorResponse(String error) {
            this.error = error;
        }

        public String getError() {
            return error;
        }

        public void setError(String error) {
            this.error = error;
        }
    }

    static class MessageResponse {
        private String message;

        public MessageResponse(String message) {
            this.message = message;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }

    private void setRefreshCookie(HttpServletResponse servletResponse, String token) {
        if (token == null || token.isEmpty()) return;
        // For cross-site requests (frontend on 5173, backend on 8080), SameSite=None and Secure are required.
        // In local HTTP development, browsers may ignore Secure cookies; fallback uses Lax.
        ResponseCookie cookie = ResponseCookie.from("refreshToken", token)
                .httpOnly(true)
                .secure(isSecure())
                .sameSite(isSecure() ? "None" : "Lax")
                .path("/")
                // 30 days; actual validity is enforced server-side
                .maxAge(Duration.ofDays(30))
                .build();
        servletResponse.addHeader("Set-Cookie", cookie.toString());
    }

    private boolean isSecure() {
        return cookiesSecure;
    }

    private String resolveClientIp(HttpServletRequest request) {
        return authIpFailureRateLimiter.extractClientIp(
            request.getHeader("X-Forwarded-For"),
            request.getHeader("X-Real-IP"),
            request.getRemoteAddr()
        );
    }

    private ResponseEntity<ErrorResponse> checkAuthIpLockout(String clientIp) {
        long retryAfterSeconds = authIpFailureRateLimiter.getRetryAfterSecondsIfLimited(clientIp);
        if (retryAfterSeconds <= 0) {
            return null;
        }

        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
            .header("Retry-After", String.valueOf(retryAfterSeconds))
            .body(new ErrorResponse(
                "Too many failed authentication attempts from this IP. Retry after " +
                retryAfterSeconds + " seconds."
            ));
    }

    @PostMapping("/recover-password")
    public ResponseEntity<?> recoverPassword(@Valid @RequestBody RecoverPasswordRequest request) {
        try {
            authService.initiatePasswordReset(request.getEmail());
            return ResponseEntity.ok(new MessageResponse("Password reset email sent."));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@Valid @RequestBody ResetPasswordRequest request,
                                           HttpServletResponse servletResponse) {
        try {
            authService.resetPassword(request.getToken(), request.getNewPassword());
            //Clear refresh token cookie so the current browser is logged out after pasword reset
            ResponseCookie cookie = ResponseCookie.from("refreshToken", "")
                    .httpOnly(true)
                    .secure(isSecure())
                    .sameSite(isSecure() ? "None" : "Lax")
                    .path("/")
                    .maxAge(Duration.ZERO)
                    .build();
            servletResponse.addHeader("Set-Cookie", cookie.toString());
            return ResponseEntity.ok(new MessageResponse("Password has been reset successfully."));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        }
    }
}
