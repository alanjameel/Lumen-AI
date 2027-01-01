import 'dotenv/config';
import express, { type NextFunction, type Request, type Response } from 'express';
import fs from 'fs';
import path from 'path';
import { fileURLToPath } from 'url';
import zlib from 'zlib';
import { GoogleGenAI } from '@google/genai';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const PORT = Number(process.env.PORT) || 3000;
const MAX_PDF_BYTES = 15 * 1024 * 1024; // 15 MB cap before base64 expansion
const MAX_IMAGE_BYTES = 5 * 1024 * 1024; // 5 MB cap after client compression
const ALLOWED_IMAGE_MIMES = new Set(['image/jpeg', 'image/png', 'image/webp', 'image/gif']);

// Usage limits that protect the Gemini key. Override with environment variables.
function envLimit(name: string, fallback: number): number {
  const value = Number(process.env[name]);
  return Number.isFinite(value) && value > 0 ? Math.floor(value) : fallback;
}
const LIMIT_PER_MINUTE = envLimit('CHAT_LIMIT_PER_MINUTE', 15); // per visitor (IP)
const LIMIT_PER_DAY = envLimit('CHAT_LIMIT_PER_DAY', 200); // per visitor (IP)
const LIMIT_TOTAL_PER_DAY = envLimit('CHAT_LIMIT_TOTAL_PER_DAY', 1000); // everyone together

// Stop waiting when Gemini sends nothing for this long, and show an error instead
const AI_IDLE_TIMEOUT_MS = envLimit('AI_IDLE_TIMEOUT_MS', 45_000);

// When Smart does not start answering in time, Fast answers instead
const SMART_START_TIMEOUT_MS = envLimit('SMART_START_TIMEOUT_MS', 10_000);
// Smart is working but has no text yet, or is still reading an attached file
const SMART_THINKING_TIMEOUT_MS = envLimit('SMART_THINKING_TIMEOUT_MS', 20_000);
// After Smart fails, go straight to Fast for this long instead of waiting every time
const SMART_PAUSE_MS = envLimit('SMART_PAUSE_MS', 5 * 60_000);
const FAST_BACKUP_NOTE = '_Smart is busy right now, so Fast answered._';

const TOO_SLOW_MESSAGE = 'The AI took too long to answer. Please tap Retry.';

let smartPausedUntil = 0;
let lastSmartProblem: { reason: 'limit' | 'timeout' | 'error'; at: string } | null = null;

const DAY_MS = 24 * 60 * 60 * 1000;
const MINUTE_MS = 60 * 1000;
interface VisitorUsage {
  minuteStart: number;
  minuteCount: number;
  dayCount: number;
}
let usageDay = 0;
let totalToday = 0;
const visitorUsage = new Map<string, VisitorUsage>();

/** Counts one chat request. Returns an error message when a limit is reached. */
function checkChatLimit(ip: string): string | null {
  const now = Date.now();
  const day = Math.floor(now / DAY_MS);
  if (day !== usageDay) {
    usageDay = day;
    totalToday = 0;
    visitorUsage.clear();
  }

  if (totalToday >= LIMIT_TOTAL_PER_DAY) {
    return 'Lumen AI has reached its limit for today. Please try again tomorrow.';
  }

  const usage = visitorUsage.get(ip) ?? { minuteStart: now, minuteCount: 0, dayCount: 0 };
  if (now - usage.minuteStart >= MINUTE_MS) {
    usage.minuteStart = now;
    usage.minuteCount = 0;
  }
  if (usage.dayCount >= LIMIT_PER_DAY) {
    return 'You have reached your message limit for today. Please try again tomorrow.';
  }
  if (usage.minuteCount >= LIMIT_PER_MINUTE) {
    return 'Too many messages at once. Please wait a minute and retry.';
  }

  usage.minuteCount += 1;
  usage.dayCount += 1;
  totalToday += 1;
  visitorUsage.set(ip, usage);
  return null;
}

interface IncomingAttachment {
  type: 'image' | 'pdf';
  name: string;
  mimeType: string;
  sizeBytes: number;
  data?: string; // base64 without data: prefix
}

interface IncomingMessage {
  role: 'user' | 'assistant';
  text: string;
  attachments?: IncomingAttachment[];
}

