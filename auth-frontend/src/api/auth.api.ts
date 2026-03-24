import apiClient from './client';
import type {
  AuthResponse,
  LoginRequest,
  RegisterRequest,
  MfaVerifyRequest,
  RefreshTokenRequest,
  ForgotPasswordRequest,
  ResetPasswordRequest,
  ChangePasswordRequest,
  LogoutRequest,
} from '../types/auth.types';
import type { ApiResponse } from '../types/api.types';

export const authApi = {
  login: async (data: LoginRequest): Promise<AuthResponse> => {
    const response = await apiClient.post<AuthResponse>('/auth/login', data);
    return response.data;
  },

  register: async (data: RegisterRequest): Promise<ApiResponse> => {
    const response = await apiClient.post<ApiResponse>('/auth/register', data);
    return response.data;
  },

  verifyMfa: async (data: MfaVerifyRequest): Promise<AuthResponse> => {
    const response = await apiClient.post<AuthResponse>('/auth/verify-mfa', data);
    return response.data;
  },

  refreshToken: async (data: RefreshTokenRequest): Promise<AuthResponse> => {
    const response = await apiClient.post<AuthResponse>('/auth/refresh-token', data);
    return response.data;
  },

  logout: async (data: LogoutRequest): Promise<ApiResponse> => {
    const response = await apiClient.post<ApiResponse>('/auth/logout', data);
    return response.data;
  },

  logoutAll: async (): Promise<ApiResponse> => {
    const response = await apiClient.post<ApiResponse>('/auth/logout-all');
    return response.data;
  },

  verifyEmail: async (token: string): Promise<ApiResponse> => {
    const response = await apiClient.get<ApiResponse>(`/auth/verify-email?token=${token}`);
    return response.data;
  },

  forgotPassword: async (data: ForgotPasswordRequest): Promise<ApiResponse> => {
    const response = await apiClient.post<ApiResponse>('/auth/forgot-password', data);
    return response.data;
  },

  resetPassword: async (data: ResetPasswordRequest): Promise<ApiResponse> => {
    const response = await apiClient.post<ApiResponse>('/auth/reset-password', data);
    return response.data;
  },

  changePassword: async (data: ChangePasswordRequest): Promise<ApiResponse> => {
    const response = await apiClient.post<ApiResponse>('/auth/change-password', data);
    return response.data;
  },
};
