package com.enterprise.auth.repository;

import com.enterprise.auth.entity.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Repository tests using DataJpaTest with H2 in-memory database.
 */
@DataJpaTest
@ActiveProfiles("test")
@DisplayName("UserRepository Tests")
class UserRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("Should find user by email")
    void shouldFindUserByEmail() {
        // Given
        User user = User.builder()
                .email("test@example.com")
                .passwordHash("$2a$12$hashedPassword")
                .firstName("Test")
                .lastName("User")
                .emailVerified(true)
                .enabled(true)
                .mfaEnabled(false)
                .roles(Set.of())
                .build();
        
        entityManager.persist(user);
        entityManager.flush();

        // When
        Optional<User> found = userRepository.findByEmail("test@example.com");

        // Then
        assertThat(found).isPresent();
        assertThat(found.get().getEmail()).isEqualTo("test@example.com");
        assertThat(found.get().getFirstName()).isEqualTo("Test");
    }

    @Test
    @DisplayName("Should return empty when user not found by email")
    void shouldReturnEmptyWhenUserNotFoundByEmail() {
        // When
        Optional<User> found = userRepository.findByEmail("nonexistent@example.com");

        // Then
        assertThat(found).isEmpty();
    }

    @Test
    @DisplayName("Should check if email exists")
    void shouldCheckIfEmailExists() {
        // Given
        User user = User.builder()
                .email("exists@example.com")
                .passwordHash("$2a$12$hashedPassword")
                .firstName("Exists")
                .lastName("User")
                .emailVerified(true)
                .enabled(true)
                .mfaEnabled(false)
                .roles(Set.of())
                .build();
        
        entityManager.persist(user);
        entityManager.flush();

        // When/Then
        assertThat(userRepository.existsByEmail("exists@example.com")).isTrue();
        assertThat(userRepository.existsByEmail("notexists@example.com")).isFalse();
    }

    @Test
    @DisplayName("Should find user by ID")
    void shouldFindUserById() {
        // Given
        User user = User.builder()
                .email("findbyid@example.com")
                .passwordHash("$2a$12$hashedPassword")
                .firstName("FindById")
                .lastName("User")
                .emailVerified(true)
                .enabled(true)
                .mfaEnabled(false)
                .roles(Set.of())
                .build();
        
        User savedUser = entityManager.persist(user);
        entityManager.flush();
        UUID userId = savedUser.getId();

        // When
        Optional<User> found = userRepository.findById(userId);

        // Then
        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(userId);
    }

    @Test
    @DisplayName("Should save and update user")
    void shouldSaveAndUpdateUser() {
        // Given
        User user = User.builder()
                .email("update@example.com")
                .passwordHash("$2a$12$hashedPassword")
                .firstName("Original")
                .lastName("Name")
                .emailVerified(false)
                .enabled(true)
                .mfaEnabled(false)
                .roles(Set.of())
                .build();
        
        User savedUser = userRepository.save(user);
        
        // When
        savedUser.setFirstName("Updated");
        savedUser.setEmailVerified(true);
        User updatedUser = userRepository.save(savedUser);

        // Then
        assertThat(updatedUser.getFirstName()).isEqualTo("Updated");
        assertThat(updatedUser.isEmailVerified()).isTrue();
    }

    @Test
    @DisplayName("Should delete user")
    void shouldDeleteUser() {
        // Given
        User user = User.builder()
                .email("delete@example.com")
                .passwordHash("$2a$12$hashedPassword")
                .firstName("Delete")
                .lastName("User")
                .emailVerified(true)
                .enabled(true)
                .mfaEnabled(false)
                .roles(Set.of())
                .build();
        
        User savedUser = entityManager.persist(user);
        entityManager.flush();
        UUID userId = savedUser.getId();

        // When
        userRepository.deleteById(userId);
        entityManager.flush();

        // Then
        assertThat(userRepository.findById(userId)).isEmpty();
    }

    @Test
    @DisplayName("Should handle account lock status")
    void shouldHandleAccountLockStatus() {
        // Given
        Instant lockUntil = Instant.now().plusSeconds(3600);
        User user = User.builder()
                .email("locked@example.com")
                .passwordHash("$2a$12$hashedPassword")
                .firstName("Locked")
                .lastName("User")
                .emailVerified(true)
                .enabled(true)
                .mfaEnabled(false)
                .accountLocked(true)
                .lockedUntil(lockUntil)
                .roles(Set.of())
                .build();
        
        entityManager.persist(user);
        entityManager.flush();

        // When
        Optional<User> found = userRepository.findByEmail("locked@example.com");

        // Then
        assertThat(found).isPresent();
        assertThat(found.get().isAccountLocked()).isTrue();
        assertThat(found.get().getLockedUntil()).isNotNull();
    }

    @Test
    @DisplayName("Should handle MFA enabled status")
    void shouldHandleMfaEnabledStatus() {
        // Given
        User user = User.builder()
                .email("mfa@example.com")
                .passwordHash("$2a$12$hashedPassword")
                .firstName("MFA")
                .lastName("User")
                .emailVerified(true)
                .enabled(true)
                .mfaEnabled(true)
                .roles(Set.of())
                .build();
        
        entityManager.persist(user);
        entityManager.flush();

        // When
        Optional<User> found = userRepository.findByEmail("mfa@example.com");

        // Then
        assertThat(found).isPresent();
        assertThat(found.get().isMfaEnabled()).isTrue();
    }
}
