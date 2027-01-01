import React, { useEffect, useRef } from 'react';
import {
  ArrowUp,
  FileText,
  Mic,
  MicOff,
  Plus,
  Square,
  X,
} from 'lucide-react';
import type { PendingAttachment } from '../types/chat';
import { formatFileSize } from '../services/mediaUtils';

interface ChatComposerProps {
  draftText: string;
  onDraftChange: (text: string) => void;
  pendingAttachments: PendingAttachment[];
  onRemoveAttachment: (id: string) => void;
  onOpenAttachmentSheet: () => void;
  isListening: boolean;
  onToggleVoice: () => void;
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
    <div className="shrink-0 px-3 sm:px-6 pb-3 pt-2 bg-[#F6F8F6] dark:bg-[#111412]">
      <div className="max-w-3xl mx-auto space-y-2">
        {/* Stop Generating Action */}
        {isStreaming && (
          <div className="flex justify-center">
            <button
              type="button"
              onClick={onStopGenerating}
              className="min-h-[40px] px-4 rounded-full bg-white dark:bg-[#1C211E] border border-[#CFD8D1] dark:border-[#2F3732] text-xs font-medium text-[#1D2621] dark:text-[#E2EAE4] inline-flex items-center gap-2 shadow-xs hover:bg-[#EFF3EF] dark:hover:bg-[#252C28] transition-colors"
            >
              <Square className="w-3 h-3 fill-current text-[#BA1A1A] dark:text-[#FFB4AB]" />
              <span>Stop generating</span>
            </button>
          </div>
        )}

        {/* Active Voice Listening Indicator */}
        {isListening && (
          <div
            className="flex items-center justify-between gap-3 px-4 py-2 rounded-2xl bg-[#FCE8E6] dark:bg-[#411816] text-[#8C1D18] dark:text-[#FFDAD6]"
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
                  className="relative shrink-0 w-16 h-16 rounded-2xl overflow-hidden border border-[#C8D3CB] dark:border-[#303933] bg-[#E8EFEA] dark:bg-[#1E2420]"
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
                    className="absolute top-1 right-1 w-6 h-6 rounded-full bg-black/70 text-white flex items-center justify-center hover:bg-black/85 transition-colors"
                    aria-label={`Remove ${att.name}`}
                  >
                    <X className="w-3.5 h-3.5" />
                  </button>
                </div>
              ) : (
                <div
                  key={att.id}
                  className="shrink-0 flex items-center gap-2.5 pl-2.5 pr-1.5 py-2 rounded-2xl bg-white dark:bg-[#1C211E] border border-[#CFD8D1] dark:border-[#2F3732] max-w-[240px]"
                >
                  <div className="w-8 h-8 rounded-xl bg-[#FCE8E6] dark:bg-[#4E1B18] text-[#BA1A1A] dark:text-[#FFB4AB] flex items-center justify-center shrink-0">
                    <FileText className="w-4 h-4" />
                  </div>
                  <div className="min-w-0">
                    <p className="text-xs font-medium truncate text-[#181D1A] dark:text-[#E7ECE8]">
                      {att.name}
                    </p>
                    <p className="text-[11px] text-[#55635B] dark:text-[#95A39A] font-mono tabular-nums">
                      {formatFileSize(att.sizeBytes)}
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => onRemoveAttachment(att.id)}
                    className="w-7 h-7 rounded-full flex items-center justify-center text-[#55635B] dark:text-[#95A39A] hover:bg-[#E8EFEA] dark:hover:bg-[#28302B] shrink-0 transition-colors"
                    aria-label={`Remove ${att.name}`}
                  >
                    <X className="w-3.5 h-3.5" />
                  </button>
                </div>
              )
            )}
          </div>
        )}

        {/* Material 3 Input Bar */}
        <div className="flex items-end gap-1.5 p-1.5 rounded-[28px] bg-[#E8EFEA] dark:bg-[#212723] border border-[#D4DDD6] dark:border-[#2E3631] focus-within:border-[#1B5E4B] dark:focus-within:border-[#7BD9B3] transition-colors">
          <button
            type="button"
            onClick={onOpenAttachmentSheet}
            disabled={isStreaming}
            className="min-w-[44px] min-h-[44px] rounded-full flex items-center justify-center text-[#28352E] dark:text-[#C5D1C9] hover:bg-[#D8E2DB] dark:hover:bg-[#2D3530] disabled:opacity-40 transition-colors shrink-0"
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
            placeholder="Message Lumen…"
            className="flex-1 min-w-0 py-2.5 px-1 bg-transparent text-[15px] leading-6 text-[#141A17] dark:text-[#ECF1ED] placeholder:text-[#5F6E65] dark:placeholder:text-[#8A9890] focus:outline-none resize-none max-h-[104px] overflow-y-auto"
          />

          <button
            type="button"
            onClick={onToggleVoice}
            disabled={isStreaming}
            className={`min-w-[44px] min-h-[44px] rounded-full flex items-center justify-center transition-colors shrink-0 disabled:opacity-40 ${
              isListening
                ? 'bg-[#BA1A1A] text-white dark:bg-[#FFB4AB] dark:text-[#690005]'
                : 'text-[#28352E] dark:text-[#C5D1C9] hover:bg-[#D8E2DB] dark:hover:bg-[#2D3530]'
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
                ? 'bg-[#1B5E4B] text-white dark:bg-[#7BD9B3] dark:text-[#003828] hover:opacity-95 active:scale-95'
                : 'bg-[#D5DFD8] text-[#7D8A82] dark:bg-[#2C342F] dark:text-[#5E6A63] cursor-not-allowed'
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
