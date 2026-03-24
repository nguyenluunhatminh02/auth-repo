import apiClient from './client';
import type { MfaSetupResponse, MfaSetupConfirmRequest } from '../types/device.types';
import type { ApiResponse } from '../types/api.types';

export const mfaApi = {
  setup: async (): Promise<ApiResponse<MfaSetupResponse>> => {
    const response = await apiClient.post<ApiResponse<MfaSetupResponse>>('/mfa/setup');
    return response.data;
  },

  confirmSetup: async (data: MfaSetupConfirmRequest): Promise<ApiResponse> => {
    const response = await apiClient.post<ApiResponse>('/mfa/setup/confirm', data);
    return response.data;
  },

  disable: async (): Promise<ApiResponse> => {
    const response = await apiClient.delete<ApiResponse>('/mfa/disable');
    return response.data;
  },

  getStatus: async (): Promise<ApiResponse<boolean>> => {
    const response = await apiClient.get<ApiResponse<boolean>>('/mfa/status');
    return response.data;
  },
};
