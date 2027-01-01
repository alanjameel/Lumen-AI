import {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  limit,
  onSnapshot,
  query,
  serverTimestamp,
  setDoc,
  Timestamp,
  updateDoc,
  where,
  writeBatch,
  type Unsubscribe,
} from 'firebase/firestore';
import { db, handleFirestoreError, OperationType } from './firebase';
import {
  DEFAULT_USER_SETTINGS,
  type AttachmentMeta,
  type ChatMessage,
  type ChatThread,
  type ReplyMode,
  type ThemeMode,
  type UserSettings,
} from '../types/chat';

const LOCAL_THREADS_KEY = 'lumen_local_threads_v1';
const LOCAL_MESSAGES_PREFIX = 'lumen_local_messages_v1_';
const LOCAL_SETTINGS_KEY = 'lumen_local_settings_v1';

const LOCAL_REPLY_MODE_KEY = 'lumen_reply_mode_v1';

const SAFE_ID_REGEX = /^[a-zA-Z0-9_-]+$/;

function sanitizeTitle(title: string): string {
  const trimmed = title.replace(/\s+/g, ' ').trim();
  if (!trimmed) return 'New chat';
  return trimmed.slice(0, 120);
}

function sanitizeAttachments(attachments: AttachmentMeta[]): AttachmentMeta[] {
  return attachments.slice(0, 6).map((att) => ({
    id: SAFE_ID_REGEX.test(att.id) ? att.id.slice(0, 128) : `att_${Date.now()}`,
    type: att.type === 'pdf' ? 'pdf' : 'image',
    name: (att.name || 'attachment').slice(0, 255),
    sizeBytes: Math.max(0, Math.min(15728640, Math.round(att.sizeBytes || 0))),
    mimeType: (att.mimeType || 'application/octet-stream').slice(0, 100),
  }));
}

function sanitizeSettings(settings: UserSettings): UserSettings {
  const validThemes: ThemeMode[] = ['system', 'light', 'dark'];
  // Saved default introductions with an earlier app name get the current one
  const instruction = (settings.systemInstruction ?? '').replace(/^You are (?:Lumen|Doves AI),/, 'You are Lumen AI,');
  return {
    systemInstruction: instruction.slice(0, 4000),
    autoReadResponses: Boolean(settings.autoReadResponses),
    speechRate: Math.min(1.5, Math.max(0.75, Number(settings.speechRate) || 1.0)),
    themeMode: validThemes.includes(settings.themeMode) ? settings.themeMode : 'system',
  };
}

function timestampToMs(val: unknown): number {
  if (val instanceof Timestamp) {
    return val.toMillis();
  }
  if (val && typeof val === 'object' && 'toMillis' in val && typeof (val as { toMillis: () => number }).toMillis === 'function') {
    return (val as { toMillis: () => number }).toMillis();
  }
  if (typeof val === 'number') {
    return val;
  }
  return Date.now();
}

// ---------- Local Storage Helpers (Guest Mode) ----------

export function loadLocalThreads(): ChatThread[] {
  try {
    const raw = localStorage.getItem(LOCAL_THREADS_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw) as ChatThread[];
    return Array.isArray(parsed)
      ? parsed.sort((a, b) => b.updatedAtMs - a.updatedAtMs)
      : [];
  } catch {
    return [];
  }
}

export function saveLocalThreads(threads: ChatThread[]): void {
  try {
    localStorage.setItem(LOCAL_THREADS_KEY, JSON.stringify(threads));
  } catch {
    // Ignore storage quota errors
  }
}

export function loadLocalMessages(chatId: string): ChatMessage[] {
  try {
    const raw = localStorage.getItem(`${LOCAL_MESSAGES_PREFIX}${chatId}`);
    if (!raw) return [];
    const parsed = JSON.parse(raw) as ChatMessage[];
    return Array.isArray(parsed)
      ? parsed.sort((a, b) => a.createdAtMs - b.createdAtMs)
      : [];
  } catch {
    return [];
  }
}

export function saveLocalMessages(chatId: string, messages: ChatMessage[]): void {
  try {
    const clean = messages.map((m) => ({ ...m, isStreaming: false }));
    localStorage.setItem(`${LOCAL_MESSAGES_PREFIX}${chatId}`, JSON.stringify(clean));
  } catch {
    // Ignore storage quota errors
  }
}

export function deleteLocalChat(chatId: string): void {
  try {
    localStorage.removeItem(`${LOCAL_MESSAGES_PREFIX}${chatId}`);
    const remaining = loadLocalThreads().filter((t) => t.id !== chatId);
    saveLocalThreads(remaining);
  } catch {
    // Ignore
  }
}

