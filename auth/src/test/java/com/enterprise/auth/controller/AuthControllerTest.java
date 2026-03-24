package com.enterprise.auth.controller;

import com.enterprise.auth.dto.request.*;
import com.enterprise.auth.dto.response.AuthResponse;
import com.enterprise.auth.security.JwtTokenProvider;
import com.enterprise.auth.security.UserPrincipal;
import com.enterprise.auth.service.AuthenticationService;
import com.enterprise.auth.service.PasswordService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthController Tests")
class AuthControllerTest {

    @Mock
    private AuthenticationService authenticationService;

    @Mock
    private PasswordService passwordService;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @InjectMocks
    private AuthController authController;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(authController).build();
        objectMapper = new ObjectMapper();
    }

    @Nested
    @DisplayName("Login Endpoint")
    class LoginTests {

        @Test
        @DisplayName("Should login successfully")
        void shouldLoginSuccessfully() throws Exception {
            // Given
            LoginRequest request = new LoginRequest();
            request.setEmail("test@example.com");
            request.setPassword("Password123!");

            AuthResponse response = AuthResponse.builder()
                    .accessToken("access-token")
                    .refreshToken("refresh-token")
                    .tokenType("Bearer")
                    .expiresIn(900L)
                    .build();

            when(authenticationService.login(any(LoginRequest.class), any())).thenReturn(response);

            // When/Then
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").value("access-token"))
                    .andExpect(jsonPath("$.refreshToken").value("refresh-token"))
                    .andExpect(jsonPath("$.tokenType").value("Bearer"));
        }
    }

    @Nested
    @DisplayName("Register Endpoint")
    class RegisterTests {

        @Test
        @DisplayName("Should register successfully")
        void shouldRegisterSuccessfully() throws Exception {
            // Given
            RegisterRequest request = new RegisterRequest();
            request.setEmail("newuser@example.com");
            request.setPassword("SecurePass123!");
            request.setConfirmPassword("SecurePass123!");
            request.setFirstName("John");
            request.setLastName("Doe");

            AuthResponse response = AuthResponse.builder()
                    .accessToken("access-token")
                    .refreshToken("refresh-token")
                    .tokenType("Bearer")
                    .expiresIn(900L)
                    .build();

            when(authenticationService.register(any(RegisterRequest.class))).thenReturn(response);

            // When/Then
            mockMvc.perform(post("/api/v1/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.accessToken").value("access-token"));
        }
    }

    @Nested
    @DisplayName("Refresh Token Endpoint")
    class RefreshTokenTests {

        @Test
        @DisplayName("Should refresh token successfully")
        void shouldRefreshTokenSuccessfully() throws Exception {
            // Given
            RefreshTokenRequest request = new RefreshTokenRequest();
            request.setRefreshToken("valid-refresh-token");

            AuthResponse response = AuthResponse.builder()
                    .accessToken("new-access-token")
                    .refreshToken("new-refresh-token")
                    .tokenType("Bearer")
                    .expiresIn(900L)
                    .build();

            when(authenticationService.refreshToken(any(RefreshTokenRequest.class))).thenReturn(response);

            // When/Then
            mockMvc.perform(post("/api/v1/auth/refresh-token")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").value("new-access-token"))
                    .andExpect(jsonPath("$.refreshToken").value("new-refresh-token"));
        }
    }

    @Nested
    @DisplayName("MFA Verify Endpoint")
    class MfaVerifyTests {

        @Test
        @DisplayName("Should verify MFA successfully")
        void shouldVerifyMfaSuccessfully() throws Exception {
            // Given
            MfaVerifyRequest request = new MfaVerifyRequest();
            request.setMfaToken("mfa-token");
            request.setTotpCode("123456");

            AuthResponse response = AuthResponse.builder()
                    .accessToken("access-token")
                    .refreshToken("refresh-token")
                    .tokenType("Bearer")
                    .expiresIn(900L)
                    .build();

            when(authenticationService.verifyMfa(any(MfaVerifyRequest.class), any())).thenReturn(response);

            // When/Then
            mockMvc.perform(post("/api/v1/auth/verify-mfa")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").value("access-token"));
        }
    }

    @Nested
    @DisplayName("Logout Endpoint")
    class LogoutTests {

        @Test
        @DisplayName("Should logout successfully")
        void shouldLogoutSuccessfully() throws Exception {
            // Given
            String accessToken = "valid-access-token";
            when(jwtTokenProvider.getDeviceIdFromToken(accessToken)).thenReturn("device-123");

            // When/Then
            mockMvc.perform(post("/api/v1/auth/logout")
                            .header("Authorization", "Bearer " + accessToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.message").value("Logged out successfully"));

            verify(authenticationService).logout(accessToken, "device-123");
        }

        @Test
        @DisplayName("Should logout with custom device ID")
        void shouldLogoutWithCustomDeviceId() throws Exception {
            // Given
            String accessToken = "valid-access-token";
            String deviceId = "custom-device-id";

            // When/Then
            mockMvc.perform(post("/api/v1/auth/logout")
                            .header("Authorization", "Bearer " + accessToken)
                            .header("X-Device-Id", deviceId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            verify(authenticationService).logout(accessToken, deviceId);
        }
    }

    @Nested
    @DisplayName("Email Verification Endpoint")
    class EmailVerificationTests {

        @Test
        @DisplayName("Should verify email successfully")
        void shouldVerifyEmailSuccessfully() throws Exception {
            // Given
            String token = "verification-token";

            // When/Then
            mockMvc.perform(get("/api/v1/auth/verify-email")
                            .param("token", token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.message").value("Email verified successfully"));

            verify(authenticationService).verifyEmail(token);
        }
    }

    @Nested
    @DisplayName("Forgot Password Endpoint")
    class ForgotPasswordTests {

        @Test
        @DisplayName("Should request password reset successfully")
        void shouldRequestPasswordResetSuccessfully() throws Exception {
            // Given
            ForgotPasswordRequest request = new ForgotPasswordRequest();
            request.setEmail("user@example.com");

            // When/Then
            mockMvc.perform(post("/api/v1/auth/forgot-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.message").value("If the email exists, a password reset link has been sent"));

            verify(passwordService).forgotPassword(any(ForgotPasswordRequest.class));
        }
    }

    @Nested
    @DisplayName("Reset Password Endpoint")
    class ResetPasswordTests {

        @Test
        @DisplayName("Should reset password successfully")
        void shouldResetPasswordSuccessfully() throws Exception {
            // Given
            ResetPasswordRequest request = new ResetPasswordRequest();
            request.setToken("reset-token");
            request.setNewPassword("NewSecurePass123!");
            request.setConfirmPassword("NewSecurePass123!");

            // When/Then
            mockMvc.perform(post("/api/v1/auth/reset-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.message").value("Password reset successfully"));

            verify(passwordService).resetPassword(any(ResetPasswordRequest.class));
        }
    }
}
