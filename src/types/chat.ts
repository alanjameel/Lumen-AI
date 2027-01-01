export type AttachmentType = 'image' | 'pdf';

export interface AttachmentMeta {
  id: string;
  type: AttachmentType;
  name: string;
  sizeBytes: number;
  mimeType: string;
}

export interface PendingAttachment extends AttachmentMeta {
  dataBase64: string;
  previewUrl?: string;
}

export interface ChatMessage {
  id: string;
  chatId: string;
  role: 'user' | 'assistant';
  content: string;
  attachments: AttachmentMeta[];
  isError: boolean;
  createdAtMs: number;
  isStreaming?: boolean;
}

export interface ChatThread {
  id: string;
  title: string;
  messageCount: number;
  createdAtMs: number;
  updatedAtMs: number;
}

export type ThemeMode = 'system' | 'light' | 'dark';

/** fast = quick everyday chat, smart = stronger model for hard questions */
export type ReplyMode = 'fast' | 'smart';

export interface UserSettings {
  systemInstruction: string;
  autoReadResponses: boolean;
  speechRate: number;
  themeMode: ThemeMode;
}

export interface SnackbarNotice {
  id: string;
  message: string;
  tone: 'info' | 'warning' | 'error';
}

export const DEFAULT_SYSTEM_INSTRUCTION =
  'You are Lumen AI, a clear, accurate, and thoughtful AI assistant. Use clean Markdown formatting when helpful, include language tags on code blocks, and thoroughly analyze attached images and PDF documents.';

export const DEFAULT_USER_SETTINGS: UserSettings = {
  systemInstruction: DEFAULT_SYSTEM_INSTRUCTION,
  autoReadResponses: false,
  speechRate: 1.0,
  themeMode: 'system',
};
