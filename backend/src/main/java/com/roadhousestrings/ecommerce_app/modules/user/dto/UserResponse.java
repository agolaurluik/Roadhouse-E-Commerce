package com.roadhousestrings.ecommerce_app.modules.user.dto;

import java.util.LinkedHashSet;
import java.util.Set;

public class UserResponse {
    private Long id;
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private boolean twoFactorEnabled;
    private Set<String> roles = new LinkedHashSet<>();
    private boolean adminTwoFactorRequired;
    private boolean oauthUser;
    private String oauthProvider;

    public UserResponse() {}

    public UserResponse(Long id, String firstName, String lastName, String email, String phone,
                        boolean twoFactorEnabled, Set<String> roles, boolean adminTwoFactorRequired,
                        boolean oauthUser, String oauthProvider) {
        this.id = id;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.phone = phone;
        this.twoFactorEnabled = twoFactorEnabled;
        this.roles = roles;
        this.adminTwoFactorRequired = adminTwoFactorRequired;
        this.oauthUser = oauthUser;
        this.oauthProvider = oauthProvider;
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public boolean isTwoFactorEnabled() {
        return twoFactorEnabled;
    }

    public void setTwoFactorEnabled(boolean twoFactorEnabled) {
        this.twoFactorEnabled = twoFactorEnabled;
    }

    public Set<String> getRoles() {
        return roles;
    }

    public void setRoles(Set<String> roles) {
        this.roles = roles;
    }

    public boolean isAdminTwoFactorRequired() {
        return adminTwoFactorRequired;
    }

    public void setAdminTwoFactorRequired(boolean adminTwoFactorRequired) {
        this.adminTwoFactorRequired = adminTwoFactorRequired;
    }

    public boolean isOauthUser() {
        return oauthUser;
    }

    public void setOauthUser(boolean oauthUser) {
        this.oauthUser = oauthUser;
    }

    public String getOauthProvider() {
        return oauthProvider;
    }

    public void setOauthProvider(String oauthProvider) {
        this.oauthProvider = oauthProvider;
    }
}