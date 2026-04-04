package com.roadhousestrings.ecommerce_app.service.user;

import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;
import com.roadhousestrings.ecommerce_app.modules.user.UserService;
import com.roadhousestrings.ecommerce_app.modules.user.auth.OAuthAccountRepository;
import com.roadhousestrings.ecommerce_app.modules.user.dto.UserResponse;
import com.roadhousestrings.ecommerce_app.shared.security.AdminTwoFactorAccessEvaluator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AdminTwoFactorAccessEvaluator adminTwoFactorAccessEvaluator;

    @Mock
    private OAuthAccountRepository oauthAccountRepository;

    @InjectMocks
    private UserService userService;

    private User buildUser() {
        User user = new User();
        user.setId(1L);
        user.setFirstName("Jane");
        user.setLastName("Doe");
        user.setEmail("jane@example.com");
        user.setPhone("555-1234");
        user.setPasswordHash("hashed");
        return user;
    }

    @Test
    @DisplayName("getCurrentUser returns UserResponse when user exists")
    void getCurrentUserSuccess() {
        User user = buildUser();
        when(userRepository.findByEmail("jane@example.com")).thenReturn(Optional.of(user));

        UserResponse response = userService.getCurrentUser("jane@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getFirstName()).isEqualTo("Jane");
        assertThat(response.getLastName()).isEqualTo("Doe");
        assertThat(response.getEmail()).isEqualTo("jane@example.com");
        assertThat(response.getPhone()).isEqualTo("555-1234");
        assertThat(response.isOauthUser()).isFalse();
        assertThat(response.getOauthProvider()).isNull();

        verify(userRepository).findByEmail("jane@example.com");
    }

    @Test
    @DisplayName("getCurrentUser throws UsernameNotFoundException when user not found")
    void getCurrentUserNotFound() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getCurrentUser("missing@example.com"))
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessageContaining("User not found with email: missing@example.com");

        verify(userRepository).findByEmail("missing@example.com");
    }

    @Test
    @DisplayName("getCurrentUser handles null phone gracefully")
    void getCurrentUserWithNullPhone() {
        User user = buildUser();
        user.setPhone(null);
        when(userRepository.findByEmail("jane@example.com")).thenReturn(Optional.of(user));

        UserResponse response = userService.getCurrentUser("jane@example.com");

        assertThat(response.getPhone()).isNull();
        assertThat(response.getEmail()).isEqualTo("jane@example.com");
        assertThat(response.isOauthUser()).isFalse();
    }
}
