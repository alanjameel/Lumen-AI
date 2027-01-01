import { useEffect, useState } from 'react';
import { Download, Monitor, Moon, RefreshCw, RotateCcw, Sun, Trash2, Volume2, X } from 'lucide-react';
import {
  DEFAULT_SYSTEM_INSTRUCTION,
  type ThemeMode,
  type UserSettings,
} from '../types/chat';
import { ttsManager } from '../services/TtsManager';
import {
  checkWebAppUpdate,
  fetchLatestAndroidRelease,
  type LatestAndroidRelease,
} from '../services/appUpdates';

interface SettingsModalProps {
  open: boolean;
  settings: UserSettings;
  onClose: () => void;
  onSave: (patch: Partial<UserSettings>) => void;
  onRequestClearHistory: () => void;
}

export function SettingsModal({
  open,
  settings,
  onClose,
  onSave,
  onRequestClearHistory,
}: SettingsModalProps) {
  const [instructionDraft, setInstructionDraft] = useState(settings.systemInstruction);
  const [checkingUpdate, setCheckingUpdate] = useState(false);
  const [updateNote, setUpdateNote] = useState<string | null>(null);
  const [latestApk, setLatestApk] = useState<LatestAndroidRelease | null>(null);

  useEffect(() => {
    if (open) {
      setInstructionDraft(settings.systemInstruction);
      setUpdateNote(null);
    }
  }, [open, settings.systemInstruction]);

  const handleCheckUpdates = async () => {
    setCheckingUpdate(true);
    setUpdateNote('Checking for updates…');
    try {
      const [webStatus, release] = await Promise.all([
        checkWebAppUpdate().catch(() => 'unavailable' as const),
        fetchLatestAndroidRelease().catch(() => null),
      ]);
      setLatestApk(release);
      if (webStatus === 'updated') {
        setUpdateNote('New version downloaded — reloading…');
        setTimeout(() => window.location.reload(), 600);
        return;
      }
      if (release) {
        setUpdateNote(`Latest Android APK ready: ${release.tagName}`);
      } else {
        setUpdateNote('You are on the latest version.');
      }
    } finally {
      setCheckingUpdate(false);
    }
  };

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [open, onClose]);

  if (!open) return null;

  const handleSaveInstructions = () => {
    onSave({ systemInstruction: instructionDraft.trim().slice(0, 4000) });
  };

  const handleTestVoice = () => {
    ttsManager.speak(
      'settings_voice_preview',
      'Hello! This is how your assistant responses sound at this speech rate.',
      settings.speechRate
    );
  };

  const themeOptions: { value: ThemeMode; label: string; icon: typeof Sun }[] = [
    { value: 'system', label: 'System', icon: Monitor },
    { value: 'light', label: 'Light', icon: Sun },
    { value: 'dark', label: 'Dark', icon: Moon },
  ];

  return (
    <div
      className="fixed inset-0 z-40 flex items-end sm:items-center justify-center sm:p-4 bg-black/45 backdrop-blur-[2px]"
      role="dialog"
      aria-modal="true"
      aria-labelledby="settings-modal-title"
      onClick={onClose}
    >
      <div
        className="w-full sm:max-w-lg max-h-[90vh] flex flex-col rounded-t-3xl sm:rounded-3xl bg-white dark:bg-[#1C211E] border border-[#DCE3DD] dark:border-[#2A312C] shadow-2xl overflow-hidden"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Header */}
        <div className="flex items-center justify-between px-6 py-4 border-b border-[#E5ECE6] dark:border-[#282F2A]">
          <h2
            id="settings-modal-title"
            className="font-display text-lg font-semibold text-[#151B17] dark:text-[#EDF2EE]"
          >
            Settings
          </h2>
          <button
            type="button"
            onClick={onClose}
            className="min-w-[44px] min-h-[44px] -mr-2 rounded-full flex items-center justify-center text-[#4B5850] dark:text-[#9AA8A0] hover:bg-[#EBF0EC] dark:hover:bg-[#262D28] transition-colors"
            aria-label="Close settings"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Body */}
        <div className="flex-1 overflow-y-auto p-6 space-y-6">
          {/* System Instructions */}
          <section className="space-y-2.5">
            <div className="flex items-center justify-between gap-2">
              <label
                htmlFor="system-instruction-input"
                className="text-sm font-medium text-[#181D1A] dark:text-[#E7ECE8]"
              >
                System instructions
              </label>
              <button
                type="button"
                onClick={() => {
                  setInstructionDraft(DEFAULT_SYSTEM_INSTRUCTION);
                  onSave({ systemInstruction: DEFAULT_SYSTEM_INSTRUCTION });
                }}
                className="inline-flex items-center gap-1 text-xs font-medium text-[#1B5E4B] dark:text-[#7BD9B3] hover:underline"
              >
                <RotateCcw className="w-3 h-3" />
                <span>Reset default</span>
              </button>
            </div>
            <p className="text-xs text-[#55635B] dark:text-[#95A39A]">
              Customize your assistant&apos;s persona, tone, and formatting style.
            </p>
            <textarea
              id="system-instruction-input"
              rows={4}
              maxLength={4000}
              value={instructionDraft}
              onChange={(e) => setInstructionDraft(e.target.value)}
              onBlur={handleSaveInstructions}
              placeholder="e.g., Be concise, answer like a senior Android engineer, and show Kotlin examples."
              className="w-full rounded-2xl px-3.5 py-3 text-sm leading-relaxed bg-[#F4F7F4] dark:bg-[#131715] text-[#181D1A] dark:text-[#E4EAE6] border border-[#D4DDD6] dark:border-[#2C342F] focus:outline-none focus:border-[#1B5E4B] dark:focus:border-[#7BD9B3] resize-none"
            />
          </section>

          <hr className="border-[#E5ECE6] dark:border-[#282F2A]" />

          {/* Voice & Text-to-Speech */}
          <section className="space-y-4">
            <h3 className="text-sm font-medium text-[#181D1A] dark:text-[#E7ECE8]">
              Text-to-speech playback
            </h3>

            {/* Auto-read toggle */}
            <div className="flex items-center justify-between gap-4">
              <div className="min-w-0">
                <p className="text-sm font-medium text-[#1D2420] dark:text-[#E0E6E2]">
                  Auto-read AI responses
                </p>
                <p className="text-xs text-[#55635B] dark:text-[#95A39A]">
                  Read each assistant reply aloud automatically when generation completes
                </p>
              </div>
              <button
                type="button"
                role="switch"
                aria-checked={settings.autoReadResponses}
                onClick={() =>
                  onSave({ autoReadResponses: !settings.autoReadResponses })
                }
                className={`relative inline-flex h-8 w-14 shrink-0 cursor-pointer items-center rounded-full border-2 transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#1B5E4B] dark:focus-visible:ring-[#7BD9B3] ${
                  settings.autoReadResponses
                    ? 'bg-[#1B5E4B] border-[#1B5E4B] dark:bg-[#7BD9B3] dark:border-[#7BD9B3]'
                    : 'bg-[#DDE4DE] border-[#78847C] dark:bg-[#2A312C] dark:border-[#6F7B73]'
                }`}
              >
                <span
                  className={`inline-block rounded-full transition-transform ${
                    settings.autoReadResponses
                      ? 'h-5 w-5 translate-x-7 bg-white dark:bg-[#003828]'
                      : 'h-4 w-4 translate-x-1 bg-[#5D6A62] dark:bg-[#9AA8A0]'
                  }`}
                />
              </button>
            </div>

            {/* Speech rate slider */}
            <div className="space-y-2">
              <div className="flex items-center justify-between">
                <label
                  htmlFor="speech-rate-slider"
                  className="text-sm font-medium text-[#1D2420] dark:text-[#E0E6E2]"
                >
                  Speech rate
                </label>
                <div className="flex items-center gap-2">
                  <span className="font-mono text-xs font-medium tabular-nums text-[#1B5E4B] dark:text-[#7BD9B3]">
                    {settings.speechRate.toFixed(2)}×
                  </span>
                  <button
                    type="button"
                    onClick={handleTestVoice}
                    className="min-h-[32px] px-2.5 rounded-full inline-flex items-center gap-1 text-xs font-medium bg-[#E8EFEA] dark:bg-[#252C28] text-[#1D2A23] dark:text-[#D5DFD8] hover:opacity-90 transition-opacity"
                  >
                    <Volume2 className="w-3.5 h-3.5" />
                    <span>Test</span>
                  </button>
                </div>
              </div>
              <input
                id="speech-rate-slider"
                type="range"
                min={0.75}
                max={1.5}
                step={0.05}
                value={settings.speechRate}
                onChange={(e) =>
                  onSave({ speechRate: parseFloat(e.target.value) })
                }
                className="w-full accent-[#1B5E4B] dark:accent-[#7BD9B3] cursor-pointer"
              />
              <div className="flex justify-between text-[11px] font-mono tabular-nums text-[#5D6B63] dark:text-[#8E9C94]">
                <span>0.75×</span>
                <span>1.00×</span>
                <span>1.25×</span>
                <span>1.50×</span>
              </div>
            </div>
          </section>

          <hr className="border-[#E5ECE6] dark:border-[#282F2A]" />

          {/* Appearance */}
          <section className="space-y-2.5">
            <h3 className="text-sm font-medium text-[#181D1A] dark:text-[#E7ECE8]">
              Appearance
            </h3>
            <div className="grid grid-cols-3 gap-1.5 p-1 rounded-2xl bg-[#EFF3EF] dark:bg-[#131715]">
              {themeOptions.map(({ value, label, icon: Icon }) => {
                const active = settings.themeMode === value;
                return (
                  <button
                    key={value}
                    type="button"
                    onClick={() => onSave({ themeMode: value })}
                    className={`min-h-[42px] px-3 rounded-xl flex items-center justify-center gap-1.5 text-xs font-medium transition-colors whitespace-nowrap ${
                      active
                        ? 'bg-white dark:bg-[#252C28] text-[#111714] dark:text-[#EEF3EF] shadow-xs'
                        : 'text-[#515F57] dark:text-[#96A59C] hover:text-[#181D1A] dark:hover:text-[#E2E6E2]'
                    }`}
                  >
                    <Icon className="w-3.5 h-3.5 shrink-0" />
                    <span>{label}</span>
                  </button>
                );
              })}
            </div>
          </section>

          <hr className="border-[#E5ECE6] dark:border-[#282F2A]" />

          {/* App Updates (Web & Android APK) */}
          <section className="space-y-3">
            <div className="flex items-center justify-between gap-4">
              <div className="min-w-0">
                <p className="text-sm font-medium text-[#1D2420] dark:text-[#E0E6E2]">
                  App updates
                </p>
                <p className="text-xs text-[#55635B] dark:text-[#95A39A]">
                  {updateNote ?? 'Check for the latest web and Android APK release'}
                </p>
              </div>
              <button
                type="button"
                disabled={checkingUpdate}
                onClick={() => {
                  void handleCheckUpdates();
                }}
                className="min-h-[44px] px-4 rounded-full inline-flex items-center gap-1.5 text-xs font-medium bg-[#E8EFEA] text-[#1D2A23] dark:bg-[#252C28] dark:text-[#D5DFD8] hover:opacity-90 disabled:opacity-60 transition-opacity whitespace-nowrap shrink-0"
              >
                <RefreshCw className={`w-3.5 h-3.5 ${checkingUpdate ? 'animate-spin' : ''}`} />
                <span>{checkingUpdate ? 'Checking…' : 'Check'}</span>
              </button>
            </div>
            {latestApk && (
              <div className="flex items-center justify-between gap-3 rounded-2xl px-3.5 py-2.5 bg-[#EAF5EE] dark:bg-[#132920] border border-[#C6E4D2] dark:border-[#1E4435]">
                <span className="text-xs font-medium text-[#0F382B] dark:text-[#C8F0DE] truncate">
                  Android {latestApk.tagName} ready
                </span>
                <a
                  href={latestApk.apkUrl}
                  rel="noopener noreferrer"
                  className="min-h-[36px] px-3.5 rounded-full inline-flex items-center gap-1.5 text-xs font-medium bg-[#1B5E4B] text-white dark:bg-[#7BD9B3] dark:text-[#003828] hover:opacity-90 whitespace-nowrap shrink-0"
                >
                  <Download className="w-3.5 h-3.5" />
                  <span>Update APK</span>
                </a>
              </div>
            )}
          </section>

          <hr className="border-[#E5ECE6] dark:border-[#282F2A]" />

          {/* Native Android Studio Project Download */}
          <section className="flex items-center justify-between gap-4">
            <div className="min-w-0">
              <p className="text-sm font-medium text-[#1D2420] dark:text-[#E0E6E2]">
                Android Studio project
              </p>
              <p className="text-xs text-[#55635B] dark:text-[#95A39A]">
                Download Kotlin + Jetpack Compose source to build an APK
              </p>
            </div>
            <a
              href="/api/android-project.zip"
              download="LumenChat-Android-Studio.zip"
              className="min-h-[44px] px-4 rounded-full inline-flex items-center gap-1.5 text-xs font-medium bg-[#D3EFE0] text-[#08291F] dark:bg-[#124838] dark:text-[#D6F5E6] hover:opacity-90 transition-opacity whitespace-nowrap shrink-0"
            >
              <Download className="w-3.5 h-3.5" />
              <span>Download ZIP</span>
            </a>
          </section>

          <hr className="border-[#E5ECE6] dark:border-[#282F2A]" />

          {/* Clear Chat History */}
          <section className="flex items-center justify-between gap-4">
            <div className="min-w-0">
              <p className="text-sm font-medium text-[#1D2420] dark:text-[#E0E6E2]">
                Clear all chat history
              </p>
              <p className="text-xs text-[#55635B] dark:text-[#95A39A]">
                Permanently remove all saved conversations and cached previews
              </p>
            </div>
            <button
              type="button"
              onClick={onRequestClearHistory}
              className="min-h-[44px] px-4 rounded-full inline-flex items-center gap-1.5 text-xs font-medium bg-[#FCE8E6] text-[#8C1D18] dark:bg-[#4E1B18] dark:text-[#FFB4AB] hover:opacity-90 transition-opacity whitespace-nowrap shrink-0"
            >
              <Trash2 className="w-3.5 h-3.5" />
              <span>Clear all</span>
            </button>
          </section>
        </div>

        {/* Footer */}
        <div className="px-6 py-3.5 border-t border-[#E5ECE6] dark:border-[#282F2A] flex justify-end">
          <button
            type="button"
            onClick={() => {
              handleSaveInstructions();
              onClose();
            }}
            className="min-h-[44px] px-6 rounded-full bg-[#1B5E4B] text-white dark:bg-[#7BD9B3] dark:text-[#003828] text-sm font-medium hover:opacity-95 transition-opacity"
          >
            Done
          </button>
        </div>
      </div>
    </div>
  );
}
