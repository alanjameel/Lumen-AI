import { useEffect } from 'react';
import { X } from 'lucide-react';
import type { AttachmentMeta } from '../types/chat';
import { formatFileSize } from '../services/mediaUtils';

interface ImageLightboxProps {
  image: { url: string; meta: AttachmentMeta } | null;
  onClose: () => void;
}

export function ImageLightbox({ image, onClose }: ImageLightboxProps) {
  useEffect(() => {
    if (!image) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [image, onClose]);

  if (!image) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex flex-col bg-black/90 backdrop-blur-sm"
      role="dialog"
      aria-modal="true"
      aria-label={image.meta.name}
      onClick={onClose}
    >
      <div
        className="flex items-center justify-between px-4 py-3 text-white"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="min-w-0 pr-4">
          <p className="text-sm font-medium truncate">{image.meta.name}</p>
          <p className="text-xs text-white/70 font-mono tabular-nums">
            {formatFileSize(image.meta.sizeBytes)}
          </p>
        </div>
        <button
          type="button"
          onClick={onClose}
          className="min-w-[44px] min-h-[44px] rounded-full flex items-center justify-center bg-white/10 hover:bg-white/20 text-white transition-colors"
          aria-label="Close full-screen preview"
        >
          <X className="w-5 h-5" />
        </button>
      </div>

      <div className="flex-1 flex items-center justify-center p-4 overflow-auto">
        <img
          src={image.url}
          alt={image.meta.name}
          referrerPolicy="no-referrer"
          onClick={(e) => e.stopPropagation()}
          className="max-w-full max-h-[82vh] object-contain rounded-2xl shadow-2xl"
        />
      </div>
    </div>
  );
}
