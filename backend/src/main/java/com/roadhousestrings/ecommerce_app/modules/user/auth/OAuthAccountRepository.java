package com.roadhousestrings.ecommerce_app.modules.user.auth;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OAuthAccountRepository extends JpaRepository<OAuthAccount, Long> {
    boolean existsByUserId(Long userId);

    boolean existsByUserIdAndProvider(Long userId, OAuthAccount.OAuthProvider provider);

    Optional<OAuthAccount> findFirstByUserIdOrderByCreatedAtAsc(Long userId);
}