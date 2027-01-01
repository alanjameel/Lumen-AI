import { useEffect, useState } from 'react';
import { Download, Smartphone, X } from 'lucide-react';
import { usePWAInstall } from '../hooks/usePWAInstall';

interface PWAInstallButtonProps {
  variant?: 'drawer' | 'compact';
}

export function PWAInstallButton({ variant = 'drawer' }: PWAInstallButtonProps) {
  const { isInstallable, isInstalled, isIOS, install } = usePWAInstall();
  const [showGuide, setShowGuide] = useState(false);

  useEffect(() => {
    if (!showGuide) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setShowGuide(false);
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [showGuide]);

  // Hide automatically once running as an installed standalone mobile app
  if (isInstalled) {
    return null;
  }

  const handleClick = async () => {
    if (isInstallable) {
      await install();
    } else {
      setShowGuide(true);
    }
  };

  if (variant === 'compact') {
    if (!isInstallable && !isIOS) return null;
    return (
      <>
        <button
          type="button"
          onClick={() => void handleClick()}
          className="min-h-[40px] px-3 rounded-full inline-flex items-center gap-1.5 text-xs font-medium bg-[#007AFF]/14 text-[#005CC4] dark:bg-[#38A0FF]/20 dark:text-[#CFE7FF] hover:opacity-90 transition-opacity whitespace-nowrap shrink-0"
          aria-label="Install Lumen AI app"
        >
          <Download className="w-3.5 h-3.5 shrink-0" />
          <span>Install</span>
        </button>

        {showGuide && (
          <InstallGuideDialog isIOS={isIOS} onClose={() => setShowGuide(false)} />
        )}
      </>
    );
  }

  return (
    <>
      <button
        type="button"
        onClick={() => void handleClick()}
        className="w-full min-h-[44px] px-3 rounded-2xl flex items-center gap-2.5 text-sm font-medium text-[#1F2C40] dark:text-[#D5DFEE] hover:bg-white/60 dark:hover:bg-white/8 transition-colors"
      >
        {isInstallable ? (
          <Download className="w-4 h-4 shrink-0 text-[#007AFF] dark:text-[#4EA8FF]" />
        ) : (
          <Smartphone className="w-4 h-4 shrink-0 text-[#007AFF] dark:text-[#4EA8FF]" />
        )}
        <span className="truncate">
          {isInstallable ? 'Install app' : 'Install on phone'}
        </span>
      </button>

      {showGuide && (
        <InstallGuideDialog isIOS={isIOS} onClose={() => setShowGuide(false)} />
      )}
    </>
  );
}

function InstallGuideDialog({
  isIOS,
  onClose,
}: {
  isIOS: boolean;
  onClose: () => void;
}) {
  return (
    <div
      className="fixed inset-0 z-50 flex items-end sm:items-center justify-center sm:p-4 bg-black/45 backdrop-blur-sm"
      role="dialog"
      aria-modal="true"
      aria-labelledby="pwa-install-guide-title"
      onClick={onClose}
    >
      <div
        className="w-full sm:max-w-sm rounded-t-3xl sm:rounded-3xl ios-glass-strong p-6 space-y-4"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between gap-2">
          <h3
            id="pwa-install-guide-title"
            className="font-display text-base font-semibold text-[#0E1420] dark:text-[#F2F6FC]"
          >
            {isIOS ? 'Install on iPhone or iPad' : 'Install Lumen AI on your phone'}
          </h3>
          <button
            type="button"
            onClick={onClose}
            className="min-w-[40px] min-h-[40px] -mr-2 rounded-full flex items-center justify-center text-[#526074] dark:text-[#9AA8BC] hover:bg-black/6 dark:hover:bg-white/10"
            aria-label="Close install instructions"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {isIOS ? (
          <ol className="text-sm leading-relaxed text-[#455366] dark:text-[#AEBCD0] list-decimal pl-5 space-y-2">
            <li>
              Tap the <strong>Share</strong> icon at the bottom of Safari.
            </li>
            <li>
              Scroll down and tap <strong>Add to Home Screen</strong>.
            </li>
            <li>
              Tap <strong>Add</strong> to launch Lumen AI full-screen from your home screen.
            </li>
          </ol>
        ) : (
          <div className="space-y-3 text-sm leading-relaxed text-[#455366] dark:text-[#AEBCD0]">
            <p>
              Open this app&apos;s published link in <strong>Chrome on Android</strong> or{' '}
              <strong>Safari on iPhone</strong>:
            </p>
            <ul className="list-disc pl-5 space-y-1.5">
              <li>
                <strong>Android (Chrome):</strong> Tap the menu (⋮) and choose{' '}
                <strong>Install app</strong> or <strong>Add to Home screen</strong>.
              </li>
              <li>
                <strong>iPhone (Safari):</strong> Tap <strong>Share</strong> and choose{' '}
                <strong>Add to Home Screen</strong>.
              </li>
            </ul>
          </div>
        )}

        <button
          type="button"
          onClick={onClose}
          className="w-full min-h-[44px] rounded-full bg-[#007AFF] text-white dark:bg-[#38A0FF] dark:text-[#001D3D] text-sm font-medium hover:opacity-95 transition-opacity"
        >
          Got it
        </button>
      </div>
    </div>
  );
}
