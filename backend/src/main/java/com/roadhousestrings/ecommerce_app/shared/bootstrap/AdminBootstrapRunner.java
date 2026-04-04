package com.roadhousestrings.ecommerce_app.shared.bootstrap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;

/**
 * One-time admin bootstrap for production-like environments.
 * Creates an admin user if none exists and required env vars are set.
 */
@Component
public class AdminBootstrapRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    @Value("${app.bootstrap.admin.enabled:true}")
    private boolean bootstrapEnabled;

    @Value("${app.bootstrap.admin.email:}")
    private String adminEmail;

    @Value("${app.bootstrap.admin.password:}")
    private String adminPassword;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrapRunner(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (!bootstrapEnabled) {
            return; // explicitly disabled
        }

        boolean adminExists = userRepository.findAll().stream()
            .anyMatch(u -> u.getRoles().contains(User.Role.ADMIN)
                || u.getRoles().contains(User.Role.SUPER_ADMIN));

        if (adminExists) {
            return; // admin already present; nothing to do
        }

        if (adminEmail == null || adminEmail.isBlank() || adminPassword == null || adminPassword.isBlank()) {
            log.warn("Admin bootstrap skipped: set app.bootstrap.admin.email and app.bootstrap.admin.password env vars to create the first admin user.");
            return;
        }

        User admin = new User("Admin", "User", adminEmail, passwordEncoder.encode(adminPassword), null);
        admin.getRoles().add(User.Role.SUPER_ADMIN);
        admin.getRoles().add(User.Role.CUSTOMER);
        admin.setTwoFactorEnabled(false);
        userRepository.save(admin);

        log.info("Super admin user created with email {}. Please change the password and enable 2FA immediately.", adminEmail);
    }
}
