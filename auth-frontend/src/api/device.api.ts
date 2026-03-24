import apiClient from './client';
import type { DeviceResponse } from '../types/device.types';
import type { ApiResponse } from '../types/api.types';

export const deviceApi = {
  getDevices: async (): Promise<ApiResponse<DeviceResponse[]>> => {
    const response = await apiClient.get<ApiResponse<DeviceResponse[]>>('/devices');
    return response.data;
  },

  revokeDevice: async (deviceId: string): Promise<ApiResponse> => {
    const response = await apiClient.delete<ApiResponse>(`/devices/${deviceId}`);
    return response.data;
  },

  revokeOtherDevices: async (): Promise<ApiResponse> => {
    const response = await apiClient.delete<ApiResponse>('/devices/others');
    return response.data;
  },

  trustDevice: async (deviceId: string): Promise<ApiResponse> => {
    const response = await apiClient.post<ApiResponse>(`/devices/${deviceId}/trust`);
    return response.data;
  },
};