interface ChatStreamBody {
  messages: IncomingMessage[];
  systemInstruction?: string;
  mode?: 'fast' | 'smart';
}

// Fast: quick everyday chat. Smart: stronger model for hard questions.
const REPLY_MODES = {
  fast: { model: 'gemini-3.5-flash-lite', thinking_level: 'minimal' },
  smart: { model: 'gemini-4-hydrogen', thinking_level: 'low' },
} as const;

type InteractionContentBlock =
  | { type: 'text'; text: string }
  | { type: 'image'; mime_type: string; data: string }
  | { type: 'document'; mime_type: 'application/pdf'; data: string };

type InteractionStepInput =
  | { type: 'user_input'; content: InteractionContentBlock[] }
  | { type: 'model_output'; content: { type: 'text'; text: string }[] };

function getGeminiClient(): GoogleGenAI {
  const apiKey = process.env.GEMINI_API_KEY;
  if (!apiKey) {
    throw new Error('GEMINI_API_KEY is not configured on the server.');
  }
  return new GoogleGenAI({
    apiKey,
    httpOptions: {
      headers: {
        'User-Agent': 'aistudio-build',
      },
    },
  });
}

function estimateBase64Bytes(base64: string): number {
  const cleaned = base64.replace(/\s+/g, '');
  const padding = cleaned.endsWith('==') ? 2 : cleaned.endsWith('=') ? 1 : 0;
  return Math.floor((cleaned.length * 3) / 4) - padding;
}

function buildInteractionInput(messages: IncomingMessage[]): InteractionStepInput[] {
  const steps: InteractionStepInput[] = [];

  for (const msg of messages) {
    if (msg.role === 'user') {
      const blocks: InteractionContentBlock[] = [];

      if (Array.isArray(msg.attachments)) {
        for (const att of msg.attachments.slice(0, 6)) {
          if (att.data && typeof att.data === 'string' && att.data.length > 0) {
            const decodedBytes = estimateBase64Bytes(att.data);
            if (att.type === 'pdf') {
              if (decodedBytes > MAX_PDF_BYTES) {
                throw new Error(
                  `PDF "${att.name}" exceeds the 15 MB inline upload limit.`
                );
              }
              blocks.push({
                type: 'document',
                mime_type: 'application/pdf',
                data: att.data,
              });
            } else if (att.type === 'image') {
              if (decodedBytes > MAX_IMAGE_BYTES) {
                throw new Error(
                  `Image "${att.name}" is too large after compression.`
                );
              }
              const safeMime = ALLOWED_IMAGE_MIMES.has(att.mimeType)
                ? att.mimeType
                : 'image/jpeg';
              blocks.push({
                type: 'image',
                mime_type: safeMime,
                data: att.data,
              });
            }
          } else {
            // Historical attachment whose binary payload was not retained
            blocks.push({
              type: 'text',
              text: `[Previously attached ${att.type === 'pdf' ? 'PDF' : 'image'}: ${att.name}]`,
            });
          }
        }
      }

      const trimmedText = (msg.text || '').trim();
      if (trimmedText.length > 0) {
        blocks.push({ type: 'text', text: trimmedText });
      } else if (blocks.length > 0) {
        blocks.push({
          type: 'text',
          text: 'Please analyze the attached file(s) and help me understand the key details.',
        });
      }

      if (blocks.length > 0) {
        steps.push({ type: 'user_input', content: blocks });
      }
    } else if (msg.role === 'assistant') {
      // The backup note is for the reader, not part of the conversation
      const trimmedText = (msg.text || '').replace(FAST_BACKUP_NOTE, '').trim();
      if (trimmedText.length > 0) {
        steps.push({
          type: 'model_output',
          content: [{ type: 'text', text: trimmedText }],
        });
      }
    }
  }

  return steps;
}

function formatGeminiError(err: unknown): { status: number; message: string } {
  const raw = err instanceof Error ? err.message : String(err);
  if (raw.includes('GEMINI_API_KEY') || raw.includes('API_KEY_INVALID') || raw.includes('PERMISSION_DENIED')) {
    return {
      status: 403,
      message: 'API authentication failed. Please check your Gemini API key in Settings > Secrets.',
    };
  }
  if (raw.includes('RESOURCE_EXHAUSTED') || raw.includes('429')) {
    return {
      status: 429,
      message: 'Rate limit or quota reached. Please wait a moment and retry.',
    };
  }
  if (raw.includes('exceeds the 15 MB') || raw.includes('too large')) {
    return { status: 413, message: raw };
  }
  return {
    status: 500,
    message: raw || 'Unable to generate a response right now. Please retry.',
  };
}

