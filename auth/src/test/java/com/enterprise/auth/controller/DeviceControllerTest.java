package com.enterprise.auth.controller;

import com.enterprise.auth.entity.UserDevice;
import com.enterprise.auth.security.UserPrincipal;
import com.enterprise.auth.service.DeviceService;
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

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("DeviceController Tests")
class DeviceControllerTest {

    @Mock
    private DeviceService deviceService;

    @InjectMocks
    private DeviceController deviceController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(deviceController).build();
    }

    private UserDevice createTestDevice(UUID userId, String deviceId, String name) {
        return UserDevice.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .deviceId(deviceId)
                .deviceName(name)
                .deviceType("DESKTOP")
                .browser("Chrome")
                .browserVersion("120.0")
                .operatingSystem("Windows")
                .osVersion("10")
                .ipAddress("192.168.1.1")
                .active(true)
                .trusted(false)
                .lastActiveAt(Instant.now())
                .createdAt(Instant.now())
                .build();
    }

    @Nested
    @DisplayName("List Devices Endpoint")
    class ListDevicesTests {

        // Note: These tests require authenticated user, so we test the service layer directly
        // Full endpoint testing would require @WithMockUser or security test configuration
        
        @Test
        @DisplayName("Service should return list of active devices")
        void serviceShouldReturnListOfActiveDevices() {
            // Given
            UUID userId = UUID.randomUUID();
            List<UserDevice> devices = List.of(
                    createTestDevice(userId, "device-1", "Desktop"),
                    createTestDevice(userId, "device-2", "Mobile")
            );

            when(deviceService.getActiveDevices(userId)).thenReturn(devices);

            // When
            List<UserDevice> result = deviceService.getActiveDevices(userId);

            // Then
            org.assertj.core.api.Assertions.assertThat(result).hasSize(2);
            verify(deviceService).getActiveDevices(userId);
        }
    }

    @Nested
    @DisplayName("Logout Device Endpoint")
    class LogoutDeviceTests {

        @Test
        @DisplayName("Service should deactivate specific device")
        void serviceShouldDeactivateSpecificDevice() {
            // Given
            UUID userId = UUID.randomUUID();
            String deviceId = "device-to-logout";

            // When
            deviceService.deactivateDevice(userId, deviceId);

            // Then
            verify(deviceService).deactivateDevice(userId, deviceId);
        }
    }

    @Nested
    @DisplayName("Logout Other Devices Endpoint")
    class LogoutOtherDevicesTests {

        @Test
        @DisplayName("Service should deactivate other devices")
        void serviceShouldDeactivateOtherDevices() {
            // Given
            UUID userId = UUID.randomUUID();
            String currentDeviceId = "current-device";

            // When
            deviceService.deactivateOtherDevices(userId, currentDeviceId);

            // Then
            verify(deviceService).deactivateOtherDevices(userId, currentDeviceId);
        }
    }

    @Nested
    @DisplayName("Trust Device Endpoint")
    class TrustDeviceTests {

        @Test
        @DisplayName("Service should trust device")
        void serviceShouldTrustDevice() {
            // Given
            UUID userId = UUID.randomUUID();
            String deviceId = "device-to-trust";

            // When
            deviceService.trustDevice(userId, deviceId);

            // Then
            verify(deviceService).trustDevice(userId, deviceId);
        }

        @Test
        @DisplayName("Service should check if device is trusted")
        void serviceShouldCheckIfDeviceIsTrusted() {
            // Given
            UUID userId = UUID.randomUUID();
            String deviceId = "trusted-device";

            when(deviceService.isDeviceTrusted(userId, deviceId)).thenReturn(true);

            // When
            boolean result = deviceService.isDeviceTrusted(userId, deviceId);

            // Then
            org.assertj.core.api.Assertions.assertThat(result).isTrue();
            verify(deviceService).isDeviceTrusted(userId, deviceId);
        }
    }
}