export function clearAllLocalChats(): void {
  try {
    const threads = loadLocalThreads();
    for (const t of threads) {
      localStorage.removeItem(`${LOCAL_MESSAGES_PREFIX}${t.id}`);
    }
    localStorage.removeItem(LOCAL_THREADS_KEY);
  } catch {
    // Ignore
  }
}

export function loadLocalSettings(): UserSettings {
  try {
    const raw = localStorage.getItem(LOCAL_SETTINGS_KEY);
    if (!raw) return { ...DEFAULT_USER_SETTINGS };
    const parsed = JSON.parse(raw) as Partial<UserSettings>;
    return sanitizeSettings({
      ...DEFAULT_USER_SETTINGS,
      ...parsed,
    });
  } catch {
    return { ...DEFAULT_USER_SETTINGS };
  }
}

export function saveLocalSettings(settings: UserSettings): void {
  try {
    localStorage.setItem(LOCAL_SETTINGS_KEY, JSON.stringify(sanitizeSettings(settings)));
  } catch {
    // Ignore
  }
}

// Kept on this device only
export function loadReplyMode(): ReplyMode {
  try {
    return localStorage.getItem(LOCAL_REPLY_MODE_KEY) === 'smart' ? 'smart' : 'fast';
  } catch {
    return 'fast';
  }
}

export function saveReplyMode(mode: ReplyMode): void {
  try {
    localStorage.setItem(LOCAL_REPLY_MODE_KEY, mode);
  } catch {
    // Ignore
  }
}

// ---------- Cloud Firestore Helpers (Signed-In Mode) ----------

export function subscribeToUserChats(
  uid: string,
  onThreads: (threads: ChatThread[]) => void,
  onError?: (err: unknown) => void
): Unsubscribe {
  const path = `users/${uid}/chats`;
  const q = query(
    collection(db, 'users', uid, 'chats'),
    where('ownerId', '==', uid),
    limit(100)
  );
  return onSnapshot(
    q,
    (snapshot) => {
      const threads: ChatThread[] = snapshot.docs.map((docSnap) => {
        const data = docSnap.data();
        return {
          id: docSnap.id,
          title: typeof data.title === 'string' ? data.title : 'New chat',
          messageCount: typeof data.messageCount === 'number' ? data.messageCount : 0,
          createdAtMs: timestampToMs(data.createdAt),
          updatedAtMs: timestampToMs(data.updatedAt),
        };
      });
      threads.sort((a, b) => b.updatedAtMs - a.updatedAtMs);
      onThreads(threads);
    },
    (error) => {
      if (onError) onError(error);
      handleFirestoreError(error, OperationType.LIST, path);
    }
  );
}

export function subscribeToChatMessages(
  uid: string,
  chatId: string,
  onMessages: (messages: ChatMessage[]) => void,
  onError?: (err: unknown) => void
): Unsubscribe {
  const path = `users/${uid}/chats/${chatId}/messages`;
  const q = query(
    collection(db, 'users', uid, 'chats', chatId, 'messages'),
    where('ownerId', '==', uid),
    limit(200)
  );
  return onSnapshot(
    q,
    (snapshot) => {
      const msgs: ChatMessage[] = snapshot.docs.map((docSnap) => {
        const data = docSnap.data();
        return {
          id: docSnap.id,
          chatId: typeof data.chatId === 'string' ? data.chatId : chatId,
          role: data.role === 'assistant' ? 'assistant' : 'user',
          content: typeof data.content === 'string' ? data.content : '',
          attachments: Array.isArray(data.attachments)
            ? (data.attachments as AttachmentMeta[])
            : [],
          isError: Boolean(data.isError),
          createdAtMs: timestampToMs(data.createdAt),
        };
      });
      msgs.sort((a, b) => a.createdAtMs - b.createdAtMs);
      onMessages(msgs);
    },
    (error) => {
      if (onError) onError(error);
      handleFirestoreError(error, OperationType.LIST, path);
    }
  );
}

