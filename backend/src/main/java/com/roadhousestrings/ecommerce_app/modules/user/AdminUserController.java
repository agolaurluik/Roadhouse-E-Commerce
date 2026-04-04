package com.roadhousestrings.ecommerce_app.modules.user;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.roadhousestrings.ecommerce_app.modules.user.dto.AdminUserResponse;

import java.util.Comparator;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/users")
@CrossOrigin(origins = {
    "http://localhost:5173",
    "https://localhost:5173",
    "http://localhost:5174",
    "https://localhost:5174"
})
@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
public class AdminUserController {

    @Autowired
    private UserRepository userRepository;

    @GetMapping
    public ResponseEntity<Map<String, Object>> listUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir) {

        Sort sort = sortDir.equalsIgnoreCase("desc")
                ? Sort.by(sortBy).descending()
                : Sort.by(sortBy).ascending();

        Pageable pageable = PageRequest.of(page, size, sort);

        List<User> users = userRepository.findAll().stream()
                .filter(user -> matchesSearch(user, search))
                .sorted(resolveComparator(sortBy, sortDir))
                .toList();

        Page<User> userPage = toPage(users, pageable);

        var userDtos = userPage.getContent().stream()
                .map(AdminUserResponse::new)
                .toList();

        Map<String, Object> response = Map.of(
            "content", userDtos,
                "page", userPage.getNumber(),
                "size", userPage.getSize(),
                "totalElements", userPage.getTotalElements(),
                "totalPages", userPage.getTotalPages()
        );

        return ResponseEntity.ok(response);
    }

    private boolean matchesSearch(User user, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }

        String needle = search.trim().toLowerCase(Locale.ROOT);
        return contains(user.getFirstName(), needle)
                || contains(user.getLastName(), needle)
                || contains(user.getEmail(), needle)
                || contains(user.getPhone(), needle)
                || (user.getId() != null && String.valueOf(user.getId()).contains(needle));
    }

    private Comparator<User> resolveComparator(String sortBy, String sortDir) {
        Comparator<User> comparator = switch (sortBy == null ? "id" : sortBy) {
            case "firstName" -> Comparator.comparing(User::getFirstName,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            case "lastName" -> Comparator.comparing(User::getLastName,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            case "email" -> Comparator.comparing(User::getEmail,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            case "phone" -> Comparator.comparing(User::getPhone,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            case "createdAt" -> Comparator.comparing(User::getCreatedAt,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            default -> Comparator.comparing(User::getId, Comparator.nullsLast(Comparator.naturalOrder()));
        };

        return "desc".equalsIgnoreCase(sortDir) ? comparator.reversed() : comparator;
    }

    @SuppressWarnings("null")
    private Page<User> toPage(List<User> users, Pageable pageable) {
        int start = (int) pageable.getOffset();
        if (start >= users.size()) {
            return new PageImpl<>(Collections.emptyList(), pageable, users.size());
        }

        int end = Math.min(start + pageable.getPageSize(), users.size());
        List<User> pageContent = users.subList(start, end);
        return new PageImpl<>(pageContent, pageable, users.size());
    }

    private boolean contains(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    @PutMapping("/{userId}/roles")
    public ResponseEntity<AdminUserResponse> updateUserRoles(
            @PathVariable Long userId,
            @RequestBody Map<String, java.util.List<String>> body) {

        User user = userRepository.findById(Objects.requireNonNull(userId, "userId"))
                .orElseThrow(() -> new RuntimeException("User not found"));

        java.util.List<String> roleNames = body.get("roles");
        if (roleNames == null) {
            return ResponseEntity.badRequest().build();
        }

        Set<User.Role> roles;
        try {
            roles = roleNames.stream()
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .filter(r -> !r.isEmpty())
                    .map(r -> r.toUpperCase().replace("ROLE_", ""))
                    .map(User.Role::valueOf)
                    .collect(Collectors.toSet());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().build();
        }

        boolean targetIsSuperAdmin = user.getRoles().contains(User.Role.SUPER_ADMIN);
        if (targetIsSuperAdmin) {
            boolean keepingSuperAdminOnly = roles.size() == 1 && roles.contains(User.Role.SUPER_ADMIN);
            if (!keepingSuperAdminOnly) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }
        } else if (roles.contains(User.Role.SUPER_ADMIN)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        user.setRoles(roles);
        user = userRepository.save(user);

        return ResponseEntity.ok(new AdminUserResponse(user));
    }
}
