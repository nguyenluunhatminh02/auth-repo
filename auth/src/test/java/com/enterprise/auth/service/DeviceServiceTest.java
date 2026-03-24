package com.enterprise.auth.service;

import com.enterprise.auth.config.properties.SecurityProperties;
import com.enterprise.auth.entity.UserDevice;
import com.enterprise.auth.exception.DeviceLimitExceededException;
import com.enterprise.auth.repository.UserDeviceRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ua_parser.Parser;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("DeviceService Tests")
class DeviceServiceTest {

    @Mock
    private UserDeviceRepository userDeviceRepository;

    @Mock
    private TokenService tokenService;

    @Mock
    private HttpServletRequest httpServletRequest;

    private SecurityProperties securityProperties;

    private Parser uaParser;

    private DeviceService deviceService;

    @BeforeEach
    void setUp() {
        securityProperties = new SecurityProperties();
        securityProperties.getDevice().setMaxDevices(3);

        uaParser = new Parser();

        deviceService = new DeviceService(
                userDeviceRepository,
                tokenService,
                securityProperties,
                uaParser
        );
    }

    @Nested
    @DisplayName("Register Device")
    class RegisterDeviceTests {

        @Test
        @DisplayName("Should register new device successfully")
        void shouldRegisterNewDeviceSuccessfully() {
            // Given
            UUID userId = UUID.randomUUID();
            String deviceId = "test-device-id";
            String deviceName = "Test Device";
            String deviceType = "DESKTOP";

            when(httpServletRequest.getHeader("User-Agent")).thenReturn(
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/120.0.0.0"
            );
            when(httpServletRequest.getHeader("X-Forwarded-For")).thenReturn(null);
            when(httpServletRequest.getRemoteAddr()).thenReturn("192.168.1.1");
            when(userDeviceRepository.countActiveDevices(userId)).thenReturn(0L);
            when(userDeviceRepository.findByUserIdAndDeviceId(userId, deviceId))
                    .thenReturn(Optional.empty());
            when(userDeviceRepository.save(any(UserDevice.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // When
            UserDevice result = deviceService.registerDevice(userId, deviceId, deviceName, deviceType, httpServletRequest);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.getDeviceId()).isEqualTo(deviceId);
            assertThat(result.getDeviceName()).isEqualTo(deviceName);
            assertThat(result.getDeviceType()).isEqualTo(deviceType);
            assertThat(result.isActive()).isTrue();
            assertThat(result.isTrusted()).isFalse();
            verify(userDeviceRepository).save(any(UserDevice.class));
        }

        @Test
        @DisplayName("Should generate device ID when not provided")
        void shouldGenerateDeviceIdWhenNotProvided() {
            // Given
            UUID userId = UUID.randomUUID();

            when(httpServletRequest.getHeader("User-Agent")).thenReturn("Test Agent");
            when(httpServletRequest.getRemoteAddr()).thenReturn("127.0.0.1");
            when(userDeviceRepository.countActiveDevices(userId)).thenReturn(0L);
            when(userDeviceRepository.findByUserIdAndDeviceId(eq(userId), any()))
                    .thenReturn(Optional.empty());
            when(userDeviceRepository.save(any(UserDevice.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // When
            UserDevice result = deviceService.registerDevice(userId, null, "Test", "MOBILE", httpServletRequest);

            // Then
            assertThat(result.getDeviceId()).isNotNull().isNotEmpty();
        }

        @Test
        @DisplayName("Should update existing device")
        void shouldUpdateExistingDevice() {
            // Given
            UUID userId = UUID.randomUUID();
            String deviceId = "existing-device";

            UserDevice existingDevice = UserDevice.builder()
                    .id(UUID.randomUUID())
                    .userId(userId)
                    .deviceId(deviceId)
                    .deviceName("Old Name")
                    .active(true)
                    .build();

            when(httpServletRequest.getHeader("User-Agent")).thenReturn("Mozilla/5.0");
            when(httpServletRequest.getRemoteAddr()).thenReturn("10.0.0.1");
            when(userDeviceRepository.countActiveDevices(userId)).thenReturn(1L);
            when(userDeviceRepository.findByUserIdAndDeviceId(userId, deviceId))
                    .thenReturn(Optional.of(existingDevice));
            when(userDeviceRepository.save(any(UserDevice.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // When
            UserDevice result = deviceService.registerDevice(userId, deviceId, "New Name", "DESKTOP", httpServletRequest);

            // Then
            assertThat(result.getDeviceName()).isEqualTo("New Name");
            assertThat(result.isActive()).isTrue();
        }

        @Test
        @DisplayName("Should throw exception when device limit exceeded")
        void shouldThrowExceptionWhenDeviceLimitExceeded() {
            // Given
            UUID userId = UUID.randomUUID();
            String newDeviceId = "new-device";

            when(userDeviceRepository.countActiveDevices(userId)).thenReturn(3L);
            when(userDeviceRepository.findByUserIdAndDeviceId(userId, newDeviceId))
                    .thenReturn(Optional.empty());

            // When/Then
            assertThatThrownBy(() -> deviceService.registerDevice(
                    userId, newDeviceId, "New Device", "MOBILE", httpServletRequest))
                    .isInstanceOf(DeviceLimitExceededException.class);
        }
    }

    @Nested
    @DisplayName("Get Active Devices")
    class GetActiveDevicesTests {

        @Test
        @DisplayName("Should return active devices")
        void shouldReturnActiveDevices() {
            // Given
            UUID userId = UUID.randomUUID();
            List<UserDevice> devices = List.of(
                    UserDevice.builder().deviceId("device-1").active(true).build(),
                    UserDevice.builder().deviceId("device-2").active(true).build()
            );

            when(userDeviceRepository.findByUserIdAndActive(userId, true)).thenReturn(devices);

            // When
            List<UserDevice> result = deviceService.getActiveDevices(userId);

            // Then
            assertThat(result).hasSize(2);
        }

        @Test
        @DisplayName("Should return empty list when no active devices")
        void shouldReturnEmptyListWhenNoActiveDevices() {
            // Given
            UUID userId = UUID.randomUUID();
            when(userDeviceRepository.findByUserIdAndActive(userId, true)).thenReturn(List.of());

            // When
            List<UserDevice> result = deviceService.getActiveDevices(userId);

            // Then
            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("Deactivate Devices")
    class DeactivateDevicesTests {

        @Test
        @DisplayName("Should deactivate specific device")
        void shouldDeactivateSpecificDevice() {
            // Given
            UUID userId = UUID.randomUUID();
            String deviceId = "device-to-deactivate";

            // When
            deviceService.deactivateDevice(userId, deviceId);

            // Then
            verify(tokenService).revokeDeviceSession(userId, deviceId);
        }

        @Test
        @DisplayName("Should deactivate all devices")
        void shouldDeactivateAllDevices() {
            // Given
            UUID userId = UUID.randomUUID();

            // When
            deviceService.deactivateAllDevices(userId);

            // Then
            verify(tokenService).revokeAllSessions(userId);
        }

        @Test
        @DisplayName("Should deactivate other devices except current")
        void shouldDeactivateOtherDevicesExceptCurrent() {
            // Given
            UUID userId = UUID.randomUUID();
            String currentDeviceId = "current-device";

            // When
            deviceService.deactivateOtherDevices(userId, currentDeviceId);

            // Then
            verify(tokenService).revokeOtherSessions(userId, currentDeviceId);
        }
    }

    @Nested
    @DisplayName("Trust Device")
    class TrustDeviceTests {

        @Test
        @DisplayName("Should trust device")
        void shouldTrustDevice() {
            // Given
            UUID userId = UUID.randomUUID();
            String deviceId = "device-to-trust";

            UserDevice device = UserDevice.builder()
                    .id(UUID.randomUUID())
                    .userId(userId)
                    .deviceId(deviceId)
                    .trusted(false)
                    .build();

            when(userDeviceRepository.findByUserIdAndDeviceId(userId, deviceId))
                    .thenReturn(Optional.of(device));

            // When
            deviceService.trustDevice(userId, deviceId);

            // Then
            verify(userDeviceRepository).save(any(UserDevice.class));
        }

        @Test
        @DisplayName("Should return true when device is trusted")
        void shouldReturnTrueWhenDeviceTrusted() {
            // Given
            UUID userId = UUID.randomUUID();
            String deviceId = "trusted-device";

            UserDevice device = UserDevice.builder()
                    .id(UUID.randomUUID())
                    .userId(userId)
                    .deviceId(deviceId)
                    .trusted(true)
                    .build();

            when(userDeviceRepository.findByUserIdAndDeviceId(userId, deviceId))
                    .thenReturn(Optional.of(device));

            // When
            boolean result = deviceService.isDeviceTrusted(userId, deviceId);

            // Then
            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Should return false when device is not trusted")
        void shouldReturnFalseWhenDeviceNotTrusted() {
            // Given
            UUID userId = UUID.randomUUID();
            String deviceId = "untrusted-device";

            UserDevice device = UserDevice.builder()
                    .id(UUID.randomUUID())
                    .userId(userId)
                    .deviceId(deviceId)
                    .trusted(false)
                    .build();

            when(userDeviceRepository.findByUserIdAndDeviceId(userId, deviceId))
                    .thenReturn(Optional.of(device));

            // When
            boolean result = deviceService.isDeviceTrusted(userId, deviceId);

            // Then
            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("Should return false when device not found")
        void shouldReturnFalseWhenDeviceNotFound() {
            // Given
            UUID userId = UUID.randomUUID();
            String deviceId = "non-existent-device";

            when(userDeviceRepository.findByUserIdAndDeviceId(userId, deviceId))
                    .thenReturn(Optional.empty());

            // When
            boolean result = deviceService.isDeviceTrusted(userId, deviceId);

            // Then
            assertThat(result).isFalse();
        }
    }
}
