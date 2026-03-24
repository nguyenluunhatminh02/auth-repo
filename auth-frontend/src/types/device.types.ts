export interface DeviceResponse {
  id: string;
  deviceId: string;
  deviceName: string;
  deviceType: string;
  browser: string | null;
  browserVersion: string | null;
  operatingSystem: string | null;
  osVersion: string | null;
  ipAddress: string | null;
  location: string | null;
  trusted: boolean;
  currentDevice: boolean;
  lastActiveAt: string;
  createdAt: string;
}

export interface MfaSetupResponse {
  secret: string;
  qrCodeUrl: string;
  backupCodes: string[];
}

export interface MfaSetupConfirmRequest {
  totpCode: string;
  secret: string;
}
