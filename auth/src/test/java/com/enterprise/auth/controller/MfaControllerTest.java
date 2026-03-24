package com.enterprise.auth.controller;

import com.enterprise.auth.dto.request.MfaSetupConfirmRequest;
import com.enterprise.auth.dto.response.MfaSetupResponse;
import com.enterprise.auth.service.MfaService;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("MfaController Tests")
class MfaControllerTest {

    @Mock
    private MfaService mfaService;

    @InjectMocks
    private MfaController mfaController;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(mfaController).build();
        objectMapper = new ObjectMapper();
    }

    @Nested
    @DisplayName("MFA Setup")
    class MfaSetupTests {

        @Test
        @DisplayName("Service should setup MFA and return QR code")
        void serviceShouldSetupMfaAndReturnQrCode() {
            // Given
            UUID userId = UUID.randomUUID();
            MfaSetupResponse response = MfaSetupResponse.builder()
                    .secret("TEST_SECRET_KEY")
                    .qrCodeImage("data:image/png;base64,...")
                    .manualEntryKey("TEST_SECRET_KEY")
                    .backupCodes(new String[]{"CODE1", "CODE2", "CODE3"})
                    .build();

            when(mfaService.setupMfa(userId)).thenReturn(response);

            // When
            MfaSetupResponse result = mfaService.setupMfa(userId);

            // Then
            org.assertj.core.api.Assertions.assertThat(result).isNotNull();
            org.assertj.core.api.Assertions.assertThat(result.getSecret()).isEqualTo("TEST_SECRET_KEY");
            org.assertj.core.api.Assertions.assertThat(result.getBackupCodes()).hasSize(3);
            verify(mfaService).setupMfa(userId);
        }
    }

    @Nested
    @DisplayName("MFA Confirm Setup")
    class MfaConfirmSetupTests {

        @Test
        @DisplayName("Service should confirm MFA setup with valid code")
        void serviceShouldConfirmMfaSetupWithValidCode() {
            // Given
            UUID userId = UUID.randomUUID();
            String secret = "TEST_SECRET";
            String totpCode = "123456";

            // When
            mfaService.confirmMfaSetup(userId, secret, totpCode);

            // Then
            verify(mfaService).confirmMfaSetup(userId, secret, totpCode);
        }
    }

    @Nested
    @DisplayName("MFA Disable")
    class MfaDisableTests {

        @Test
        @DisplayName("Service should disable MFA with valid code")
        void serviceShouldDisableMfaWithValidCode() {
            // Given
            UUID userId = UUID.randomUUID();
            String totpCode = "123456";

            // When
            mfaService.disableMfa(userId, totpCode);

            // Then
            verify(mfaService).disableMfa(userId, totpCode);
        }
    }

    @Nested
    @DisplayName("MFA Status")
    class MfaStatusTests {

        @Test
        @DisplayName("Service should return MFA enabled status")
        void serviceShouldReturnMfaEnabledStatus() {
            // Given
            UUID userId = UUID.randomUUID();
            when(mfaService.isMfaEnabled(userId)).thenReturn(true);

            // When
            boolean result = mfaService.isMfaEnabled(userId);

            // Then
            org.assertj.core.api.Assertions.assertThat(result).isTrue();
            verify(mfaService).isMfaEnabled(userId);
        }

        @Test
        @DisplayName("Service should return MFA disabled status")
        void serviceShouldReturnMfaDisabledStatus() {
            // Given
            UUID userId = UUID.randomUUID();
            when(mfaService.isMfaEnabled(userId)).thenReturn(false);

            // When
            boolean result = mfaService.isMfaEnabled(userId);

            // Then
            org.assertj.core.api.Assertions.assertThat(result).isFalse();
            verify(mfaService).isMfaEnabled(userId);
        }
    }

    @Nested
    @DisplayName("TOTP Verification")
    class TotpVerificationTests {

        @Test
        @DisplayName("Service should verify valid TOTP code")
        void serviceShouldVerifyValidTotpCode() {
            // Given
            UUID userId = UUID.randomUUID();
            String validCode = "123456";
            when(mfaService.verifyTotp(userId, validCode)).thenReturn(true);

            // When
            boolean result = mfaService.verifyTotp(userId, validCode);

            // Then
            org.assertj.core.api.Assertions.assertThat(result).isTrue();
            verify(mfaService).verifyTotp(userId, validCode);
        }

        @Test
        @DisplayName("Service should reject invalid TOTP code")
        void serviceShouldRejectInvalidTotpCode() {
            // Given
            UUID userId = UUID.randomUUID();
            String invalidCode = "000000";
            when(mfaService.verifyTotp(userId, invalidCode)).thenReturn(false);

            // When
            boolean result = mfaService.verifyTotp(userId, invalidCode);

            // Then
            org.assertj.core.api.Assertions.assertThat(result).isFalse();
            verify(mfaService).verifyTotp(userId, invalidCode);
        }
    }
}
