package com.roadhousestrings.ecommerce_app.modules.user.token;

import jakarta.persistence.*;
import java.time.Instant;

import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.shared.security.SensitiveDataProtection;

@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {
    public String getToken() {
        return getRawToken() != null ? getRawToken() : getRefreshTokenHash();
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String refreshTokenHash;

    @Transient
    private String rawToken;

    @Column(nullable = false)
    private Instant expiryDate;

    @Column(nullable = false)
    private boolean revoked = false;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    public RefreshToken() {
    }

    public RefreshToken(User user, String refreshTokenHash, Instant expiryDate) {
        this.user = user;
        this.refreshTokenHash = refreshTokenHash;
        this.rawToken = refreshTokenHash;
        this.expiryDate = expiryDate;

    }

    @PrePersist
    @PreUpdate
    public void protectTokenAtRest() {
        if (refreshTokenHash == null || refreshTokenHash.isBlank()) {
            return;
        }
        if (!SensitiveDataProtection.isOpaqueTokenHash(refreshTokenHash)) {
            rawToken = refreshTokenHash;
            refreshTokenHash = SensitiveDataProtection.opaqueTokenHash(refreshTokenHash);
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getRefreshTokenHash() {
        return refreshTokenHash;
    }

    public void setRefreshTokenHash(String refreshTokenHash) {
        this.refreshTokenHash = refreshTokenHash;
        this.rawToken = SensitiveDataProtection.isOpaqueTokenHash(refreshTokenHash) ? null : refreshTokenHash;
    }

    public String getRawToken() {
        return rawToken;
    }

    public void setRawToken(String rawToken) {
        this.rawToken = rawToken;
    }

    public Instant getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(Instant expiryDate) {
        this.expiryDate = expiryDate;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public boolean isRevoked() {
        return revoked;
    }

    public void setRevoked(boolean revoked) {
        this.revoked = revoked;
    }

    public boolean isExpired() {
        return Instant.now().isAfter(expiryDate);
    }
}
