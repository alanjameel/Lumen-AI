/**
 * Dedicated Text-to-Speech manager with Markdown stripping,
 * per-message utterance tracking, speech rate control, and clean lifecycle shutdown.
 */

export function stripMarkdownForSpeech(markdown: string): string {
  return markdown
    // Replace fenced code blocks with a brief spoken cue
    .replace(/```[\s\S]*?```/g, ' Code snippet omitted. ')
    // Inline code backticks -> keep inner text
    .replace(/`([^`]+)`/g, '$1')
    // Images ![alt](url) -> alt
    .replace(/!\[([^\]]*)\]\([^)]+\)/g, '$1')
    // Links [label](url) -> label
    .replace(/\[([^\]]+)\]\([^)]+\)/g, '$1')
    // Raw URLs
    .replace(/https?:\/\/\S+/g, '')
    // Headings ### Title -> Title
    .replace(/^#{1,6}\s+/gm, '')
    // Blockquotes
    .replace(/^>\s?/gm, '')
    // Bold / italics / strikethrough markers
    .replace(/(\*\*|__)(.*?)\1/g, '$2')
    .replace(/(\*|_)(.*?)\1/g, '$2')
    .replace(/~~(.*?)~~/g, '$1')
    // Bullet and numbered list prefixes
    .replace(/^\s*[-*+]\s+/gm, '')
    .replace(/^\s*\d+\.\s+/gm, '')
    // Horizontal rules & table pipes
    .replace(/^[-*_]{3,}$/gm, ' ')
    .replace(/\|/g, ' ')
    // Collapse whitespace
    .replace(/\n{2,}/g, '. ')
    .replace(/\s+/g, ' ')
    .trim();
}

export class TtsManager {
  private currentMessageId: string | null = null;
  private listener: ((speakingId: string | null) => void) | null = null;

  public isSupported(): boolean {
    return typeof window !== 'undefined' && 'speechSynthesis' in window;
  }

  public setStateListener(listener: (speakingId: string | null) => void): void {
    this.listener = listener;
  }

  public getSpeakingMessageId(): string | null {
    return this.currentMessageId;
  }

  public speak(messageId: string, rawMarkdown: string, rate = 1.0): boolean {
    if (!this.isSupported()) {
      return false;
    }

    // Tapping the active message stops playback
    if (this.currentMessageId === messageId) {
      this.stop();
      return true;
    }

    const cleanText = stripMarkdownForSpeech(rawMarkdown);
    if (!cleanText) {
      this.stop();
      return false;
    }

    // QUEUE_FLUSH equivalent: cancel any prior speech immediately
    window.speechSynthesis.cancel();

    const utterance = new SpeechSynthesisUtterance(cleanText);
    const clampedRate = Math.min(1.5, Math.max(0.75, rate));
    utterance.rate = clampedRate;
    utterance.pitch = 1.0;

    this.currentMessageId = messageId;
    this.listener?.(messageId);

    utterance.onend = () => {
      if (this.currentMessageId === messageId) {
        this.currentMessageId = null;
        this.listener?.(null);
      }
    };

    utterance.onerror = () => {
      if (this.currentMessageId === messageId) {
        this.currentMessageId = null;
        this.listener?.(null);
      }
    };

    window.speechSynthesis.speak(utterance);
    return true;
  }

  public stop(): void {
    if (this.isSupported()) {
      window.speechSynthesis.cancel();
    }
    if (this.currentMessageId !== null) {
      this.currentMessageId = null;
      this.listener?.(null);
    }
  }

  public shutdown(): void {
    this.stop();
    this.listener = null;
  }
}

export const ttsManager = new TtsManager();
