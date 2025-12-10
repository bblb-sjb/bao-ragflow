import type { ApiResponse, AuthPayload, UserInfo } from '../types';
import { apiClient } from './client';

export interface AuthResponseData {
  token: string;
  user: UserInfo;
}

export const login = async (payload: AuthPayload) => {
  const { data } = await apiClient.post<ApiResponse<AuthResponseData>>('/api/v1/users/login', payload);
  return data.data;
};

export const register = async (payload: AuthPayload) => {
  const { data } = await apiClient.post<ApiResponse<AuthResponseData>>('/api/v1/users/register', payload);
  return data.data;
};

