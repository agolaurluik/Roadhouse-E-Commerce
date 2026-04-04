package com.roadhousestrings.ecommerce_app.modules.user.token;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.roadhousestrings.ecommerce_app.shared.security.SensitiveDataProtection;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {
    @Query("SELECT prt FROM PasswordResetToken prt WHERE prt.token = :token")
    Optional<PasswordResetToken> findByTokenValue(@Param("token") String token);

    default Optional<PasswordResetToken> findByToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }

        Optional<PasswordResetToken> protectedMatch = findByTokenValue(SensitiveDataProtection.opaqueTokenHash(token));
        return protectedMatch.isPresent() ? protectedMatch : findByTokenValue(token);
    }
    
}
