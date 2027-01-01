import { useCallback, useEffect, useRef, useState } from 'react';
import { onAuthStateChanged, signInWithPopup, signOut, type User } from 'firebase/auth';
import { auth, googleProvider } from '../services/firebase';
import {
  clearAllFirestoreChats,
  clearAllLocalChats,
  createFirestoreChat,
  createFirestoreMessage,
  deleteFirestoreChat,
  deleteLocalChat,
  loadFirestoreSettings,
  loadLocalMessages,
  loadLocalSettings,
  loadLocalThreads,
  loadReplyMode,
  renameFirestoreChat,
  saveFirestoreSettings,
  saveLocalMessages,
  saveLocalSettings,
  saveLocalThreads,
  saveReplyMode,
  subscribeToChatMessages,
  subscribeToUserChats,
  touchFirestoreChat,
  updateFirestoreAssistantMessage,
} from '../services/chatRepository';
import {
  compressImageFile,
  generateSafeId,
  MAX_ATTACHMENTS_PER_MESSAGE,
  processPdfFile,
} from '../services/mediaUtils';
import {
  clearAllLocalMediaPreviews,
  saveLocalMediaPreview,
} from '../services/localMediaStore';
import { ttsManager } from '../services/TtsManager';
import { speechInputManager } from '../services/SpeechInputManager';
import {
  DEFAULT_USER_SETTINGS,
  type ChatMessage,
  type ChatThread,
  type PendingAttachment,
  type ReplyMode,
  type SnackbarNotice,
  type UserSettings,
} from '../types/chat';

function deriveChatTitle(text: string, attachments: PendingAttachment[]): string {
  const cleaned = text.replace(/\s+/g, ' ').trim();
  if (cleaned.length > 0) {
    return cleaned.length > 48 ? `${cleaned.slice(0, 48).trimEnd()}…` : cleaned;
  }
  if (attachments.length > 0) {
    const first = attachments[0];
    return first.type === 'pdf'
      ? `PDF: ${first.name}`.slice(0, 48)
      : `Photo: ${first.name}`.slice(0, 48);
  }
  return 'New chat';
}

