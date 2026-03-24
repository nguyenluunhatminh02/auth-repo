package com.enterprise.auth.security;

import com.enterprise.auth.entity.Role;
import com.enterprise.auth.entity.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("UserPrincipal Tests")
class UserPrincipalTest {

    @Test
    @DisplayName("Should create UserPrincipal from User entity")
    void shouldCreateUserPrincipalFromUserEntity() {
        // Given
        Role userRole = Role.builder()
                .id(UUID.randomUUID())
                .name("USER")
                .permissions(Set.of())
                .build();

        User user = User.builder()
                .id(UUID.randomUUID())
                .email("test@example.com")
                .passwordHash("hashedPassword")
                .firstName("John")
                .lastName("Doe")
                .emailVerified(true)
                .mfaEnabled(false)
                .enabled(true)
                .roles(Set.of(userRole))
                .build();

        // When
        UserPrincipal principal = UserPrincipal.create(user);

        // Then
        assertThat(principal.getId()).isEqualTo(user.getId());
        assertThat(principal.getEmail()).isEqualTo("test@example.com");
        assertThat(principal.getPassword()).isEqualTo("hashedPassword");
        assertThat(principal.getFirstName()).isEqualTo("John");
        assertThat(principal.getLastName()).isEqualTo("Doe");
        assertThat(principal.isEmailVerified()).isTrue();
        assertThat(principal.isMfaEnabled()).isFalse();
        assertThat(principal.isEnabled()).isTrue();
    }

    @Test
    @DisplayName("Should return username as email")
    void shouldReturnUsernameAsEmail() {
        // Given
        User user = User.builder()
                .id(UUID.randomUUID())
                .email("user@example.com")
                .passwordHash("password")
                .firstName("Test")
                .lastName("User")
                .emailVerified(true)
                .enabled(true)
                .roles(Set.of())
                .build();

        // When
        UserPrincipal principal = UserPrincipal.create(user);

        // Then
        assertThat(principal.getUsername()).isEqualTo("user@example.com");
    }

    @Test
    @DisplayName("Should include role authorities")
    void shouldIncludeRoleAuthorities() {
        // Given
        Role adminRole = Role.builder()
                .id(UUID.randomUUID())
                .name("ADMIN")
                .permissions(Set.of())
                .build();

        User user = User.builder()
                .id(UUID.randomUUID())
                .email("admin@example.com")
                .passwordHash("password")
                .firstName("Admin")
                .lastName("User")
                .emailVerified(true)
                .enabled(true)
                .roles(Set.of(adminRole))
                .build();

        // When
        UserPrincipal principal = UserPrincipal.create(user);

        // Then
        assertThat(principal.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .contains("ROLE_ADMIN");
    }

    @Test
    @DisplayName("Should reflect account locked status")
    void shouldReflectAccountLockedStatus() {
        // Given - unlocked user
        User unlockedUser = User.builder()
                .id(UUID.randomUUID())
                .email("unlocked@example.com")
                .passwordHash("password")
                .firstName("Unlocked")
                .lastName("User")
                .emailVerified(true)
                .enabled(true)
                .roles(Set.of())
                .build();

        // When
        UserPrincipal unlockedPrincipal = UserPrincipal.create(unlockedUser);

        // Then
        assertThat(unlockedPrincipal.isAccountNonLocked()).isTrue();
    }
}
