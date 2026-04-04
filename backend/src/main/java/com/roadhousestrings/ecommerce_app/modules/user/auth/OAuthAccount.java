package com.roadhousestrings.ecommerce_app.modules.user.auth;

import java.time.Instant;

import com.roadhousestrings.ecommerce_app.modules.user.User;

import jakarta.persistence.*; // All annotations used below are from jakarta.persistence package, so I can import all at once, no subpackages there

@Entity
@Table(name = "oauth_accounts", uniqueConstraints = {
        @jakarta.persistence.UniqueConstraint(columnNames = { "provider", "providerUserId" })
})
public class OAuthAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // github or google user id
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OAuthProvider provider;

    @Column(nullable = false, length = 255)
    private String providerUserId;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    public OAuthAccount() {

    }

    public enum OAuthProvider {
        GITHUB, GOOGLE
    }

    public OAuthAccount(OAuthProvider provider, String providerUserId, User user) {
        this.provider = provider;
        this.providerUserId = providerUserId;
        this.user = user;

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

    public OAuthProvider getProvider() {
        return provider;
    }

    public void setProvider(OAuthProvider provider) {
        this.provider = provider;
    }

    public String getProviderUserId() {
        return providerUserId;
    }

    public void setProviderUserId(String providerUserId) {
        this.providerUserId = providerUserId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}