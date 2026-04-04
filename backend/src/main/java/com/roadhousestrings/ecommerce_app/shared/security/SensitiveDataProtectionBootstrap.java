package com.roadhousestrings.ecommerce_app.shared.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class SensitiveDataProtectionBootstrap {

    public SensitiveDataProtectionBootstrap(@Value("${app.encryption.master-key:}") String masterKey) {
        SensitiveDataProtection.configure(masterKey);
    }
}
