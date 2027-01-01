import { useEffect, useRef, useState } from 'react';
import {
  AlertCircle,
  AlertTriangle,
  Info,
  Menu,
  Moon,
  SquarePen,
  Sun,
  X,
} from 'lucide-react';
import { useChatViewModel } from './viewmodels/useChatViewModel';
import { NavigationDrawer } from './components/NavigationDrawer';
import { EmptyChatState } from './components/EmptyChatState';
import { MessageBubble } from './components/MessageBubble';
import { ChatComposer } from './components/ChatComposer';
import { AttachmentSheet } from './components/AttachmentSheet';
import { CameraCaptureModal } from './components/CameraCaptureModal';
import { ImageLightbox } from './components/ImageLightbox';
import { SettingsModal } from './components/SettingsModal';
import { ConfirmDialog } from './components/ConfirmDialog';
import { OfflineBanner } from './components/OfflineBanner';
import { PWAInstallButton } from './components/PWAInstallButton';
import type { AttachmentMeta, ChatThread } from './types/chat';

export default function App() {
  const vm = useChatViewModel();

  const [desktopDrawerOpen, setDesktopDrawerOpen] = useState(true);
  const [mobileDrawerOpen, setMobileDrawerOpen] = useState(false);
  const [attachmentSheetOpen, setAttachmentSheetOpen] = useState(false);
  const [cameraOpen, setCameraOpen] = useState(false);
  const [settingsOpen, setSettingsOpen] = useState(false);
  const [lightboxImage, setLightboxImage] = useState<{
    url: string;
    meta: AttachmentMeta;
  } | null>(null);
  const [threadPendingDelete, setThreadPendingDelete] = useState<ChatThread | null>(
    null
  );
  const [confirmClearAllOpen, setConfirmClearAllOpen] = useState(false);

  const galleryInputRef = useRef<HTMLInputElement | null>(null);
  const pdfInputRef = useRef<HTMLInputElement | null>(null);
  const scrollContainerRef = useRef<HTMLDivElement | null>(null);
  const bottomSentinelRef = useRef<HTMLDivElement | null>(null);
  const stickToBottomRef = useRef(true);

  const handleScroll = () => {
    const el = scrollContainerRef.current;
    if (!el) return;
    const distanceFromBottom = el.scrollHeight - el.scrollTop - el.clientHeight;
    stickToBottomRef.current = distanceFromBottom < 120;
  };

  // Auto-scroll smoothly when messages append or stream tokens
  useEffect(() => {
    if (!stickToBottomRef.current) return;
    bottomSentinelRef.current?.scrollIntoView({
      behavior: vm.isStreaming ? 'auto' : 'smooth',
      block: 'end',
    });
  }, [vm.messages, vm.isStreaming]);

  const handleMenuToggle = () => {
    if (window.innerWidth >= 1024) {
      setDesktopDrawerOpen((prev) => !prev);
    } else {
      setMobileDrawerOpen((prev) => !prev);
    }
  };

  const handleToggleDayNight = () => {
    void vm.updateSettings({ themeMode: vm.isDark ? 'light' : 'dark' });
  };

  const currentTitle = vm.activeThread?.title || 'Lumen Chat';

  return (
    <div className="h-dvh w-full flex overflow-hidden ios-ambient-bg text-[#0E1420] dark:text-[#F0F4FA] transition-colors duration-300">
      {/* Hidden native file inputs */}
      <input
        ref={galleryInputRef}
        type="file"
        accept="image/*"
        multiple
        className="hidden"
        onChange={(e) => {
          if (e.target.files && e.target.files.length > 0) {
            void vm.addImageFiles(e.target.files);
          }
          e.target.value = '';
        }}
      />
      <input
        ref={pdfInputRef}
        type="file"
        accept="application/pdf"
        className="hidden"
        onChange={(e) => {
          const file = e.target.files?.[0];
          if (file) {
            void vm.addPdfFile(file);
          }
          e.target.value = '';
        }}
      />

      {/* Collapsible Frosted Glass Navigation Drawer */}
      <NavigationDrawer
        desktopOpen={desktopDrawerOpen}
        mobileOpen={mobileDrawerOpen}
        onCloseMobile={() => setMobileDrawerOpen(false)}
        threads={vm.threads}
        activeChatId={vm.activeChatId}
        user={vm.user}
        isDark={vm.isDark}
        onToggleDayNight={handleToggleDayNight}
        onNewChat={vm.startNewChat}
        onSelectChat={vm.selectChat}
        onRenameChat={(id, title) => {
          void vm.renameChat(id, title);
        }}
        onRequestDeleteChat={(thread) => setThreadPendingDelete(thread)}
        onOpenSettings={() => setSettingsOpen(true)}
        onSignIn={() => {
          void vm.signInWithGoogle();
        }}
        onSignOut={() => {
          void vm.signOutUser();
        }}
      />

      {/* Main Chat Surface */}
      <div className="flex-1 min-w-0 flex flex-col h-full relative">
        {/* Floating iOS Frosted Glass Top Bar */}
        <div className="shrink-0 px-3 sm:px-5 pt-2.5 pb-1.5 z-10">
          <header className="h-14 px-2 sm:px-3 rounded-[24px] ios-glass-strong flex items-center justify-between gap-2">
            <button
              type="button"
              onClick={handleMenuToggle}
              className="min-w-[44px] min-h-[44px] rounded-full flex items-center justify-center text-[#1F2C40] dark:text-[#D9E3F2] hover:bg-black/5 dark:hover:bg-white/10 transition-colors shrink-0"
              aria-label="Toggle navigation drawer"
              title="Menu"
            >
              <Menu className="w-5 h-5" />
            </button>

            <h2 className="flex-1 min-w-0 font-display text-[15px] sm:text-base font-semibold text-center sm:text-left truncate text-[#0E1420] dark:text-[#F2F6FC]">
              {currentTitle}
            </h2>

            <div className="flex items-center gap-1 shrink-0">
              <PWAInstallButton variant="compact" />
              <button
                type="button"
                onClick={handleToggleDayNight}
                className="min-w-[44px] min-h-[44px] rounded-full flex items-center justify-center text-[#007AFF] dark:text-[#4EA8FF] hover:bg-[#007AFF]/10 dark:hover:bg-[#38A0FF]/15 transition-colors shrink-0"
                aria-label={vm.isDark ? 'Switch to Light Mode' : 'Switch to Night Mode'}
                title={vm.isDark ? 'Switch to Light Mode' : 'Switch to Night Mode'}
              >
                {vm.isDark ? <Sun className="w-5 h-5" /> : <Moon className="w-5 h-5" />}
              </button>
              <button
                type="button"
                onClick={vm.startNewChat}
                className="min-w-[44px] min-h-[44px] rounded-full flex items-center justify-center text-[#1F2C40] dark:text-[#D9E3F2] hover:bg-black/5 dark:hover:bg-white/10 transition-colors shrink-0"
                aria-label="Start new chat"
                title="New chat"
              >
                <SquarePen className="w-5 h-5" />
              </button>
            </div>
          </header>
        </div>

        <OfflineBanner />

        {/* Message List / Empty State */}
        <main
          ref={scrollContainerRef}
          onScroll={handleScroll}
          className="flex-1 overflow-y-auto flex flex-col"
        >
          {vm.messages.length === 0 ? (
            <EmptyChatState
              onSelectPrompt={(prompt) => {
                void vm.sendMessage(prompt);
              }}
              onTriggerPdfPicker={() => pdfInputRef.current?.click()}
              onTriggerImagePicker={() => setAttachmentSheetOpen(true)}
            />
          ) : (
            <div className="w-full max-w-3xl mx-auto px-3 sm:px-6 py-4 space-y-5">
              {vm.messages.map((msg) => (
                <MessageBubble
                  key={msg.id}
                  message={msg}
                  isSpeaking={vm.speakingMessageId === msg.id}
                  onToggleSpeak={vm.toggleSpeakMessage}
                  onRetry={(id) => {
                    void vm.retryFailedMessage(id);
                  }}
                  onOpenImage={(url, meta) => setLightboxImage({ url, meta })}
                  onCopied={() => vm.showSnackbar('Copied to clipboard', 'info')}
                />
              ))}
              <div ref={bottomSentinelRef} className="h-1" />
            </div>
          )}
        </main>

        {/* Frosted Glass Snackbar */}
        {vm.snackbar && (
          <div className="pointer-events-none fixed bottom-24 left-1/2 -translate-x-1/2 z-30 w-[calc(100%-24px)] max-w-md flex justify-center">
            <div
              role="status"
              aria-live="polite"
              className={`pointer-events-auto w-full flex items-center justify-between gap-3 px-4 py-3 rounded-2xl shadow-xl backdrop-blur-2xl border text-sm ${
                vm.snackbar.tone === 'error'
                  ? 'bg-[#451414]/88 text-[#FFDAD6] border-[#FF8A80]/30'
                  : vm.snackbar.tone === 'warning'
                    ? 'bg-[#3B2B10]/88 text-[#FDE6B8] border-[#F7C97E]/30'
                    : 'bg-[#121A2A]/86 text-[#F0F4FA] border-white/15'
              }`}
            >
              <div className="flex items-center gap-2.5 min-w-0">
                {vm.snackbar.tone === 'error' ? (
                  <AlertCircle className="w-4 h-4 shrink-0" />
                ) : vm.snackbar.tone === 'warning' ? (
                  <AlertTriangle className="w-4 h-4 shrink-0" />
                ) : (
                  <Info className="w-4 h-4 shrink-0" />
                )}
                <span className="leading-snug">{vm.snackbar.message}</span>
              </div>
              <button
                type="button"
                onClick={vm.dismissSnackbar}
                className="w-8 h-8 rounded-full flex items-center justify-center hover:bg-white/10 shrink-0"
                aria-label="Dismiss notification"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
          </div>
        )}

        {/* Floating Frosted Glass Input Bar */}
        <ChatComposer
          draftText={vm.draftText}
          onDraftChange={vm.setDraftText}
          pendingAttachments={vm.pendingAttachments}
          onRemoveAttachment={vm.removeAttachment}
          onOpenAttachmentSheet={() => setAttachmentSheetOpen(true)}
          isListening={vm.isListening}
          onToggleVoice={vm.toggleVoiceInput}
          replyMode={vm.replyMode}
          onReplyModeChange={vm.setReplyMode}
          isStreaming={vm.isStreaming}
          onStopGenerating={vm.stopGenerating}
          onSend={() => {
            stickToBottomRef.current = true;
            void vm.sendMessage();
          }}
        />
      </div>

      {/* Attachment Modal Bottom Sheet */}
      <AttachmentSheet
        open={attachmentSheetOpen}
        onClose={() => setAttachmentSheetOpen(false)}
        onTakePhoto={() => setCameraOpen(true)}
        onChooseGallery={() => galleryInputRef.current?.click()}
        onAttachPdf={() => pdfInputRef.current?.click()}
      />

      {/* Camera Capture Modal */}
      <CameraCaptureModal
        open={cameraOpen}
        onClose={() => setCameraOpen(false)}
        onCaptureBlob={(blob) => {
          void vm.addCapturedPhoto(blob);
        }}
        onError={(msg) => vm.showSnackbar(msg, 'warning')}
      />

      {/* Full-Screen Photo Lightbox */}
      <ImageLightbox
        image={lightboxImage}
        onClose={() => setLightboxImage(null)}
      />

      {/* Settings Modal */}
      <SettingsModal
        open={settingsOpen}
        settings={vm.settings}
        onClose={() => setSettingsOpen(false)}
        onSave={(patch) => {
          void vm.updateSettings(patch);
        }}
        onRequestClearHistory={() => setConfirmClearAllOpen(true)}
      />

      {/* Delete Single Chat Confirmation */}
      <ConfirmDialog
        open={Boolean(threadPendingDelete)}
        title="Delete conversation?"
        description={`"${threadPendingDelete?.title ?? ''}" and all its messages will be permanently removed.`}
        confirmLabel="Delete"
        destructive
        onCancel={() => setThreadPendingDelete(null)}
        onConfirm={() => {
          if (threadPendingDelete) {
            void vm.deleteChat(threadPendingDelete.id);
          }
          setThreadPendingDelete(null);
        }}
      />

      {/* Clear All History Confirmation */}
      <ConfirmDialog
        open={confirmClearAllOpen}
        title="Clear all chat history?"
        description="This permanently deletes every saved conversation and cached photo preview. This action cannot be undone."
        confirmLabel="Clear all"
        destructive
        onCancel={() => setConfirmClearAllOpen(false)}
        onConfirm={() => {
          setConfirmClearAllOpen(false);
          setSettingsOpen(false);
          void vm.clearAllHistory();
        }}
      />
    </div>
  );
}
