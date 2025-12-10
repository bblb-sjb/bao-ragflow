import axios, { AxiosHeaders } from 'axios';
import { getAuthToken } from '../utils/token';

const inferApiBaseUrl = () => {
  if (import.meta.env.VITE_API_BASE_URL) {
    return import.meta.env.VITE_API_BASE_URL;
  }

  if (import.meta.env.DEV) {
    return 'http://localhost:8081';
  }

  if (typeof window !== 'undefined' && window.location.origin) {
    return window.location.origin;
  }

  return 'http://localhost:8081';
};

export const API_BASE_URL = inferApiBaseUrl();

export const apiClient = axios.create({
  baseURL: API_BASE_URL.replace(/\/+$/, ''),
  timeout: 20000
});

apiClient.interceptors.request.use((config) => {
  const token = getAuthToken();
  if (token) {
    const headers =
      config.headers instanceof AxiosHeaders
        ? config.headers
        : AxiosHeaders.from(config.headers ?? {});
    headers.set('Authorization', `Bearer ${token}`);
    config.headers = headers;
  }
  return config;
});

export const resolveWebSocketUrl = () => {
  const normalized = API_BASE_URL.replace(/\/+$/, '');
  if (normalized.startsWith('http')) {
    return normalized.replace(/^http/, 'ws');
  }
  return `ws://${normalized.replace(/^\/+/, '')}`;
};