export function useChatViewModel() {
  const [user, setUser] = useState<User | null>(null);
  const [authReady, setAuthReady] = useState(false);

  const [threads, setThreads] = useState<ChatThread[]>(() => loadLocalThreads());
  const [activeChatId, setActiveChatId] = useState<string | null>(null);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [draftText, setDraftText] = useState('');
  const [pendingAttachments, setPendingAttachments] = useState<PendingAttachment[]>([]);

  const [isStreaming, setIsStreaming] = useState(false);
  const [streamingMessageId, setStreamingMessageId] = useState<string | null>(null);

  const [isListening, setIsListening] = useState(false);
  const [speakingMessageId, setSpeakingMessageId] = useState<string | null>(null);

  const [settings, setSettings] = useState<UserSettings>(() => loadLocalSettings());
  const [isDark, setIsDark] = useState(false);
  const [replyMode, setReplyModeState] = useState<ReplyMode>(() => loadReplyMode());

  const [snackbar, setSnackbar] = useState<SnackbarNotice | null>(null);

  // Keep in-memory cache of recently sent binary attachments for immediate retry/multi-turn context
  const sessionBinaryCacheRef = useRef<Map<string, string>>(new Map());
  const abortControllerRef = useRef<AbortController | null>(null);
  const snackbarTimerRef = useRef<number | null>(null);
  const settingsRef = useRef<UserSettings>(settings);
  const replyModeRef = useRef<ReplyMode>(replyMode);
  const messagesRef = useRef<ChatMessage[]>(messages);
  const threadsRef = useRef<ChatThread[]>(threads);

  useEffect(() => {
    settingsRef.current = settings;
  }, [settings]);

  useEffect(() => {
    messagesRef.current = messages;
  }, [messages]);

  useEffect(() => {
    threadsRef.current = threads;
  }, [threads]);

  const showSnackbar = useCallback(
    (message: string, tone: SnackbarNotice['tone'] = 'info') => {
      if (snackbarTimerRef.current) {
        window.clearTimeout(snackbarTimerRef.current);
      }
      setSnackbar({ id: generateSafeId('sb'), message, tone });
      snackbarTimerRef.current = window.setTimeout(() => {
        setSnackbar(null);
      }, 4200);
    },
    []
  );

  const dismissSnackbar = useCallback(() => {
    if (snackbarTimerRef.current) {
      window.clearTimeout(snackbarTimerRef.current);
    }
    setSnackbar(null);
  }, []);

  // Theme resolution & <html class="dark"> sync
  useEffect(() => {
    const mediaQuery = window.matchMedia('(prefers-color-scheme: dark)');
    const applyTheme = () => {
      const dark =
        settings.themeMode === 'dark' ||
        (settings.themeMode === 'system' && mediaQuery.matches);
      setIsDark(dark);
      document.documentElement.classList.toggle('dark', dark);
    };
    applyTheme();
    mediaQuery.addEventListener('change', applyTheme);
    return () => mediaQuery.removeEventListener('change', applyTheme);
  }, [settings.themeMode]);

  // TTS Manager lifecycle wiring (matches ViewModel.onCleared() shutdown)
  useEffect(() => {
    ttsManager.setStateListener((id) => {
      setSpeakingMessageId(id);
    });
    return () => {
      ttsManager.shutdown();
      speechInputManager.stop();
      abortControllerRef.current?.abort();
    };
  }, []);

  // Firebase Auth subscription
  useEffect(() => {
    const unsub = onAuthStateChanged(auth, (firebaseUser) => {
      setUser(firebaseUser);
      setAuthReady(true);
    });
    return unsub;
  }, []);

  const isCloudUser = Boolean(authReady && user && user.emailVerified);
  const uid = isCloudUser ? user!.uid : null;

  // Subscribe to threads & load settings when auth state changes
  useEffect(() => {
    if (!authReady) return;

    if (!uid) {
      setThreads(loadLocalThreads());
      setSettings(loadLocalSettings());
      return;
    }

    let cancelled = false;
    loadFirestoreSettings(uid)
      .then((cloudSettings) => {
        if (!cancelled) {
          setSettings(cloudSettings);
        }
      })
      .catch((err) => {
        console.error('Failed to load settings:', err);
      });

    const unsub = subscribeToUserChats(
      uid,
      (cloudThreads) => {
        setThreads(cloudThreads);
      },
      () => {
        showSnackbar('Could not sync conversations from Firestore.', 'error');
      }
    );

    return () => {
      cancelled = true;
      unsub();
    };
  }, [authReady, uid, showSnackbar]);

  // Subscribe to active chat messages
  useEffect(() => {
    if (!activeChatId) {
      setMessages([]);
      return;
    }

    if (!uid) {
      const stored = loadLocalMessages(activeChatId);
      // Keep the reply that is being streamed: it is not in storage yet
      setMessages((prev) => {
        const activeStream = prev.find((m) => m.isStreaming && m.chatId === activeChatId);
        if (!activeStream) return stored;
        return stored.some((m) => m.id === activeStream.id)
          ? stored.map((m) => (m.id === activeStream.id ? activeStream : m))
          : [...stored, activeStream];
      });
      return;
    }

    const unsub = subscribeToChatMessages(
      uid,
      activeChatId,
      (cloudMsgs) => {
        // Avoid overwriting an actively streaming optimistic assistant bubble
        setMessages((prev) => {
          const activeStream = prev.find((m) => m.isStreaming && m.chatId === activeChatId);
          if (!activeStream) return cloudMsgs;
          const existsInCloud = cloudMsgs.some((m) => m.id === activeStream.id);
          if (existsInCloud) {
            return cloudMsgs.map((m) => (m.id === activeStream.id ? activeStream : m));
          }
          return [...cloudMsgs, activeStream];
        });
      },
      () => {
        showSnackbar('Unable to load messages for this chat.', 'error');
      }
    );

    return unsub;
  }, [activeChatId, uid, showSnackbar]);

  const stopSpeaking = useCallback(() => {
    ttsManager.stop();
  }, []);

  const toggleSpeakMessage = useCallback(
    (messageId: string, content: string) => {
      if (!ttsManager.isSupported()) {
        showSnackbar('Text-to-speech is not available in this browser.', 'warning');
        return;
      }
      const ok = ttsManager.speak(messageId, content, settingsRef.current.speechRate);
      if (!ok) {
        showSnackbar('Nothing to read aloud in this message.', 'info');
      }
    },
    [showSnackbar]
  );

  const toggleVoiceInput = useCallback(() => {
    // Auto-stop TTS when microphone is tapped
    ttsManager.stop();

    if (isListening) {
      speechInputManager.stop();
      setIsListening(false);
      return;
    }

    speechInputManager.start(draftText, {
      onTranscriptUpdate: (fullTranscript) => {
        setDraftText(fullTranscript);
      },
      onListeningChange: (listening) => {
        setIsListening(listening);
      },
      onError: (msg) => {
        showSnackbar(msg, 'warning');
      },
    });
  }, [isListening, draftText, showSnackbar]);

  const addImageFiles = useCallback(
    async (files: FileList | File[]) => {
      const list = Array.from(files);
      if (list.length === 0) return;

      const availableSlots = MAX_ATTACHMENTS_PER_MESSAGE - pendingAttachments.length;
      if (availableSlots <= 0) {
        showSnackbar(
          `You can attach up to ${MAX_ATTACHMENTS_PER_MESSAGE} items per message.`,
          'warning'
        );
        return;
      }

      const selected = list.slice(0, availableSlots);
      const added: PendingAttachment[] = [];

      for (const file of selected) {
        try {
          const compressed = await compressImageFile(file);
          added.push(compressed);
        } catch (err) {
          showSnackbar(
            err instanceof Error ? err.message : 'Failed to process image.',
            'error'
          );
        }
      }

      if (added.length > 0) {
        setPendingAttachments((prev) => [...prev, ...added]);
      }
    },
    [pendingAttachments.length, showSnackbar]
  );

  const addCapturedPhoto = useCallback(
    async (blob: Blob) => {
      if (pendingAttachments.length >= MAX_ATTACHMENTS_PER_MESSAGE) {
        showSnackbar(
          `You can attach up to ${MAX_ATTACHMENTS_PER_MESSAGE} items per message.`,
          'warning'
        );
        return;
      }
      try {
        const compressed = await compressImageFile(
          blob,
          `camera_${new Date().toISOString().slice(11, 19).replace(/:/g, '')}.jpg`
        );
        setPendingAttachments((prev) => [...prev, compressed]);
      } catch (err) {
        showSnackbar(
          err instanceof Error ? err.message : 'Failed to process captured photo.',
          'error'
        );
      }
    },
    [pendingAttachments.length, showSnackbar]
  );

  const addPdfFile = useCallback(
    async (file: File) => {
      if (pendingAttachments.length >= MAX_ATTACHMENTS_PER_MESSAGE) {
        showSnackbar(
          `You can attach up to ${MAX_ATTACHMENTS_PER_MESSAGE} items per message.`,
          'warning'
        );
        return;
      }
      try {
        const processed = await processPdfFile(file);
        setPendingAttachments((prev) => [...prev, processed]);
      } catch (err) {
        showSnackbar(
          err instanceof Error ? err.message : 'Could not attach PDF.',
          'warning'
        );
      }
    },
    [pendingAttachments.length, showSnackbar]
  );

  const removeAttachment = useCallback((id: string) => {
    setPendingAttachments((prev) => prev.filter((item) => item.id !== id));
  }, []);

  const stopGenerating = useCallback(() => {
    if (abortControllerRef.current) {
      abortControllerRef.current.abort();
      abortControllerRef.current = null;
    }
  }, []);

  const startNewChat = useCallback(() => {
    ttsManager.stop();
    speechInputManager.stop();
    setIsListening(false);
    stopGenerating();
    setActiveChatId(null);
    setMessages([]);
    setDraftText('');
    setPendingAttachments([]);
  }, [stopGenerating]);

  const selectChat = useCallback(
    (chatId: string) => {
      if (chatId === activeChatId) return;
      ttsManager.stop();
      speechInputManager.stop();
      setIsListening(false);
      stopGenerating();
      setActiveChatId(chatId);
      setPendingAttachments([]);
    },
    [activeChatId, stopGenerating]
  );

  const renameChat = useCallback(
    async (chatId: string, nextTitle: string) => {
      const trimmed = nextTitle.trim();
      if (!trimmed) return;

      if (uid) {
        try {
          await renameFirestoreChat(uid, chatId, trimmed);
        } catch {
          showSnackbar('Could not rename chat.', 'error');
        }
      } else {
        const updated = threadsRef.current
          .map((t) =>
            t.id === chatId ? { ...t, title: trimmed.slice(0, 120), updatedAtMs: Date.now() } : t
          )
          .sort((a, b) => b.updatedAtMs - a.updatedAtMs);
        setThreads(updated);
        saveLocalThreads(updated);
      }
    },
    [uid, showSnackbar]
  );

  const deleteChat = useCallback(
    async (chatId: string) => {
      ttsManager.stop();
      if (activeChatId === chatId) {
        stopGenerating();
        setActiveChatId(null);
        setMessages([]);
      }

      if (uid) {
        try {
          await deleteFirestoreChat(uid, chatId);
        } catch {
          showSnackbar('Could not delete conversation.', 'error');
        }
      } else {
        deleteLocalChat(chatId);
        setThreads(loadLocalThreads());
      }
    },
    [activeChatId, uid, stopGenerating, showSnackbar]
  );

  const updateSettings = useCallback(
    async (patch: Partial<UserSettings>) => {
      const next: UserSettings = {
        ...settingsRef.current,
        ...patch,
      };
      setSettings(next);
      saveLocalSettings(next);

      if (uid) {
        try {
          await saveFirestoreSettings(uid, next);
        } catch {
          showSnackbar('Could not sync settings to cloud.', 'error');
        }
      }
    },
    [uid, showSnackbar]
  );

  const setReplyMode = useCallback((mode: ReplyMode) => {
    replyModeRef.current = mode;
    setReplyModeState(mode);
    saveReplyMode(mode);
  }, []);

  const clearAllHistory = useCallback(async () => {
    ttsManager.stop();
    stopGenerating();
    setActiveChatId(null);
    setMessages([]);
    setPendingAttachments([]);

    await clearAllLocalMediaPreviews();
    sessionBinaryCacheRef.current.clear();

    if (uid) {
      try {
        await clearAllFirestoreChats(uid);
        showSnackbar('All chat history cleared.', 'info');
      } catch {
        showSnackbar('Failed to clear cloud chat history.', 'error');
      }
    } else {
      clearAllLocalChats();
      setThreads([]);
      showSnackbar('All chat history cleared.', 'info');
    }
  }, [uid, stopGenerating, showSnackbar]);

  const signInWithGoogle = useCallback(async () => {
    try {
      await signInWithPopup(auth, googleProvider);
      showSnackbar('Signed in with Google. Chat history synced to Firestore.', 'info');
    } catch (err) {
      const msg = err instanceof Error ? err.message : '';
      if (!msg.includes('popup-closed-by-user')) {
        showSnackbar('Sign-in could not be completed. Please try again.', 'error');
      }
    }
  }, [showSnackbar]);

  const signOutUser = useCallback(async () => {
    ttsManager.stop();
    stopGenerating();
    try {
      await signOut(auth);
      setActiveChatId(null);
      setMessages([]);
      setThreads(loadLocalThreads());
      setSettings(loadLocalSettings());
      showSnackbar('Signed out. Switched to local mode.', 'info');
    } catch {
      showSnackbar('Could not sign out right now.', 'error');
    }
  }, [stopGenerating, showSnackbar]);

  // Core streaming request runner (used for both new sends and retries)
  const runStreamForAssistant = useCallback(
    async (
      targetChatId: string,
      conversationHistory: ChatMessage[],
      assistantMsgId: string,
      isRetryUpdate: boolean
    ) => {
      const controller = new AbortController();
      abortControllerRef.current = controller;
      setIsStreaming(true);
      setStreamingMessageId(assistantMsgId);

      const payloadMessages = conversationHistory.map((m) => ({
        role: m.role,
        text: m.content,
        attachments: m.attachments.map((att) => ({
          type: att.type,
          name: att.name,
          mimeType: att.mimeType,
          sizeBytes: att.sizeBytes,
          data: sessionBinaryCacheRef.current.get(att.id),
        })),
      }));

      let accumulated = '';
      let hadError = false;
      let wasAborted = false;

      try {
        const res = await fetch('/api/chat/stream', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            messages: payloadMessages,
            systemInstruction: settingsRef.current.systemInstruction,
            mode: replyModeRef.current,
          }),
          signal: controller.signal,
        });

        if (!res.ok) {
          let errMsg = `Request failed (${res.status})`;
          try {
            const errJson = (await res.json()) as { error?: string };
            if (errJson.error) errMsg = errJson.error;
          } catch {
            // Keep default message
          }
          throw new Error(errMsg);
        }

        if (!res.body) {
          throw new Error('Streaming response body was empty.');
        }

        const reader = res.body.getReader();
        const decoder = new TextDecoder();
        let buffer = '';

        while (true) {
          const { done, value } = await reader.read();
          if (done) break;
          buffer += decoder.decode(value, { stream: true });

          const lines = buffer.split('\n');
          buffer = lines.pop() ?? '';

          for (const rawLine of lines) {
            const line = rawLine.trim();
            if (!line.startsWith('data:')) continue;
            const jsonStr = line.slice(5).trim();
            if (!jsonStr) continue;

            try {
              const parsed = JSON.parse(jsonStr) as {
                type: 'delta' | 'done' | 'error';
                text?: string;
                message?: string;
              };

              if (parsed.type === 'delta' && parsed.text) {
                accumulated += parsed.text;
                const snapshotText = accumulated;
                setMessages((prev) =>
                  prev.map((m) =>
                    m.id === assistantMsgId
                      ? { ...m, content: snapshotText, isError: false, isStreaming: true }
                      : m
                  )
                );
              } else if (parsed.type === 'error') {
                throw new Error(parsed.message || 'Model generation failed.');
              }
            } catch (parseOrStreamErr) {
              if (parseOrStreamErr instanceof SyntaxError) {
                continue;
              }
              throw parseOrStreamErr;
            }
          }
        }
      } catch (err) {
        if (err instanceof DOMException && err.name === 'AbortError') {
          wasAborted = true;
        } else {
          hadError = true;
          const errMessage =
            err instanceof Error
              ? err.message
              : 'Connection interrupted while streaming response.';
          accumulated = accumulated.trim()
            ? `${accumulated}\n\n_Error: ${errMessage}_`
            : errMessage;
        }
      } finally {
        if (abortControllerRef.current === controller) {
          abortControllerRef.current = null;
        }
        setIsStreaming(false);
        setStreamingMessageId(null);

        const finalContent =
          accumulated.trim().length > 0
            ? accumulated
            : wasAborted
              ? '_Generation stopped._'
              : 'No response returned. Please retry.';
        const finalIsError = hadError || (!wasAborted && accumulated.trim().length === 0);

        // Finalize local state
        setMessages((prev) =>
          prev.map((m) =>
            m.id === assistantMsgId
              ? {
                  ...m,
                  content: finalContent,
                  isError: finalIsError,
                  isStreaming: false,
                }
              : m
          )
        );

        // Persist finalized assistant message
        if (uid) {
          try {
            if (isRetryUpdate) {
              await updateFirestoreAssistantMessage(
                uid,
                targetChatId,
                assistantMsgId,
                finalContent,
                finalIsError
              );
            } else {
              await createFirestoreMessage(uid, targetChatId, {
                id: assistantMsgId,
                chatId: targetChatId,
                role: 'assistant',
                content: finalContent,
                attachments: [],
                isError: finalIsError,
                createdAtMs: Date.now(),
              });
              await touchFirestoreChat(uid, targetChatId, conversationHistory.length + 1);
            }
          } catch (persistErr) {
            console.error('Failed to persist assistant message:', persistErr);
          }
        } else if (loadLocalThreads().some((t) => t.id === targetChatId)) {
          // Build from storage, not React state: state updates run later, and the
          // user may already have another chat open. Skipped if the chat was deleted.
          const stored = loadLocalMessages(targetChatId);
          const previous = stored.find((m) => m.id === assistantMsgId);
          const finalMessage: ChatMessage = {
            id: assistantMsgId,
            chatId: targetChatId,
            role: 'assistant',
            content: finalContent,
            attachments: [],
            isError: finalIsError,
            createdAtMs: previous?.createdAtMs ?? Date.now(),
          };
          const finalizedMessages = previous
            ? stored.map((m) => (m.id === assistantMsgId ? finalMessage : m))
            : [...stored, finalMessage];
          saveLocalMessages(targetChatId, finalizedMessages);
          const nextThreads = loadLocalThreads()
            .map((t) =>
              t.id === targetChatId
                ? { ...t, messageCount: finalizedMessages.length, updatedAtMs: Date.now() }
                : t
            )
            .sort((a, b) => b.updatedAtMs - a.updatedAtMs);
          saveLocalThreads(nextThreads);
          setThreads(nextThreads);
        }

        // Auto-read AI response when enabled & response succeeded without abort
        if (
          settingsRef.current.autoReadResponses &&
          !finalIsError &&
          !wasAborted &&
          finalContent.trim().length > 0
        ) {
          ttsManager.speak(assistantMsgId, finalContent, settingsRef.current.speechRate);
        }
      }
    },
    [uid]
  );

  const sendMessage = useCallback(
    async (overrideText?: string) => {
      if (isStreaming) return;

      const textToSend = (overrideText !== undefined ? overrideText : draftText).trim();
      const attachmentsToSend = overrideText !== undefined ? [] : [...pendingAttachments];

      if (!textToSend && attachmentsToSend.length === 0) {
        return;
      }

      // Stop TTS and Voice Input before sending
      ttsManager.stop();
      if (isListening) {
        speechInputManager.stop();
        setIsListening(false);
      }

      if (overrideText === undefined) {
        setDraftText('');
        setPendingAttachments([]);
      }

      // Cache image previews locally in IndexedDB and binary payloads in session map
      for (const att of attachmentsToSend) {
        sessionBinaryCacheRef.current.set(att.id, att.dataBase64);
        if (att.type === 'image' && att.previewUrl) {
          await saveLocalMediaPreview(att.id, att.previewUrl);
        }
      }

      const attachmentMetas = attachmentsToSend.map((a) => ({
        id: a.id,
        type: a.type,
        name: a.name,
        sizeBytes: a.sizeBytes,
        mimeType: a.mimeType,
      }));

      let targetChatId = activeChatId;
      const isNewChat = !targetChatId;
      const derivedTitle = deriveChatTitle(textToSend, attachmentsToSend);

      if (!targetChatId) {
        targetChatId = generateSafeId('chat');
        const now = Date.now();
        if (uid) {
          try {
            await createFirestoreChat(uid, targetChatId, derivedTitle);
          } catch {
            showSnackbar('Failed to create conversation in Firestore.', 'error');
            return;
          }
        } else {
          const newThread: ChatThread = {
            id: targetChatId,
            title: derivedTitle,
            messageCount: 1,
            createdAtMs: now,
            updatedAtMs: now,
          };
          const updatedThreads = [newThread, ...loadLocalThreads()];
          saveLocalThreads(updatedThreads);
          setThreads(updatedThreads);
        }
        setActiveChatId(targetChatId);
      }

      const nowMs = Date.now();
      const userMessage: ChatMessage = {
        id: generateSafeId('msg'),
        chatId: targetChatId,
        role: 'user',
        content: textToSend,
        attachments: attachmentMetas,
        isError: false,
        createdAtMs: nowMs,
      };

      const assistantMsgId = generateSafeId('msg');
      const placeholderAssistant: ChatMessage = {
        id: assistantMsgId,
        chatId: targetChatId,
        role: 'assistant',
        content: '',
        attachments: [],
        isError: false,
        createdAtMs: nowMs + 1,
        isStreaming: true,
      };

      const priorHistory = isNewChat ? [] : messagesRef.current.filter((m) => !m.isError);
      const historyForModel = [...priorHistory, userMessage];

      setMessages((prev) => [
        ...(isNewChat ? [] : prev),
        userMessage,
        placeholderAssistant,
      ]);

      // Persist user message immediately
      if (uid) {
        try {
          await createFirestoreMessage(uid, targetChatId, userMessage);
          await touchFirestoreChat(
            uid,
            targetChatId,
            historyForModel.length,
            isNewChat ? derivedTitle : undefined
          );
        } catch {
          showSnackbar('Message could not be saved to cloud history.', 'warning');
        }
      } else {
        const localSaved = [...(isNewChat ? [] : loadLocalMessages(targetChatId)), userMessage];
        saveLocalMessages(targetChatId, localSaved);
      }

      await runStreamForAssistant(targetChatId, historyForModel, assistantMsgId, false);
    },
    [
      isStreaming,
      draftText,
      pendingAttachments,
      isListening,
      activeChatId,
      uid,
      showSnackbar,
      runStreamForAssistant,
    ]
  );

  const retryFailedMessage = useCallback(
    async (failedAssistantMsgId: string) => {
      if (isStreaming || !activeChatId) return;
      ttsManager.stop();

      const currentMsgs = messagesRef.current;
      const idx = currentMsgs.findIndex((m) => m.id === failedAssistantMsgId);
      if (idx <= 0) return;

      const historyUpToPrompt = currentMsgs
        .slice(0, idx)
        .filter((m) => !m.isError);

      setMessages((prev) =>
        prev.map((m) =>
          m.id === failedAssistantMsgId
            ? { ...m, content: '', isError: false, isStreaming: true }
            : m
        )
      );

      await runStreamForAssistant(
        activeChatId,
        historyUpToPrompt,
        failedAssistantMsgId,
        true
      );
    },
    [isStreaming, activeChatId, runStreamForAssistant]
  );

  const activeThread = threads.find((t) => t.id === activeChatId) ?? null;

  return {
    // Auth
    user,
    authReady,
    isCloudUser,
    signInWithGoogle,
    signOutUser,

    // Conversations
    threads,
    activeChatId,
    activeThread,
    messages,
    startNewChat,
    selectChat,
    renameChat,
    deleteChat,

    // Composer & Attachments
    draftText,
    setDraftText,
    pendingAttachments,
    addImageFiles,
    addCapturedPhoto,
    addPdfFile,
    removeAttachment,

    // Streaming & Retry
    isStreaming,
    streamingMessageId,
    sendMessage,
    stopGenerating,
    retryFailedMessage,

    // Voice & TTS
    isListening,
    toggleVoiceInput,
    speakingMessageId,
    toggleSpeakMessage,
    stopSpeaking,

    // Settings & Theme
    settings,
    isDark,
    replyMode,
    setReplyMode,
    updateSettings,
    clearAllHistory,

    // Snackbar
    snackbar,
    showSnackbar,
    dismissSnackbar,
  };
}
