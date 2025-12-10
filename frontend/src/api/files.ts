import type { ApiResponse, ChunkItem, FileItem } from '../types';
import { apiClient } from './client';

export interface UploadResponseData {
  fileMd5: string;
  fileName: string;
  fileSize: number;
}

export const uploadFile = async (payload: { file: File; orgTag?: string; isPublic?: boolean }) => {
  const formData = new FormData();
  formData.append('file', payload.file);
  if (payload.orgTag) {
    formData.append('orgTag', payload.orgTag);
  }
  formData.append('isPublic', String(!!payload.isPublic));

  const { data } = await apiClient.post<ApiResponse<UploadResponseData>>('/api/v1/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  });
  return data.data;
};

export const fetchFileInfo = async (fileMd5: string) => {
  const { data } = await apiClient.get<ApiResponse<FileItem>>(`/api/v1/upload/info/${fileMd5}`);
  return data.data;
};

export const parseDocument = async (fileMd5: string, params: { orgTag?: string; isPublic?: boolean }) => {
  const searchParams = new URLSearchParams();
  if (params.orgTag) {
    searchParams.append('orgTag', params.orgTag);
  }
  if (typeof params.isPublic === 'boolean') {
    searchParams.append('isPublic', String(params.isPublic));
  }

  const { data } = await apiClient.post<ApiResponse<{ fileMd5: string; chunkCount: number }>>(
    `/api/v1/parse/${fileMd5}${searchParams.toString() ? `?${searchParams.toString()}` : ''}`
  );
  return data.data;
};

export const fetchChunks = async (fileMd5: string) => {
  const { data } = await apiClient.get<ApiResponse<ChunkItem[]>>(`/api/v1/parse/${fileMd5}/chunks`);
  return data.data;
};

export const vectorizeFile = async (fileMd5: string, params: { orgTag?: string; isPublic?: boolean }) => {
  const searchParams = new URLSearchParams();
  if (params.orgTag) {
    searchParams.append('orgTag', params.orgTag);
  }
  if (typeof params.isPublic === 'boolean') {
    searchParams.append('isPublic', String(params.isPublic));
  }

  const { data } = await apiClient.post<ApiResponse<{ fileMd5: string }>>(
    `/api/v1/vectorize/${fileMd5}${searchParams.toString() ? `?${searchParams.toString()}` : ''}`
  );
  return data.data;
};

export const deleteFile = async (fileMd5: string) => {
  const { data } = await apiClient.delete<ApiResponse<{ message: string }>>(`/api/v1/upload/${fileMd5}`);
  return data.data;
};

