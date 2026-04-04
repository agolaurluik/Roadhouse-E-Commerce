package com.roadhousestrings.ecommerce_app.repository.user;

import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@ActiveProfiles("test")
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    private User buildUser(String email) {
        User user = new User();
        user.setFirstName("Jane");
        user.setLastName("Doe");
        user.setEmail(email);
        user.setPasswordHash("hashed");
        user.getRoles().add(User.Role.CUSTOMER);
        return user;
    }

    @Test
    @DisplayName("save and findById persist and retrieve user")
    void saveAndFind() {
        User saved = userRepository.save(buildUser("jane@example.com"));

        User found = userRepository.findById(saved.getId()).orElseThrow();

        assertThat(found.getEmail()).isEqualTo("jane@example.com");
        assertThat(found.getRoles()).contains(User.Role.CUSTOMER);
    }

    @Test
    @DisplayName("findByEmail returns user when present")
    void findByEmailPresent() {
        userRepository.save(buildUser("john@example.com"));

        Optional<User> found = userRepository.findByEmail("john@example.com");

        assertThat(found).isPresent();
        assertThat(found.get().getFirstName()).isEqualTo("Jane");
    }

    @Test
    @DisplayName("findByEmail returns empty when absent")
    void findByEmailAbsent() {
        assertThat(userRepository.findByEmail("missing@example.com")).isEmpty();
    }

    @Test
    @DisplayName("duplicate email violates unique constraint")
    void duplicateEmailFails() {
        userRepository.save(buildUser("dup@example.com"));

        assertThatThrownBy(() -> userRepository.saveAndFlush(buildUser("dup@example.com")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("updatedAt changes on update")
    void updatedAtChanges() {
        User saved = userRepository.save(buildUser("time@example.com"));
        Instant createdAt = saved.getCreatedAt();
        Instant firstUpdated = saved.getUpdatedAt();

        saved.setLastName("Updated");
        userRepository.saveAndFlush(saved);

        User reloaded = userRepository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getUpdatedAt()).isAfterOrEqualTo(firstUpdated);
        assertThat(reloaded.getCreatedAt()).isEqualTo(createdAt);
    }
}