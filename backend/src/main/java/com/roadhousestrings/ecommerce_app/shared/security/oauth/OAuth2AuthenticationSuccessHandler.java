package com.roadhousestrings.ecommerce_app.shared.security.oauth;

import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;
import com.roadhousestrings.ecommerce_app.modules.user.auth.OAuthAccount;
import com.roadhousestrings.ecommerce_app.modules.user.auth.OAuthAccountRepository;
import com.roadhousestrings.ecommerce_app.modules.user.token.RefreshTokenService;
import com.roadhousestrings.ecommerce_app.shared.security.JwtTokenProvider;

import org.springframework.http.ResponseCookie;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;


import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Component
public class OAuth2AuthenticationSuccessHandler implements AuthenticationSuccessHandler {

    private final UserRepository userRepository;
    private final OAuthAccountRepository oauthAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final RefreshTokenService refreshTokenService;

    @Value("${app.jwt.access-token-expiration-ms}")
    private long accessTokenExpirationMs;

    @Value("${app.oauth2.redirect-uri:http://localhost:5173/oauth/callback}")
    private String frontendRedirectUri;

    @Value("${app.cookies.secure:true}")
    private boolean cookiesSecure;

    public OAuth2AuthenticationSuccessHandler(UserRepository userRepository,
                                              OAuthAccountRepository oauthAccountRepository,
                                              JwtTokenProvider tokenProvider,
                                              RefreshTokenService refreshTokenService) {
        this.userRepository = userRepository;
        this.oauthAccountRepository = oauthAccountRepository;
        this.passwordEncoder = new BCryptPasswordEncoder();
        this.tokenProvider = tokenProvider;
        this.refreshTokenService = refreshTokenService;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException, ServletException {
        if (!(authentication instanceof OAuth2AuthenticationToken oAuth2Auth)) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unsupported authentication type");
            return;
        }

        OAuth2User oAuth2User = oAuth2Auth.getPrincipal();
        Map<String, Object> attrs = oAuth2User.getAttributes();

        String email = (String) attrs.get("email");
        String firstName = (String) attrs.getOrDefault("given_name", "");
        String lastName = (String) attrs.getOrDefault("family_name", "");
        String nameFallback = (String) attrs.getOrDefault("name", "");

        if ((firstName == null || firstName.isEmpty()) && nameFallback != null) {
            firstName = nameFallback;
        }

        if (email == null || email.isEmpty()) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Email not provided by OAuth provider");
            return;
        }

        final String resolvedEmail = email;
        final String resolvedFirstName = firstName;
        final String resolvedLastName = lastName;

        User user = userRepository.findByEmail(email).orElseGet(() -> {
            User newUser = new User();
            newUser.setEmail(resolvedEmail);
            newUser.setFirstName(resolvedFirstName);
            newUser.setLastName(resolvedLastName);
            // Set a random password hash so the field is non-null; login will use OAuth2
            newUser.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
            newUser.getRoles().add(User.Role.CUSTOMER);
            newUser.setTwoFactorEnabled(false);
            return userRepository.save(newUser);
        });

        // Update missing names on subsequent logins
        boolean updated = false;
        if ((user.getFirstName() == null || user.getFirstName().isEmpty()) && firstName != null) {
            user.setFirstName(firstName);
            updated = true;
        }
        if ((user.getLastName() == null || user.getLastName().isEmpty()) && lastName != null) {
            user.setLastName(lastName);
            updated = true;
        }
        if (updated) {
            userRepository.save(user);
        }

        OAuthAccount.OAuthProvider provider = resolveProvider(oAuth2Auth.getAuthorizedClientRegistrationId());
        String providerUserId = resolveProviderUserId(provider, attrs);
        if (provider != null && providerUserId != null && !providerUserId.isBlank()
            && !oauthAccountRepository.existsByUserIdAndProvider(user.getId(), provider)) {
            oauthAccountRepository.save(new OAuthAccount(provider, providerUserId, user));
        }

        // Generate tokens
        String accessToken = tokenProvider.generateAccessToken(user.getEmail());
        var refreshToken = refreshTokenService.createRefreshToken(user.getId());

        // Set HttpOnly refresh token cookie
        ResponseCookie cookie = ResponseCookie.from("refreshToken", refreshToken.getRawToken())
            .httpOnly(true)
            .secure(cookiesSecure)
            .sameSite(cookiesSecure ? "None" : "Lax")
            .path("/")
            .maxAge(Duration.ofDays(30).getSeconds())
            .build();
        response.addHeader("Set-Cookie", cookie.toString());

        String redirectUrl = UriComponentsBuilder.fromUriString(Objects.requireNonNull(frontendRedirectUri, "frontendRedirectUri"))
            .queryParam("accessToken", accessToken)
            .queryParam("expiresIn", accessTokenExpirationMs / 1000)
            .build(true)
            .toUriString();

        response.sendRedirect(redirectUrl);
    }

    private OAuthAccount.OAuthProvider resolveProvider(String registrationId) {
        if (registrationId == null || registrationId.isBlank()) {
            return null;
        }

        return switch (registrationId.toUpperCase(java.util.Locale.ROOT)) {
            case "GOOGLE" -> OAuthAccount.OAuthProvider.GOOGLE;
            case "GITHUB" -> OAuthAccount.OAuthProvider.GITHUB;
            default -> null;
        };
    }

    private String resolveProviderUserId(OAuthAccount.OAuthProvider provider, Map<String, Object> attributes) {
        if (provider == null || attributes == null || attributes.isEmpty()) {
            return null;
        }

        return switch (provider) {
            case GOOGLE -> getStringAttribute(attributes, "sub");
            case GITHUB -> {
                String id = getStringAttribute(attributes, "id");
                yield (id != null && !id.isBlank()) ? id : getStringAttribute(attributes, "login");
            }
        };
    }

    private String getStringAttribute(Map<String, Object> attributes, String key) {
        Object value = attributes.get(key);
        return value == null ? null : String.valueOf(value);
    }
}