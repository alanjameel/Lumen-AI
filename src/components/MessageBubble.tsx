import React, { useEffect, useState } from 'react';
import {
  AlertCircle,
  Check,
  Copy,
  FileText,
  Image as ImageIcon,
  RotateCcw,
  Square,
  Volume2,
} from 'lucide-react';
import type { AttachmentMeta, ChatMessage } from '../types/chat';
import { formatFileSize } from '../services/mediaUtils';
import { getLocalMediaPreview } from '../services/localMediaStore';
import { MarkdownRenderer } from './MarkdownRenderer';

interface AttachmentImageCardProps {
  attachment: AttachmentMeta;
  onOpenImage: (url: string, meta: AttachmentMeta) => void;
}

function AttachmentImageCard({ attachment, onOpenImage }: AttachmentImageCardProps) {
  const [src, setSrc] = useState<string | null>(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let active = true;
    getLocalMediaPreview(attachment.id).then((cached) => {
      if (active) {
        setSrc(cached);
      }
    });
    return () => {
      active = false;
    };
  }, [attachment.id]);

  if (!src || failed) {
    return (
      <div className="flex items-center gap-2.5 rounded-2xl bg-white/75 dark:bg-[#192822] border border-[#BBDAC9] dark:border-[#244E3F] px-3 py-2.5 max-w-[240px]">
        <div className="w-9 h-9 rounded-xl bg-[#CBEAD9] dark:bg-[#1B4A3A] flex items-center justify-center shrink-0">
          <ImageIcon className="w-4 h-4 text-[#1B5E4B] dark:text-[#7BD9B3]" />
        </div>
        <div className="min-w-0">
          <p className="text-xs font-medium truncate">{attachment.name}</p>
          <p className="text-[11px] opacity-75 font-mono tabular-nums">
            {formatFileSize(attachment.sizeBytes)}
          </p>
        </div>
      </div>
    );
  }

  return (
    <button
      type="button"
      onClick={() => onOpenImage(src, attachment)}
      className="group relative overflow-hidden rounded-2xl border border-[#B8D8C6] dark:border-[#235645] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#1B5E4B] dark:focus-visible:ring-[#7BD9B3]"
      aria-label={`View full-screen image ${attachment.name}`}
    >
      <img
        src={src}
        alt={attachment.name}
        referrerPolicy="no-referrer"
        onError={() => setFailed(true)}
        className="w-36 h-36 sm:w-44 sm:h-44 object-cover transition-transform duration-200 group-hover:scale-[1.03]"
      />
    </button>
  );
}

interface MessageBubbleProps {
  message: ChatMessage;
  isSpeaking: boolean;
  onToggleSpeak: (messageId: string, content: string) => void;
  onRetry: (messageId: string) => void;
  onOpenImage: (url: string, meta: AttachmentMeta) => void;
  onCopied: () => void;
}

