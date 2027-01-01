import React, { useEffect, useRef } from 'react';
import {
  ArrowUp,
  FileText,
  Mic,
  MicOff,
  Plus,
  Sparkles,
  Square,
  X,
  Zap,
} from 'lucide-react';
import type { PendingAttachment, ReplyMode } from '../types/chat';
import { formatFileSize } from '../services/mediaUtils';

const REPLY_MODE_OPTIONS: { id: ReplyMode; label: string; hint: string; icon: typeof Zap }[] = [
  { id: 'fast', label: 'Fast', hint: 'Quick replies for everyday chat', icon: Zap },
  { id: 'smart', label: 'Smart', hint: 'Better answers for hard questions', icon: Sparkles },
];

interface ChatComposerProps {
  draftText: string;
  onDraftChange: (text: string) => void;
  pendingAttachments: PendingAttachment[];
  onRemoveAttachment: (id: string) => void;
  onOpenAttachmentSheet: () => void;
  isListening: boolean;
  onToggleVoice: () => void;
  replyMode: ReplyMode;
  onReplyModeChange: (mode: ReplyMode) => void;
  isStreaming: boolean;
  onStopGenerating: () => void;
  onSend: () => void;
}

export function ChatComposer({
  draftText,
  onDraftChange,
  pendingAttachments,
  onRemoveAttachment,
  onOpenAttachmentSheet,
  isListening,
  onToggleVoice,
  replyMode,
  onReplyModeChange,
  isStreaming,
  onStopGenerating,
  onSend,
}: ChatComposerProps) {
  const textareaRef = useRef<HTMLTextAreaElement | null>(null);

  // Auto-expand textarea up to 4 lines (~104px)
  useEffect(() => {
    const el = textareaRef.current;
    if (!el) return;
    el.style.height = 'auto';
    const maxHeight = 104;
    el.style.height = `${Math.min(el.scrollHeight, maxHeight)}px`;
  }, [draftText]);

  const canSend =
    !isStreaming && (draftText.trim().length > 0 || pendingAttachments.length > 0);

  const handleKeyDown = (e: React.KeyboardEvent<HTMLTextAreaElement>) => {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      if (canSend) {
        onSend();
      }
    }
  };

  return (
    <div className="shrink-0 px-3 sm:px-6 pb-3.5 pt-1.5">
      <div className="max-w-3xl mx-auto space-y-2">
        {/* Stop Generating Action */}
        {isStreaming && (
          <div className="flex justify-center">
            <button
              type="button"
              onClick={onStopGenerating}
              className="min-h-[40px] px-4 rounded-full ios-glass-strong text-xs font-medium text-[#0E1420] dark:text-[#EEF3FA] inline-flex items-center gap-2 hover:opacity-95 transition-opacity"
            >
              <Square className="w-3 h-3 fill-current text-[#007AFF] dark:text-[#4EA8FF]" />
              <span>Stop generating</span>
            </button>
          </div>
        )}

        {/* Active Voice Listening Indicator */}
        {isListening && (
          <div
            className="flex items-center justify-between gap-3 px-4 py-2 rounded-2xl bg-[#FCE8E6]/85 dark:bg-[#47181B]/82 backdrop-blur-xl border border-[#F5B8B2] dark:border-[#7A2D30] text-[#8C1D18] dark:text-[#FFDAD6]"
            role="status"
            aria-live="polite"
          >
            <div className="flex items-center gap-3 min-w-0">
              <div className="flex items-center gap-1 h-4" aria-hidden="true">
                <span className="w-1 h-3 rounded-full bg-current animate-voice-wave [animation-delay:0ms]" />
                <span className="w-1 h-4 rounded-full bg-current animate-voice-wave [animation-delay:140ms]" />
                <span className="w-1 h-2.5 rounded-full bg-current animate-voice-wave [animation-delay:280ms]" />
                <span className="w-1 h-4 rounded-full bg-current animate-voice-wave [animation-delay:420ms]" />
              </div>
              <span className="text-xs font-medium truncate">
                Listening… speak naturally, edit before sending
              </span>
            </div>
            <button
              type="button"
              onClick={onToggleVoice}
              className="text-xs font-semibold px-2.5 py-1 rounded-full bg-black/10 dark:bg-white/10 hover:opacity-85 whitespace-nowrap shrink-0"
            >
              Stop
            </button>
          </div>
        )}

        {/* Horizontal Attachment Preview Row */}
        {pendingAttachments.length > 0 && (
          <div
            className="flex items-center gap-2.5 overflow-x-auto pb-1 pt-0.5"
            aria-label="Selected attachments"
          >
            {pendingAttachments.map((att) =>
              att.type === 'image' ? (
                <div
                  key={att.id}
                  className="relative shrink-0 w-16 h-16 rounded-2xl overflow-hidden border border-white/75 dark:border-white/15 bg-white/50 dark:bg-white/10 shadow-sm"
                >
                  {att.previewUrl && (
                    <img
                      src={att.previewUrl}
                      alt={att.name}
                      referrerPolicy="no-referrer"
                      className="w-full h-full object-cover"
                    />
                  )}
                  <button
                    type="button"
                    onClick={() => onRemoveAttachment(att.id)}
                    className="absolute top-1 right-1 w-6 h-6 rounded-full bg-black/65 backdrop-blur-xs text-white flex items-center justify-center hover:bg-black/85 transition-colors"
                    aria-label={`Remove ${att.name}`}
                  >
                    <X className="w-3.5 h-3.5" />
                  </button>
                </div>
              ) : (
                <div
                  key={att.id}
                  className="shrink-0 flex items-center gap-2.5 pl-2.5 pr-1.5 py-2 rounded-2xl ios-glass-strong max-w-[240px]"
                >
                  <div className="w-8 h-8 rounded-xl bg-[#FCE8E6] dark:bg-[#4E1B18] text-[#D93025] dark:text-[#FF8A80] flex items-center justify-center shrink-0">
                    <FileText className="w-4 h-4" />
                  </div>
                  <div className="min-w-0">
                    <p className="text-xs font-medium truncate text-[#0E1420] dark:text-[#EEF3FA]">
                      {att.name}
                    </p>
                    <p className="text-[11px] text-[#526074] dark:text-[#9AA8BC] font-mono tabular-nums">
                      {formatFileSize(att.sizeBytes)}
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => onRemoveAttachment(att.id)}
                    className="w-7 h-7 rounded-full flex items-center justify-center text-[#526074] dark:text-[#9AA8BC] hover:bg-black/8 dark:hover:bg-white/10 shrink-0 transition-colors"
                    aria-label={`Remove ${att.name}`}
                  >
                    <X className="w-3.5 h-3.5" />
                  </button>
                </div>
              )
            )}
          </div>
        )}

        {/* Fast / Smart reply mode */}
        <div className="flex">
          <div className="inline-flex p-1 rounded-full ios-glass-strong" role="group" aria-label="Reply mode">
            {REPLY_MODE_OPTIONS.map(({ id, label, hint, icon: Icon }) => {
              const selected = replyMode === id;
              return (
                <button
                  key={id}
                  type="button"
                  onClick={() => onReplyModeChange(id)}
                  aria-pressed={selected}
                  title={hint}
                  className={`min-h-[36px] px-3.5 rounded-full inline-flex items-center gap-1.5 text-xs font-semibold transition-colors ${
                    selected
                      ? 'bg-[#0068D9] text-white dark:bg-[#38A0FF] dark:text-[#001D3D]'
                      : 'text-[#445368] dark:text-[#BAC8DC] hover:bg-black/5 dark:hover:bg-white/10'
                  }`}
                >
                  <Icon className="w-3.5 h-3.5" aria-hidden="true" />
                  <span>{label}</span>
                </button>
              );
            })}
          </div>
        </div>

        {/* Floating iOS Frosted Glass Input Capsule */}
        <div className="flex items-end gap-1.5 p-1.5 rounded-[28px] ios-glass-strong focus-within:ring-2 focus-within:ring-[#007AFF]/35 dark:focus-within:ring-[#4EA8FF]/40 transition-all">
          <button
            type="button"
            onClick={onOpenAttachmentSheet}
            disabled={isStreaming}
            className="min-w-[44px] min-h-[44px] rounded-full flex items-center justify-center text-[#445368] dark:text-[#BAC8DC] hover:bg-black/5 dark:hover:bg-white/10 disabled:opacity-40 transition-colors shrink-0"
            aria-label="Attach photo or PDF"
            title="Attach photo or PDF"
          >
            <Plus className="w-5 h-5" />
          </button>

          <textarea
            ref={textareaRef}
            rows={1}
            value={draftText}
            onChange={(e) => onDraftChange(e.target.value)}
            onKeyDown={handleKeyDown}
            placeholder="Message Doves AI…"
            className="flex-1 min-w-0 py-2.5 px-1 bg-transparent text-[15px] leading-6 text-[#0E1420] dark:text-[#F2F6FC] placeholder:text-[#66758A] dark:placeholder:text-[#8A99B0] focus:outline-none resize-none max-h-[104px] overflow-y-auto"
          />

          <button
            type="button"
            onClick={onToggleVoice}
            disabled={isStreaming}
            className={`min-w-[44px] min-h-[44px] rounded-full flex items-center justify-center transition-colors shrink-0 disabled:opacity-40 ${
              isListening
                ? 'bg-[#D93025] text-white dark:bg-[#FF8A80] dark:text-[#690005]'
                : 'text-[#445368] dark:text-[#BAC8DC] hover:bg-black/5 dark:hover:bg-white/10'
            }`}
            aria-label={isListening ? 'Stop voice input' : 'Start voice input'}
            title={isListening ? 'Stop listening' : 'Voice input'}
          >
            {isListening ? (
              <MicOff className="w-5 h-5" />
            ) : (
              <Mic className="w-5 h-5" />
            )}
          </button>

          <button
            type="button"
            onClick={onSend}
            disabled={!canSend}
            className={`min-w-[44px] min-h-[44px] rounded-full flex items-center justify-center transition-all shrink-0 ${
              canSend
                ? 'bg-[#007AFF] text-white dark:bg-[#38A0FF] dark:text-[#001D3D] shadow-[0_6px_18px_-6px_rgba(0,122,255,0.7)] hover:opacity-95 active:scale-95'
                : 'bg-[#007AFF]/20 text-[#007AFF]/50 dark:bg-white/10 dark:text-white/35 cursor-not-allowed'
            }`}
            aria-label="Send message"
            title="Send"
          >
            <ArrowUp className="w-5 h-5" />
          </button>
        </div>
      </div>
    </div>
  );
}
