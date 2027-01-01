/**
 * Voice-to-Text input manager wrapping browser SpeechRecognition with
 * real-time partial transcript streaming and graceful error reporting.
 */

interface SpeechRecognitionAlternativeLike {
  transcript: string;
}

interface SpeechRecognitionResultLike {
  isFinal: boolean;
  0: SpeechRecognitionAlternativeLike;
}

interface SpeechRecognitionEventLike {
  resultIndex: number;
  results: {
    length: number;
    [index: number]: SpeechRecognitionResultLike;
  };
}

interface SpeechRecognitionErrorEventLike {
  error: string;
}

interface SpeechRecognitionInstance {
  continuous: boolean;
  interimResults: boolean;
  lang: string;
  onstart: (() => void) | null;
  onend: (() => void) | null;
  onerror: ((event: SpeechRecognitionErrorEventLike) => void) | null;
  onresult: ((event: SpeechRecognitionEventLike) => void) | null;
  start: () => void;
  stop: () => void;
  abort: () => void;
}

type SpeechRecognitionCtor = new () => SpeechRecognitionInstance;

function getSpeechRecognitionCtor(): SpeechRecognitionCtor | null {
  if (typeof window === 'undefined') return null;
  const w = window as unknown as {
    SpeechRecognition?: SpeechRecognitionCtor;
    webkitSpeechRecognition?: SpeechRecognitionCtor;
  };
  return w.SpeechRecognition ?? w.webkitSpeechRecognition ?? null;
}

export interface SpeechInputCallbacks {
  onTranscriptUpdate: (fullTranscript: string) => void;
  onListeningChange: (listening: boolean) => void;
  onError: (message: string) => void;
}

export class SpeechInputManager {
  private recognition: SpeechRecognitionInstance | null = null;
  private isListening = false;
  private basePrefix = '';
  private finalizedText = '';

  public isSupported(): boolean {
    return getSpeechRecognitionCtor() !== null;
  }

  public start(existingDraft: string, callbacks: SpeechInputCallbacks): void {
    const Ctor = getSpeechRecognitionCtor();
    if (!Ctor) {
      callbacks.onError(
        'Voice input is not supported in this browser. Try Chrome, Edge, or Safari.'
      );
      return;
    }

    this.stop();

    const recognition = new Ctor();
    recognition.continuous = true;
    recognition.interimResults = true;
    recognition.lang = navigator.language || 'en-US';

    this.basePrefix = existingDraft.trim().length > 0 ? `${existingDraft.trimEnd()} ` : '';
    this.finalizedText = '';

    recognition.onstart = () => {
      this.isListening = true;
      callbacks.onListeningChange(true);
    };

    recognition.onresult = (event) => {
      let interim = '';
      for (let i = event.resultIndex; i < event.results.length; i++) {
        const result = event.results[i];
        const piece = result[0]?.transcript ?? '';
        if (result.isFinal) {
          this.finalizedText += piece;
        } else {
          interim += piece;
        }
      }
      const combined = `${this.basePrefix}${this.finalizedText}${interim}`.trimStart();
      callbacks.onTranscriptUpdate(combined);
    };

    recognition.onerror = (event) => {
      this.isListening = false;
      callbacks.onListeningChange(false);

      switch (event.error) {
        case 'not-allowed':
        case 'service-not-allowed':
          callbacks.onError(
            'Microphone permission denied. Please allow microphone access to use voice input.'
          );
          break;
        case 'no-speech':
          callbacks.onError('No speech detected. Tap the microphone and try speaking again.');
          break;
        case 'audio-capture':
          callbacks.onError('No microphone found on this device.');
          break;
        case 'aborted':
          break;
        default:
          callbacks.onError('Voice recognition interrupted. Please try again.');
      }
    };

    recognition.onend = () => {
      this.isListening = false;
      callbacks.onListeningChange(false);
    };

    this.recognition = recognition;
    try {
      recognition.start();
    } catch {
      this.isListening = false;
      callbacks.onListeningChange(false);
      callbacks.onError('Could not start voice input. Please try again.');
    }
  }

  public stop(): void {
    if (this.recognition) {
      try {
        this.recognition.stop();
      } catch {
        // Ignore already-stopped error
      }
      this.recognition = null;
    }
    this.isListening = false;
  }

  public getIsListening(): boolean {
    return this.isListening;
  }
}

export const speechInputManager = new SpeechInputManager();
