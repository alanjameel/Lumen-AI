import React, { useState } from 'react';
import {
  Check,
  Cloud,
  LogOut,
  MessageSquare,
  Pencil,
  Plus,
  Settings,
  Trash2,
  X,
} from 'lucide-react';
import type { User } from 'firebase/auth';
import type { ChatThread } from '../types/chat';
import { PWAInstallButton } from './PWAInstallButton';

function formatRelativeTime(timestampMs: number): string {
  const diffSec = Math.max(0, Math.floor((Date.now() - timestampMs) / 1000));
  if (diffSec < 60) return 'Just now';
  if (diffSec < 3600) return `${Math.floor(diffSec / 60)}m ago`;
  if (diffSec < 86400) return `${Math.floor(diffSec / 3600)}h ago`;
  const days = Math.floor(diffSec / 86400);
  if (days < 7) return `${days}d ago`;
  return new Date(timestampMs).toLocaleDateString(undefined, {
    month: 'short',
    day: 'numeric',
  });
}

interface NavigationDrawerProps {
  desktopOpen: boolean;
  mobileOpen: boolean;
  onCloseMobile: () => void;
  threads: ChatThread[];
  activeChatId: string | null;
  user: User | null;
  onNewChat: () => void;
  onSelectChat: (chatId: string) => void;
  onRenameChat: (chatId: string, title: string) => void;
  onRequestDeleteChat: (thread: ChatThread) => void;
  onOpenSettings: () => void;
  onSignIn: () => void;
  onSignOut: () => void;
}

