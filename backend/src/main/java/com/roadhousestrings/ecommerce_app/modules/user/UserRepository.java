package com.roadhousestrings.ecommerce_app.modules.user;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.roadhousestrings.ecommerce_app.shared.security.SensitiveDataProtection;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailLookupHash(String emailLookupHash);

    @Query(value = "SELECT * FROM users WHERE LOWER(email) = LOWER(:email) LIMIT 1", nativeQuery = true)
    Optional<User> findLegacyByRawEmail(@Param("email") String email);

    default Optional<User> findByEmail(String email) {
        String normalizedEmail = SensitiveDataProtection.normalizeEmail(email);
        if (normalizedEmail == null) {
            return Optional.empty();
        }

        Optional<User> byLookupHash = findByEmailLookupHash(SensitiveDataProtection.emailLookupHash(normalizedEmail));
        return byLookupHash.isPresent() ? byLookupHash : findLegacyByRawEmail(normalizedEmail);
    }

    @Query("SELECT u FROM User u WHERE " +
           "LOWER(u.firstName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(u.lastName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(u.email) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(u.phone) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "CAST(u.id AS string) LIKE CONCAT('%', :search, '%')")
    Page<User> searchUsers(@Param("search") String search, Pageable pageable);
}
