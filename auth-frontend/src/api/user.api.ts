import apiClient from './client';
import type { UserResponse } from '../types/user.types';

export const userApi = {
  getMe: async (): Promise<UserResponse> => {
    const response = await apiClient.get<UserResponse>('/users/me');
    return response.data;
  },
};
