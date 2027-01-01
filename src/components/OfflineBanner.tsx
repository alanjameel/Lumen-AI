import { WifiOff } from 'lucide-react';
import { useOnlineStatus } from '../hooks/useOnlineStatus';

export function OfflineBanner() {
  const isOnline = useOnlineStatus();

  if (isOnline) return null;

  return (
    <div
      role="status"
      aria-live="polite"
      className="shrink-0 px-4 py-2 bg-[#332712] text-[#FDE6B8] text-xs font-medium flex items-center justify-center gap-2 border-b border-[#5E481F]"
    >
      <WifiOff className="w-3.5 h-3.5 shrink-0" />
      <span>Offline mode · Viewing cached chat history</span>
    </div>
  );
}
