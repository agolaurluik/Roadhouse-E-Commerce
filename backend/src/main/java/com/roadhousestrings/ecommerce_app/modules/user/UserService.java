package com.roadhousestrings.ecommerce_app.modules.user;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

import com.roadhousestrings.ecommerce_app.modules.user.auth.OAuthAccountRepository;
import com.roadhousestrings.ecommerce_app.shared.security.AdminTwoFactorAccessEvaluator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.roadhousestrings.ecommerce_app.modules.user.dto.UpdateUserRequest;
import com.roadhousestrings.ecommerce_app.modules.user.dto.UserResponse;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AdminTwoFactorAccessEvaluator adminTwoFactorAccessEvaluator;

    @Autowired(required = false)
    private OAuthAccountRepository oauthAccountRepository;

    public UserResponse getCurrentUser(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + email));

        return toUserResponse(user);
    }

    @Transactional
    public UserResponse updateUser(String email, UpdateUserRequest request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + email));

        if (request.getFirstName() != null) {
            user.setFirstName(request.getFirstName());
        }
        if (request.getLastName() != null) {
            user.setLastName(request.getLastName());
        }
        if (request.getPhone() != null) {
            user.setPhone(request.getPhone());
        }

        userRepository.save(java.util.Objects.requireNonNull(user));

        return toUserResponse(user);
    }

    private UserResponse toUserResponse(User user) {
        Set<String> roleNames = user.getRoles().stream()
                .map(Enum::name)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        boolean adminTwoFactorRequired = adminTwoFactorAccessEvaluator != null
            && adminTwoFactorAccessEvaluator.isAdminTwoFactorRequired(user);

        boolean oauthUser = false;
        String oauthProvider = null;
        if (oauthAccountRepository != null && user.getId() != null) {
            var oauthAccount = oauthAccountRepository.findFirstByUserIdOrderByCreatedAtAsc(user.getId());
            oauthUser = oauthAccount.isPresent();
            oauthProvider = oauthAccount.map(account -> account.getProvider().name()).orElse(null);
        }

        return new UserResponse(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getPhone(),
                user.isTwoFactorEnabled(),
                roleNames,
            adminTwoFactorRequired,
            oauthUser,
            oauthProvider
        );
    }
}