export function NavigationDrawer({
  desktopOpen,
  mobileOpen,
  onCloseMobile,
  threads,
  activeChatId,
  user,
  onNewChat,
  onSelectChat,
  onRenameChat,
  onRequestDeleteChat,
  onOpenSettings,
  onSignIn,
  onSignOut,
}: NavigationDrawerProps) {
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editingTitle, setEditingTitle] = useState('');

  const beginEdit = (thread: ChatThread, e: React.MouseEvent) => {
    e.stopPropagation();
    setEditingId(thread.id);
    setEditingTitle(thread.title);
  };

  const commitEdit = (chatId: string) => {
    const trimmed = editingTitle.trim();
    if (trimmed) {
      onRenameChat(chatId, trimmed);
    }
    setEditingId(null);
  };

  const drawerContent = (
    <div className="flex flex-col h-full bg-[#EFF3EF] dark:bg-[#171B18] text-[#181D1A] dark:text-[#E2E6E2] border-r border-[#DCE3DD] dark:border-[#262D28]">
      {/* Drawer Brand & New Chat CTA */}
      <div className="p-4 space-y-3">
        <div className="flex items-center justify-between px-1">
          <span className="font-display text-base font-semibold tracking-tight text-[#121814] dark:text-[#EEF3EF]">
            Lumen Chat
          </span>
          <button
            type="button"
            onClick={onCloseMobile}
            className="lg:hidden min-w-[44px] min-h-[44px] -mr-2 rounded-full flex items-center justify-center text-[#49574F] dark:text-[#9AA8A0] hover:bg-[#E1E8E2] dark:hover:bg-[#232925] transition-colors"
            aria-label="Close navigation drawer"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        <button
          type="button"
          onClick={() => {
            onNewChat();
            onCloseMobile();
          }}
          className="w-full min-h-[48px] px-4 rounded-2xl bg-[#D3EFE0] dark:bg-[#124838] text-[#08291F] dark:text-[#D6F5E6] font-medium text-sm flex items-center gap-2.5 hover:opacity-95 active:scale-[0.99] transition-all"
        >
          <Plus className="w-5 h-5 shrink-0" />
          <span className="whitespace-nowrap">New chat</span>
        </button>
      </div>

      {/* Conversations List */}
      <div className="flex-1 overflow-y-auto px-3 pb-3 space-y-1">
        <div className="px-3 py-1.5 text-xs font-medium text-[#5A6860] dark:text-[#8E9C94]">
          Recent chats
        </div>

        {threads.length === 0 ? (
          <div className="px-3 py-8 text-center">
            <p className="text-sm text-[#5A6860] dark:text-[#8E9C94]">
              Your conversations will appear here.
            </p>
          </div>
        ) : (
          threads.map((thread) => {
            const isActive = thread.id === activeChatId;
            const isEditing = editingId === thread.id;

            return (
              <div
                key={thread.id}
                onClick={() => {
                  if (!isEditing) {
                    onSelectChat(thread.id);
                    onCloseMobile();
                  }
                }}
                role="button"
                tabIndex={0}
                onKeyDown={(e) => {
                  if (!isEditing && (e.key === 'Enter' || e.key === ' ')) {
                    e.preventDefault();
                    onSelectChat(thread.id);
                    onCloseMobile();
                  }
                }}
                className={`group flex items-center gap-2.5 min-h-[52px] px-3 py-2 rounded-2xl cursor-pointer transition-colors ${
                  isActive
                    ? 'bg-[#D3EFE0] dark:bg-[#124838] text-[#08291F] dark:text-[#D6F5E6]'
                    : 'text-[#242D28] dark:text-[#CFD7D2] hover:bg-[#E4EBE5] dark:hover:bg-[#212723]'
                }`}
              >
                <MessageSquare className="w-4 h-4 shrink-0 opacity-75" />

                {isEditing ? (
                  <div
                    className="flex-1 flex items-center gap-1 min-w-0"
                    onClick={(e) => e.stopPropagation()}
                  >
                    <input
                      type="text"
                      value={editingTitle}
                      onChange={(e) => setEditingTitle(e.target.value)}
                      onKeyDown={(e) => {
                        if (e.key === 'Enter') commitEdit(thread.id);
                        if (e.key === 'Escape') setEditingId(null);
                      }}
                      autoFocus
                      maxLength={120}
                      className="flex-1 min-w-0 px-2 py-1 text-sm rounded-lg bg-white dark:bg-[#111412] text-[#181D1A] dark:text-[#E2E6E2] border border-[#1B5E4B] dark:border-[#7BD9B3] focus:outline-none"
                      aria-label="Rename conversation"
                    />
                    <button
                      type="button"
                      onClick={() => commitEdit(thread.id)}
                      className="w-8 h-8 rounded-full flex items-center justify-center hover:bg-black/10 dark:hover:bg-white/10"
                      aria-label="Save new title"
                    >
                      <Check className="w-4 h-4" />
                    </button>
                  </div>
                ) : (
                  <>
                    <div className="flex-1 min-w-0">
                      <p className="text-sm font-medium truncate">{thread.title}</p>
                      <p className="text-xs opacity-65 tabular-nums truncate">
                        {formatRelativeTime(thread.updatedAtMs)}
                      </p>
                    </div>

                    <div className="flex items-center gap-0.5 opacity-100 sm:opacity-0 sm:group-hover:opacity-100 sm:focus-within:opacity-100 transition-opacity">
                      <button
                        type="button"
                        onClick={(e) => beginEdit(thread, e)}
                        className="w-8 h-8 rounded-full flex items-center justify-center hover:bg-black/10 dark:hover:bg-white/10 transition-colors"
                        aria-label={`Rename ${thread.title}`}
                        title="Rename"
                      >
                        <Pencil className="w-3.5 h-3.5" />
                      </button>
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          onRequestDeleteChat(thread);
                        }}
                        className="w-8 h-8 rounded-full flex items-center justify-center hover:bg-[#FCE8E6] hover:text-[#BA1A1A] dark:hover:bg-[#4E1B18] dark:hover:text-[#FFB4AB] transition-colors"
                        aria-label={`Delete ${thread.title}`}
                        title="Delete"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  </>
                )}
              </div>
            );
          })
        )}
      </div>

      {/* Footer: Install App, Settings & Cloud Sync Account */}
      <div className="p-3 border-t border-[#DCE3DD] dark:border-[#262D28] space-y-1.5">
        <PWAInstallButton variant="drawer" />

        <button
          type="button"
          onClick={() => {
            onOpenSettings();
            onCloseMobile();
          }}
          className="w-full min-h-[44px] px-3 rounded-2xl flex items-center gap-3 text-sm font-medium text-[#2A342E] dark:text-[#CBD4CE] hover:bg-[#E4EBE5] dark:hover:bg-[#212723] transition-colors"
        >
          <Settings className="w-4 h-4 shrink-0" />
          <span>Settings</span>
        </button>

        {user ? (
          <div className="flex items-center justify-between gap-2 px-3 py-2 rounded-2xl bg-[#E5ECE6] dark:bg-[#202622]">
            <div className="min-w-0">
              <p className="text-xs font-medium truncate text-[#17201B] dark:text-[#E6ECE8]">
                {user.displayName || 'Google Account'}
              </p>
              <p className="text-[11px] text-[#526058] dark:text-[#96A59C] truncate">
                {user.email}
              </p>
            </div>
            <button
              type="button"
              onClick={onSignOut}
              className="min-w-[36px] min-h-[36px] rounded-full flex items-center justify-center text-[#49574F] dark:text-[#9AA8A0] hover:bg-black/10 dark:hover:bg-white/10 transition-colors shrink-0"
              aria-label="Sign out"
              title="Sign out"
            >
              <LogOut className="w-4 h-4" />
            </button>
          </div>
        ) : (
          <button
            type="button"
            onClick={onSignIn}
            className="w-full min-h-[44px] px-3 rounded-2xl flex items-center gap-2.5 text-sm font-medium text-[#1B5E4B] dark:text-[#7BD9B3] hover:bg-[#E4EBE5] dark:hover:bg-[#212723] transition-colors"
          >
            <Cloud className="w-4 h-4 shrink-0" />
            <span className="truncate">Sign in to sync history</span>
          </button>
        )}
      </div>
    </div>
  );

  return (
    <>
      {/* Desktop Collapsible Drawer */}
      <aside
        className={`hidden lg:block shrink-0 transition-[width] duration-200 ease-out overflow-hidden ${
          desktopOpen ? 'w-72' : 'w-0'
        }`}
        aria-label="Conversation history"
      >
        <div className="w-72 h-full">{drawerContent}</div>
      </aside>

      {/* Mobile Slide-Over Modal Drawer */}
      {mobileOpen && (
        <div
          className="fixed inset-0 z-40 lg:hidden flex"
          role="dialog"
          aria-modal="true"
          aria-label="Navigation drawer"
        >
          <div
            className="fixed inset-0 bg-black/45 backdrop-blur-[2px]"
            onClick={onCloseMobile}
          />
          <div className="relative z-10 w-[82vw] max-w-[320px] h-full rounded-r-3xl overflow-hidden shadow-2xl">
            {drawerContent}
          </div>
        </div>
      )}
    </>
  );
}