export async function createFirestoreChat(
  uid: string,
  chatId: string,
  title: string
): Promise<void> {
  const path = `users/${uid}/chats/${chatId}`;
  try {
    await setDoc(doc(db, 'users', uid, 'chats', chatId), {
      ownerId: uid,
      title: sanitizeTitle(title),
      messageCount: 0,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, path);
  }
}

export async function renameFirestoreChat(
  uid: string,
  chatId: string,
  title: string
): Promise<void> {
  const path = `users/${uid}/chats/${chatId}`;
  try {
    await updateDoc(doc(db, 'users', uid, 'chats', chatId), {
      title: sanitizeTitle(title),
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, path);
  }
}

export async function touchFirestoreChat(
  uid: string,
  chatId: string,
  messageCount: number,
  newTitle?: string
): Promise<void> {
  const path = `users/${uid}/chats/${chatId}`;
  const clampedCount = Math.max(0, Math.min(10000, Math.round(messageCount)));
  try {
    const payload: Record<string, unknown> = {
      messageCount: clampedCount,
      updatedAt: serverTimestamp(),
    };
    if (newTitle) {
      payload.title = sanitizeTitle(newTitle);
    }
    await updateDoc(doc(db, 'users', uid, 'chats', chatId), payload);
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, path);
  }
}

export async function createFirestoreMessage(
  uid: string,
  chatId: string,
  message: ChatMessage
): Promise<void> {
  const path = `users/${uid}/chats/${chatId}/messages/${message.id}`;
  try {
    await setDoc(doc(db, 'users', uid, 'chats', chatId, 'messages', message.id), {
      ownerId: uid,
      chatId,
      role: message.role,
      content: (message.content || '').slice(0, 100000),
      attachments: sanitizeAttachments(message.attachments),
      isError: Boolean(message.isError),
      createdAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, path);
  }
}

export async function updateFirestoreAssistantMessage(
  uid: string,
  chatId: string,
  messageId: string,
  content: string,
  isError: boolean
): Promise<void> {
  const path = `users/${uid}/chats/${chatId}/messages/${messageId}`;
  try {
    await updateDoc(doc(db, 'users', uid, 'chats', chatId, 'messages', messageId), {
      content: (content || '').slice(0, 100000),
      isError: Boolean(isError),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, path);
  }
}

export async function deleteFirestoreChat(uid: string, chatId: string): Promise<void> {
  const messagesPath = `users/${uid}/chats/${chatId}/messages`;
  try {
    const q = query(
      collection(db, 'users', uid, 'chats', chatId, 'messages'),
      where('ownerId', '==', uid),
      limit(200)
    );
    const snap = await getDocs(q);
    if (!snap.empty) {
      const batch = writeBatch(db);
      snap.docs.forEach((d) => batch.delete(d.ref));
      await batch.commit();
    }
  } catch (error) {
    handleFirestoreError(error, OperationType.DELETE, messagesPath);
  }

  const chatPath = `users/${uid}/chats/${chatId}`;
  try {
    await deleteDoc(doc(db, 'users', uid, 'chats', chatId));
  } catch (error) {
    handleFirestoreError(error, OperationType.DELETE, chatPath);
  }
}

export async function clearAllFirestoreChats(uid: string): Promise<void> {
  const chatsPath = `users/${uid}/chats`;
  try {
    const q = query(
      collection(db, 'users', uid, 'chats'),
      where('ownerId', '==', uid),
      limit(100)
    );
    const snap = await getDocs(q);
    for (const chatDoc of snap.docs) {
      await deleteFirestoreChat(uid, chatDoc.id);
    }
  } catch (error) {
    handleFirestoreError(error, OperationType.DELETE, chatsPath);
  }
}

export async function loadFirestoreSettings(uid: string): Promise<UserSettings> {
  const path = `users/${uid}/settings/preferences`;
  try {
    const snap = await getDoc(doc(db, 'users', uid, 'settings', 'preferences'));
    if (!snap.exists()) {
      return { ...DEFAULT_USER_SETTINGS };
    }
    const data = snap.data();
    return sanitizeSettings({
      systemInstruction:
        typeof data.systemInstruction === 'string'
          ? data.systemInstruction
          : DEFAULT_USER_SETTINGS.systemInstruction,
      autoReadResponses: Boolean(data.autoReadResponses),
      speechRate:
        typeof data.speechRate === 'number'
          ? data.speechRate
          : DEFAULT_USER_SETTINGS.speechRate,
      themeMode:
        data.themeMode === 'light' || data.themeMode === 'dark' || data.themeMode === 'system'
          ? data.themeMode
          : 'system',
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.GET, path);
  }
}

export async function saveFirestoreSettings(
  uid: string,
  settings: UserSettings
): Promise<void> {
  const path = `users/${uid}/settings/preferences`;
  const clean = sanitizeSettings(settings);
  try {
    await setDoc(doc(db, 'users', uid, 'settings', 'preferences'), {
      ownerId: uid,
      systemInstruction: clean.systemInstruction,
      autoReadResponses: clean.autoReadResponses,
      speechRate: clean.speechRate,
      themeMode: clean.themeMode,
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, path);
  }
}