export const MessageBubble = React.memo(function MessageBubble({
  message,
  isSpeaking,
  onToggleSpeak,
  onRetry,
  onOpenImage,
  onCopied,
}: MessageBubbleProps) {
  const [copied, setCopied] = useState(false);

  const handleCopy = async () => {
    const textToCopy = message.content.trim();
    if (!textToCopy) return;
    try {
      await navigator.clipboard.writeText(textToCopy);
      setCopied(true);
      onCopied();
      window.setTimeout(() => setCopied(false), 1800);
    } catch {
      // Ignore clipboard failure
    }
  };

  const isUser = message.role === 'user';
  const imageAttachments = message.attachments.filter((a) => a.type === 'image');
  const pdfAttachments = message.attachments.filter((a) => a.type === 'pdf');

  if (isUser) {
    return (
      <div className="flex flex-col items-end gap-1.5">
        <div className="max-w-[88%] sm:max-w-[78%] rounded-3xl rounded-br-lg bg-[#D3EFE0] dark:bg-[#124838] text-[#08291F] dark:text-[#DCF6E9] px-4 py-3 space-y-2.5">
          {imageAttachments.length > 0 && (
            <div className="flex flex-wrap gap-2">
              {imageAttachments.map((att) => (
                <AttachmentImageCard
                  key={att.id}
                  attachment={att}
                  onOpenImage={onOpenImage}
                />
              ))}
            </div>
          )}

          {pdfAttachments.length > 0 && (
            <div className="flex flex-col gap-1.5">
              {pdfAttachments.map((att) => (
                <div
                  key={att.id}
                  className="flex items-center gap-2.5 rounded-2xl bg-white/75 dark:bg-[#0C3529] border border-[#B7DAC7] dark:border-[#1E5D4A] px-3 py-2"
                >
                  <div className="w-9 h-9 rounded-xl bg-[#FCE8E6] dark:bg-[#4E1B18] flex items-center justify-center shrink-0">
                    <FileText className="w-4 h-4 text-[#BA1A1A] dark:text-[#FFB4AB]" />
                  </div>
                  <div className="min-w-0">
                    <p className="text-xs font-medium truncate text-[#0E291F] dark:text-[#E5F7EE]">
                      {att.name}
                    </p>
                    <p className="text-[11px] text-[#355A4B] dark:text-[#98C8B4] font-mono tabular-nums">
                      PDF · {formatFileSize(att.sizeBytes)}
                    </p>
                  </div>
                </div>
              ))}
            </div>
          )}

          {message.content.trim().length > 0 && (
            <p className="text-[15px] leading-[1.6] whitespace-pre-wrap break-words">
              {message.content}
            </p>
          )}
        </div>

        {message.content.trim().length > 0 && (
          <div className="flex items-center gap-1 pr-1">
            <button
              type="button"
              onClick={handleCopy}
              className="min-w-[36px] min-h-[36px] px-2 rounded-full inline-flex items-center gap-1 text-xs text-[#54625A] dark:text-[#96A59C] hover:bg-[#E6ECE7] dark:hover:bg-[#232925] transition-colors"
              aria-label="Copy message"
              title="Copy message"
            >
              {copied ? (
                <Check className="w-3.5 h-3.5 text-[#1B5E4B] dark:text-[#7BD9B3]" />
              ) : (
                <Copy className="w-3.5 h-3.5" />
              )}
              <span>{copied ? 'Copied' : 'Copy'}</span>
            </button>
          </div>
        )}
      </div>
    );
  }

  return (
    <div className="flex flex-col items-start gap-1.5">
      <div
        className={`max-w-[94%] sm:max-w-[86%] rounded-3xl rounded-bl-lg px-4 py-3.5 sm:px-5 sm:py-4 border transition-colors ${
          message.isError
            ? 'bg-[#FFF5F4] dark:bg-[#2A1717] border-[#F2C3BE] dark:border-[#5C2624]'
            : 'bg-white dark:bg-[#1C211E] border-[#DCE3DD] dark:border-[#2A312C]'
        }`}
      >
        {message.isError && (
          <div className="flex items-center gap-2 text-xs font-medium text-[#BA1A1A] dark:text-[#FFB4AB] mb-2">
            <AlertCircle className="w-4 h-4 shrink-0" />
            <span>Response interrupted</span>
          </div>
        )}

        {message.isStreaming && message.content.length === 0 ? (
          <div className="flex items-center gap-1.5 py-1.5" aria-label="Generating response">
            <span className="w-2 h-2 rounded-full bg-[#1B5E4B] dark:bg-[#7BD9B3] animate-bounce [animation-delay:-0.2s]" />
            <span className="w-2 h-2 rounded-full bg-[#1B5E4B] dark:bg-[#7BD9B3] animate-bounce [animation-delay:-0.1s]" />
            <span className="w-2 h-2 rounded-full bg-[#1B5E4B] dark:bg-[#7BD9B3] animate-bounce" />
          </div>
        ) : (
          <div>
            <MarkdownRenderer content={message.content} />
            {message.isStreaming && (
              <span
                className="inline-block w-1.5 h-4 ml-0.5 align-middle bg-[#1B5E4B] dark:bg-[#7BD9B3] animate-pulse rounded-xs"
                aria-hidden="true"
              />
            )}
          </div>
        )}
      </div>

      {!message.isStreaming && (
        <div className="flex items-center flex-wrap gap-1 pl-1">
          <button
            type="button"
            onClick={handleCopy}
            className="min-h-[38px] px-2.5 rounded-full inline-flex items-center gap-1.5 text-xs font-medium text-[#4D5B53] dark:text-[#9AA8A0] hover:bg-[#E6ECE7] dark:hover:bg-[#232925] transition-colors whitespace-nowrap shrink-0"
            aria-label="Copy AI response"
          >
            {copied ? (
              <Check className="w-3.5 h-3.5 text-[#1B5E4B] dark:text-[#7BD9B3]" />
            ) : (
              <Copy className="w-3.5 h-3.5" />
            )}
            <span>{copied ? 'Copied' : 'Copy'}</span>
          </button>

          {!message.isError && message.content.trim().length > 0 && (
            <button
              type="button"
              onClick={() => onToggleSpeak(message.id, message.content)}
              className={`min-h-[38px] px-2.5 rounded-full inline-flex items-center gap-1.5 text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
                isSpeaking
                  ? 'bg-[#D3EFE0] text-[#08291F] dark:bg-[#124838] dark:text-[#D6F5E6]'
                  : 'text-[#4D5B53] dark:text-[#9AA8A0] hover:bg-[#E6ECE7] dark:hover:bg-[#232925]'
              }`}
              aria-label={isSpeaking ? 'Stop reading aloud' : 'Read aloud'}
            >
              {isSpeaking ? (
                <>
                  <Square className="w-3 h-3 fill-current" />
                  <span>Stop</span>
                </>
              ) : (
                <>
                  <Volume2 className="w-3.5 h-3.5" />
                  <span>Read aloud</span>
                </>
              )}
            </button>
          )}

          {message.isError && (
            <button
              type="button"
              onClick={() => onRetry(message.id)}
              className="min-h-[38px] px-3 rounded-full inline-flex items-center gap-1.5 text-xs font-medium bg-[#FCE8E6] text-[#8C1D18] dark:bg-[#531D1A] dark:text-[#FFDAD6] hover:opacity-90 transition-opacity whitespace-nowrap shrink-0"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              <span>Retry</span>
            </button>
          )}
        </div>
      )}
    </div>
  );
});