function crc32(buf: Buffer): number {
  let c = 0xffffffff;
  for (let i = 0; i < buf.length; i++) {
    c ^= buf[i];
    for (let k = 0; k < 8; k++) {
      c = (c >>> 1) ^ (0xedb88320 & -(c & 1));
    }
  }
  return (c ^ 0xffffffff) >>> 0;
}

function buildZipFromDir(rootDir: string, zipPrefix: string): Buffer {
  const files: { relPath: string; content: Buffer }[] = [];

  const walk = (dir: string) => {
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      const full = path.join(dir, entry.name);
      if (entry.isDirectory()) {
        walk(full);
      } else if (entry.isFile()) {
        const rel = path
          .relative(rootDir, full)
          .split(path.sep)
          .join('/');
        files.push({
          relPath: `${zipPrefix}/${rel}`,
          content: fs.readFileSync(full),
        });
      }
    }
  };
  walk(rootDir);

  const localParts: Buffer[] = [];
  const centralParts: Buffer[] = [];
  let offset = 0;

  for (const file of files) {
    const nameBuf = Buffer.from(file.relPath, 'utf8');
    const compressed = zlib.deflateRawSync(file.content);
    const checksum = crc32(file.content);

    const localHeader = Buffer.alloc(30);
    localHeader.writeUInt32LE(0x04034b50, 0);
    localHeader.writeUInt16LE(20, 4);
    localHeader.writeUInt16LE(0x0800, 6);
    localHeader.writeUInt16LE(8, 8);
    localHeader.writeUInt16LE(0, 10);
    localHeader.writeUInt16LE(0, 12);
    localHeader.writeUInt32LE(checksum, 14);
    localHeader.writeUInt32LE(compressed.length, 18);
    localHeader.writeUInt32LE(file.content.length, 22);
    localHeader.writeUInt16LE(nameBuf.length, 26);
    localHeader.writeUInt16LE(0, 28);

    localParts.push(localHeader, nameBuf, compressed);

    const centralHeader = Buffer.alloc(46);
    centralHeader.writeUInt32LE(0x02014b50, 0);
    centralHeader.writeUInt16LE(20, 4);
    centralHeader.writeUInt16LE(20, 6);
    centralHeader.writeUInt16LE(0x0800, 8);
    centralHeader.writeUInt16LE(8, 10);
    centralHeader.writeUInt16LE(0, 12);
    centralHeader.writeUInt16LE(0, 14);
    centralHeader.writeUInt32LE(checksum, 16);
    centralHeader.writeUInt32LE(compressed.length, 20);
    centralHeader.writeUInt32LE(file.content.length, 24);
    centralHeader.writeUInt16LE(nameBuf.length, 28);
    centralHeader.writeUInt16LE(0, 30);
    centralHeader.writeUInt16LE(0, 32);
    centralHeader.writeUInt16LE(0, 34);
    centralHeader.writeUInt16LE(0, 36);
    centralHeader.writeUInt32LE(0, 38);
    centralHeader.writeUInt32LE(offset, 42);

    centralParts.push(centralHeader, nameBuf);
    offset += localHeader.length + nameBuf.length + compressed.length;
  }

  const centralDir = Buffer.concat(centralParts);
  const eocd = Buffer.alloc(22);
  eocd.writeUInt32LE(0x06054b50, 0);
  eocd.writeUInt16LE(0, 4);
  eocd.writeUInt16LE(0, 6);
  eocd.writeUInt16LE(files.length, 8);
  eocd.writeUInt16LE(files.length, 10);
  eocd.writeUInt32LE(centralDir.length, 12);
  eocd.writeUInt32LE(offset, 16);
  eocd.writeUInt16LE(0, 20);

  return Buffer.concat([...localParts, centralDir, eocd]);
}

