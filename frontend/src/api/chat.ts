import type { ApiResponse } from '../types';
import { apiClient } from './client';

export const sendChatMessage = async (message: string) => {
  const { data } = await apiClient.post<ApiResponse<{ response: string }>>('/api/v1/chat/message', { message });
  return data.data;
};

