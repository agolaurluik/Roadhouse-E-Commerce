package com.roadhousestrings.ecommerce_app.modules.user.token;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.shared.security.SensitiveDataProtection;

import java.util.Optional;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    @Query("SELECT rt FROM RefreshToken rt WHERE rt.refreshTokenHash = :refreshTokenHash")
    Optional<RefreshToken> findByRefreshTokenHashValue(@Param("refreshTokenHash") String refreshTokenHash);

    default Optional<RefreshToken> findByRefreshTokenHash(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return Optional.empty();
        }

        Optional<RefreshToken> protectedMatch = findByRefreshTokenHashValue(
                SensitiveDataProtection.opaqueTokenHash(refreshToken));
        return protectedMatch.isPresent() ? protectedMatch : findByRefreshTokenHashValue(refreshToken);
    }
    
    @Modifying
    @Query("DELETE FROM RefreshToken rt WHERE rt.user = :user")
    void deleteByUser(User user);
    
    @Modifying
    @Query("UPDATE RefreshToken rt SET rt.revoked = true WHERE rt.user = :user")
    void revokeAllUserTokens(User user);
}
