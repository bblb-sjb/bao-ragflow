export interface UserInfo {
  id: string;
  username: string;
  role: string;
}

export interface ApiResponse<T> {
  code: number;
  message: string;
  data: T;
}

export interface AuthPayload {
  username: string;
  password: string;
}

export interface FileItem {
  fileMd5: string;
  fileName: string;
  fileSize: number;
  status?: number;
  orgTag?: string | null;
  isPublic?: boolean;
  chunkCount?: number;
  updatedAt?: string;
}

export interface ChunkItem {
  chunkId: number;
  content: string;
}

export type ChatRole = 'user' | 'assistant' | 'system';

export interface ChatMessage {
  id: string;
  role: ChatRole;
  content: string;
  createdAt: string;
  streaming?: boolean;
  sources?: string[];
}

export interface ConversationSession {
  id: string;
  title: string;
  createdAt: string;
  updatedAt: string;
  messages: ChatMessage[];
}

