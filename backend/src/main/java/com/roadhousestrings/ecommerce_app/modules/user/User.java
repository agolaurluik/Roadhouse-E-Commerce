package com.roadhousestrings.ecommerce_app.modules.user;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.roadhousestrings.ecommerce_app.modules.cart.Cart;
import com.roadhousestrings.ecommerce_app.shared.security.EncryptedStringConverter;
import com.roadhousestrings.ecommerce_app.shared.security.SensitiveDataProtection;

import jakarta.persistence.*;
import jakarta.validation.constraints.Email;

@Entity
@JsonIgnoreProperties({ "hibernateLazyInitializer", "handler" })
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private Long version;

    @Convert(converter = EncryptedStringConverter.class)
    private String firstName;

    @Convert(converter = EncryptedStringConverter.class)
    private String lastName;

    @Email
    @Convert(converter = EncryptedStringConverter.class)
    @Column(nullable = false, length = 512)
    private String email;

    @Column(name = "email_lookup_hash", unique = true, length = 96)
    private String emailLookupHash;

    @JsonIgnore
    @Column(nullable = false)
    private String passwordHash;

    @Convert(converter = EncryptedStringConverter.class)
    private String phone;

    @ElementCollection(fetch = FetchType.EAGER)
    @Enumerated(EnumType.STRING)
    private Set<Role> roles = new HashSet<>();

    @Column(nullable = false)
    private boolean twoFactorEnabled = false;

    @JsonIgnore
    @Convert(converter = EncryptedStringConverter.class)
    private String twoFactorSecret;

    @JsonIgnore
    @ElementCollection(fetch = FetchType.LAZY)
    @Column(name = "backup_code")
    private Set<String> backupCodes = new HashSet<>();

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @JsonIgnore
    @OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
    private List<Cart> carts;

    @PrePersist
    public void onCreate() {
        createdAt = createdAt == null ? Instant.now() : createdAt;
        updatedAt = Instant.now();
        emailLookupHash = SensitiveDataProtection.emailLookupHash(email);
    }

    @PreUpdate
    public void onUpdate() {
        updatedAt = Instant.now();
        emailLookupHash = SensitiveDataProtection.emailLookupHash(email);
    }

    public User() {
    }

    public enum Role {
        CUSTOMER, ADMIN, SUPER_ADMIN
    }

    public User(String firstName, String lastName, String email, String passwordHash, String phone) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = SensitiveDataProtection.normalizeEmail(email);
        this.passwordHash = passwordHash;
        this.phone = phone;
        this.emailLookupHash = SensitiveDataProtection.emailLookupHash(this.email);
    }

    //-------------------------------- Getters, setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = SensitiveDataProtection.normalizeEmail(email);
        this.emailLookupHash = SensitiveDataProtection.emailLookupHash(this.email);
    }

    public String getEmailLookupHash() {
        return emailLookupHash;
    }

    public void setEmailLookupHash(String emailLookupHash) {
        this.emailLookupHash = emailLookupHash;
    }

    public List<Cart> getCarts() {
        return carts;
    }

    public void setCarts(List<Cart> carts) {
        this.carts = carts;
    }

    @JsonIgnore
    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public void setPassword(String password) {
        this.passwordHash = password;
    }

    @JsonIgnore
    public String getPassword() {
        return getPasswordHash();
    }

    public boolean isEnabled() {
        // For now, always enabled. Add logic if needed.
        return true;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public Set<Role> getRoles() {
        return roles;
    }

    public void setRoles(Set<Role> roles) {
        this.roles = roles;
    }

    public boolean isTwoFactorEnabled() {
        return twoFactorEnabled;
    }

    public void setTwoFactorEnabled(boolean twoFactorEnabled) {
        this.twoFactorEnabled = twoFactorEnabled;
    }

    @JsonIgnore
    public String getTwoFactorSecret() {
        return twoFactorSecret;
    }

    public void setTwoFactorSecret(String twoFactorSecret) {
        this.twoFactorSecret = twoFactorSecret;
    }

    @JsonIgnore
    public Set<String> getBackupCodes() {
        return backupCodes;
    }

    public void setBackupCodes(Set<String> backupCodes) {
        this.backupCodes = backupCodes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

}