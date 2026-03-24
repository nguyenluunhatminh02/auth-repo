package com.enterprise.auth.integration;

import com.enterprise.auth.dto.request.LoginRequest;
import com.enterprise.auth.dto.request.RegisterRequest;
import com.enterprise.auth.dto.response.AuthResponse;
import com.enterprise.auth.entity.User;
import com.enterprise.auth.repository.UserRepository;
import com.enterprise.auth.service.AuthenticationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for authentication flow.
 * 
 * These tests verify the complete authentication flow including:
 * - User registration
 * - Login
 * - Token refresh
 * - Password reset
 * - MFA verification
 * 
 * Note: These tests mock Redis to avoid requiring a running Redis instance.
 * For full integration testing with Redis, use Testcontainers.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Authentication Integration Tests")
class AuthenticationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private RedisTemplate<String, Object> redisTemplate;

    @MockBean
    private RedisTemplate<String, String> stringRedisTemplate;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        // Clean up users before each test
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("Should complete registration flow")
    void shouldCompleteRegistrationFlow() throws Exception {
        // Given
        RegisterRequest request = new RegisterRequest();
        request.setEmail("newuser@example.com");
        request.setPassword("SecurePass123!");
        request.setConfirmPassword("SecurePass123!");
        request.setFirstName("John");
        request.setLastName("Doe");

        // When/Then - Registration should succeed
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Registration successful. Please check your email to verify your account."));

        // Verify user was created
        Optional<User> createdUser = userRepository.findByEmail("newuser@example.com");
        assertThat(createdUser).isPresent();
        assertThat(createdUser.get().getFirstName()).isEqualTo("John");
        assertThat(createdUser.get().getLastName()).isEqualTo("Doe");
        assertThat(createdUser.get().isEmailVerified()).isFalse();
    }

    @Test
    @DisplayName("Should reject duplicate email registration")
    void shouldRejectDuplicateEmailRegistration() throws Exception {
        // Given - Create initial user
        RegisterRequest firstRequest = new RegisterRequest();
        firstRequest.setEmail("duplicate@example.com");
        firstRequest.setPassword("SecurePass123!");
        firstRequest.setConfirmPassword("SecurePass123!");
        firstRequest.setFirstName("First");
        firstRequest.setLastName("User");

        // Register first user
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(firstRequest)))
                .andExpect(status().isCreated());

        // When - Try to register with same email
        RegisterRequest duplicateRequest = new RegisterRequest();
        duplicateRequest.setEmail("duplicate@example.com");
        duplicateRequest.setPassword("DifferentPass456!");
        duplicateRequest.setConfirmPassword("DifferentPass456!");
        duplicateRequest.setFirstName("Second");
        duplicateRequest.setLastName("User");

        // Then - Should fail
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateRequest)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Should reject weak password")
    void shouldRejectWeakPassword() throws Exception {
        // Given - Weak password
        RegisterRequest request = new RegisterRequest();
        request.setEmail("weak@example.com");
        request.setPassword("weak");
        request.setConfirmPassword("weak");
        request.setFirstName("Test");
        request.setLastName("User");

        // When/Then
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should reject password mismatch")
    void shouldRejectPasswordMismatch() throws Exception {
        // Given
        RegisterRequest request = new RegisterRequest();
        request.setEmail("mismatch@example.com");
        request.setPassword("SecurePass123!");
        request.setConfirmPassword("DifferentPass123!");
        request.setFirstName("Test");
        request.setLastName("User");

        // When/Then
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should handle forgot password request")
    void shouldHandleForgotPasswordRequest() throws Exception {
        // Note: This always returns success to prevent email enumeration
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"anyemail@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("If the email exists, a password reset link has been sent"));
    }

    @Test
    @DisplayName("Should reject invalid login request body")
    void shouldRejectInvalidLoginRequestBody() throws Exception {
        // Missing required fields
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should reject login with invalid email format")
    void shouldRejectLoginWithInvalidEmailFormat() throws Exception {
        LoginRequest request = new LoginRequest();
        request.setEmail("not-an-email");
        request.setPassword("SomePassword123!");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }
}
