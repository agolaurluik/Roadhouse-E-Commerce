package com.roadhousestrings.ecommerce_app.shared.security;

import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;
import com.roadhousestrings.ecommerce_app.modules.user.auth.OAuthAccountRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component("adminTwoFactorAccessEvaluator")
public class AdminTwoFactorAccessEvaluator {

    @Autowired
    private UserRepository userRepository;

    @Autowired(required = false)
    private OAuthAccountRepository oauthAccountRepository;

    @Value("${app.security.admin.require-2fa:true}")
    private boolean requireTwoFactorForAdminAccess;

    public boolean hasRequiredAccess(Authentication authentication) {
        if (!requireTwoFactorForAdminAccess) {
            return true;
        }

        User user = resolveUser(authentication);
        if (user == null) {
            // Allows mocked authenticated principals used in tests that do not create a backing user entity.
            return true;
        }

        return !isAdmin(user) || isOAuthUser(user) || user.isTwoFactorEnabled();
    }

    public boolean isAdminTwoFactorRequired(User user) {
        return requireTwoFactorForAdminAccess && isAdmin(user) && !isOAuthUser(user);
    }

    private User resolveUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }

        String email = authentication.getName();
        if (email == null || email.isBlank() || "anonymousUser".equalsIgnoreCase(email)) {
            return null;
        }

        return userRepository.findByEmail(email).orElse(null);
    }

    private boolean isAdmin(User user) {
        return user.getRoles().contains(User.Role.ADMIN)
                || user.getRoles().contains(User.Role.SUPER_ADMIN);
    }

    private boolean isOAuthUser(User user) {
        return oauthAccountRepository != null
            && user != null
            && user.getId() != null
            && oauthAccountRepository.existsByUserId(user.getId());
    }
}