async function startServer() {
  const app = express();
  // Cloud Run adds the real visitor IP as the last X-Forwarded-For entry
  app.set('trust proxy', 1);

  // Runs before the body is read, so blocked requests stay cheap
  app.post('/api/chat/stream', (req: Request, res: Response, next: NextFunction) => {
    const limitMessage = checkChatLimit(req.ip ?? 'unknown');
    if (limitMessage) {
      res.status(429).json({ error: limitMessage });
      return;
    }
    next();
  });

  app.use(express.json({ limit: '25mb' }));

  app.get('/api/health', (_req: Request, res: Response) => {
    res.json({ status: 'ok', models: REPLY_MODES, smartBackup: true, appSignIn: true, lastSmartProblem });
  });

  app.get('/api/android-project.zip', (_req: Request, res: Response) => {
    const androidDir = path.resolve(__dirname, 'android-app');
    if (!fs.existsSync(androidDir)) {
      res.status(404).json({ error: 'Android project files not found.' });
      return;
    }
    try {
      const zipBuffer = buildZipFromDir(androidDir, 'LumenAI-Android');
      res.setHeader('Content-Type', 'application/zip');
      res.setHeader(
        'Content-Disposition',
        'attachment; filename="LumenAI-Android-Studio.zip"'
      );
      res.send(zipBuffer);
    } catch (err) {
      console.error('Failed to bundle Android project:', err);
      res.status(500).json({ error: 'Could not bundle Android project.' });
    }
  });

  app.post('/api/chat/stream', async (req: Request, res: Response) => {
    const body = req.body as ChatStreamBody | undefined;
    if (!body || !Array.isArray(body.messages) || body.messages.length === 0) {
      res.status(400).json({ error: 'At least one message is required.' });
      return;
    }

    let interactionInput: InteractionStepInput[];
    try {
      interactionInput = buildInteractionInput(body.messages.slice(-24));
      if (interactionInput.length === 0) {
        res.status(400).json({ error: 'Message content cannot be empty.' });
        return;
      }
    } catch (validationErr) {
      const formatted = formatGeminiError(validationErr);
      res.status(formatted.status).json({ error: formatted.message });
      return;
    }

    const systemInstruction =
      typeof body.systemInstruction === 'string' && body.systemInstruction.trim().length > 0
        ? body.systemInstruction.trim().slice(0, 4000)
        : 'You are Lumen AI, a helpful, concise, and clear AI assistant. Format responses with clean Markdown when useful, use code blocks with language tags for code, and answer questions about attached images and PDF documents thoroughly.';

    res.setHeader('Content-Type', 'text/event-stream; charset=utf-8');
    res.setHeader('Cache-Control', 'no-cache, no-transform');
    res.setHeader('Connection', 'keep-alive');
    res.setHeader('X-Accel-Buffering', 'no');
    res.flushHeaders();

    let clientClosed = false;
    let currentRequest: AbortController | undefined;
    res.on('close', () => {
      clientClosed = true;
      currentRequest?.abort(); // Stop using quota when the user taps Stop or leaves
    });

    const writeEvent = (payload: Record<string, unknown>) => {
      if (!clientClosed && !res.writableEnded) {
        res.write(`data: ${JSON.stringify(payload)}\n\n`);
      }
    };

    const hasFile = interactionInput.some(
      (step) => step.type === 'user_input' && step.content.some((block) => block.type !== 'text')
    );
    let wroteText = false;

    /** Streams one model's answer to the user. Throws when the model fails or is too slow. */
    const streamReply = async (modeName: keyof typeof REPLY_MODES, prefix = '') => {
      const { model, thinking_level } = REPLY_MODES[modeName];
      const isSmart = modeName === 'smart';
      const aiRequest = new AbortController();
      currentRequest = aiRequest;
      // The library does not always notice an abort, so the wait also ends on its own
      const aborted = new Promise<never>((_resolve, reject) => {
        aiRequest.signal.addEventListener('abort', () => reject(new Error('Request aborted.')), {
          once: true,
        });
      });
      aborted.catch(() => undefined);

      let timedOut = false;
      let idleTimer: NodeJS.Timeout | undefined;
      const restartIdleTimer = (waitMs: number) => {
        clearTimeout(idleTimer);
        idleTimer = setTimeout(() => {
          timedOut = true;
          aiRequest.abort();
        }, waitMs);
      };

      try {
        const ai = getGeminiClient();
        restartIdleTimer(
          !isSmart
            ? AI_IDLE_TIMEOUT_MS
            : hasFile
              ? SMART_THINKING_TIMEOUT_MS
              : SMART_START_TIMEOUT_MS
        );
        const pendingStream = ai.interactions.create(
          {
            model,
            input: interactionInput as never,
            system_instruction: systemInstruction,
            // Without this, the smart model thinks at "high", which makes simple replies slow
            generation_config: { thinking_level },
            stream: true,
            store: false,
          },
          // Smart has Fast as its backup, so it does not need slow retries
          { signal: aiRequest.signal, maxRetries: isSmart ? 0 : 2 }
        );
        pendingStream.catch(() => undefined);
        const stream = await Promise.race([pendingStream, aborted]);
        const events = stream[Symbol.asyncIterator]();

        while (!clientClosed) {
          const pendingEvent = events.next();
          pendingEvent.catch(() => undefined);
          const next = await Promise.race([pendingEvent, aborted]);
          if (next.done) {
            break;
          }
          const event = next.value;
          if (
            event.event_type === 'step.delta' &&
            event.delta &&
            event.delta.type === 'text' &&
            event.delta.text
          ) {
            writeEvent({ type: 'delta', text: wroteText ? event.delta.text : prefix + event.delta.text });
            wroteText = true;
          }
          restartIdleTimer(isSmart && !wroteText ? SMART_THINKING_TIMEOUT_MS : AI_IDLE_TIMEOUT_MS);
        }
        if (isSmart && !wroteText && !clientClosed) {
          throw new Error('Smart returned an empty answer.');
        }
      } catch (err) {
        throw timedOut ? new Error(TOO_SLOW_MESSAGE) : err;
      } finally {
        clearTimeout(idleTimer);
      }
    };

    try {
      const wantsSmart = body.mode !== 'fast'; // Older app versions send no mode
      let useFast = !wantsSmart || Date.now() < smartPausedUntil;
      let smartFailed = false;

      if (!useFast) {
        try {
          await streamReply('smart');
          lastSmartProblem = null;
        } catch (err) {
          // Once part of the answer is on screen, switching models would mix two answers
          if (clientClosed || wroteText) {
            throw err;
          }
          const message = err instanceof Error ? err.message : String(err);
          console.error('Smart failed, using Fast instead:', err);
          lastSmartProblem = {
            reason:
              message === TOO_SLOW_MESSAGE
                ? 'timeout'
                : formatGeminiError(err).status === 429
                  ? 'limit'
                  : 'error',
            at: new Date().toISOString(),
          };
          smartFailed = true;
          useFast = true;
        }
      }

      if (useFast) {
        await streamReply('fast', wantsSmart ? `${FAST_BACKUP_NOTE}\n\n` : '');
        // Fast could answer the same message, so the problem was Smart itself
        if (smartFailed && wroteText) {
          smartPausedUntil = Date.now() + SMART_PAUSE_MS;
        }
      }

      writeEvent({ type: 'done' });
    } catch (err) {
      if (!clientClosed) {
        console.error('Gemini streaming error:', err);
        writeEvent({ type: 'error', message: formatGeminiError(err).message });
      }
    } finally {
      if (!res.writableEnded) {
        res.end();
      }
    }
  });

  if (process.env.NODE_ENV !== 'production') {
    const { createServer: createViteServer } = await import('vite');
    const vite = await createViteServer({
      server: {
        middlewareMode: true,
        hmr: false,
        ws: false,
      },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distPath = path.resolve(__dirname, 'dist');
    app.use(express.static(distPath));
    // Google sign-in page for the Android app (src/services/appSignIn.ts)
    app.get('/api/app-sign-in', (_req: Request, res: Response) => {
      res.setHeader('Cache-Control', 'no-store');
      res.sendFile(path.join(distPath, 'index.html'));
    });
    app.get('/{*splat}', (_req: Request, res: Response) => {
      res.sendFile(path.join(distPath, 'index.html'));
    });
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`Server listening on http://0.0.0.0:${PORT}`);
  });
}

startServer().catch((err) => {
  console.error('Failed to start server:', err);
  process.exit(1);
});
