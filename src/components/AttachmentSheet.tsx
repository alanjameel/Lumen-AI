import { useEffect } from 'react';
import { Camera, FileText, Image as ImageIcon } from 'lucide-react';

interface AttachmentSheetProps {
  open: boolean;
  onClose: () => void;
  onTakePhoto: () => void;
  onChooseGallery: () => void;
  onAttachPdf: () => void;
}

export function AttachmentSheet({
  open,
  onClose,
  onTakePhoto,
  onChooseGallery,
  onAttachPdf,
}: AttachmentSheetProps) {
  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [open, onClose]);

  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-40 flex items-end justify-center bg-black/40 backdrop-blur-sm"
      role="dialog"
      aria-modal="true"
      aria-label="Attach media or document"
      onClick={onClose}
    >
      <div
        className="w-full max-w-lg rounded-t-3xl ios-glass-strong px-4 pt-3 pb-6"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Sheet Drag Handle */}
        <div className="w-10 h-1.5 rounded-full bg-black/15 dark:bg-white/25 mx-auto mb-4" />

        <h2 className="font-display text-base font-semibold px-2 mb-2 text-[#0E1420] dark:text-[#F2F6FC]">
          Add attachment
        </h2>

        <div className="space-y-1">
          <button
            type="button"
            onClick={() => {
              onClose();
              onTakePhoto();
            }}
            className="w-full min-h-[60px] px-3 py-2.5 rounded-2xl flex items-center gap-3.5 text-left hover:bg-black/5 dark:hover:bg-white/8 transition-colors"
          >
            <div className="w-11 h-11 rounded-2xl bg-[#007AFF]/12 dark:bg-[#38A0FF]/20 text-[#007AFF] dark:text-[#5CB0FF] flex items-center justify-center shrink-0">
              <Camera className="w-5 h-5" />
            </div>
            <div className="min-w-0">
              <p className="text-sm font-medium text-[#0E1420] dark:text-[#F0F4FA]">
                Take Photo
              </p>
              <p className="text-xs text-[#526074] dark:text-[#9AA8BC]">
                Capture a photo directly with your camera
              </p>
            </div>
          </button>

          <button
            type="button"
            onClick={() => {
              onClose();
              onChooseGallery();
            }}
            className="w-full min-h-[60px] px-3 py-2.5 rounded-2xl flex items-center gap-3.5 text-left hover:bg-black/5 dark:hover:bg-white/8 transition-colors"
          >
            <div className="w-11 h-11 rounded-2xl bg-[#007AFF]/12 dark:bg-[#38A0FF]/20 text-[#007AFF] dark:text-[#5CB0FF] flex items-center justify-center shrink-0">
              <ImageIcon className="w-5 h-5" />
            </div>
            <div className="min-w-0">
              <p className="text-sm font-medium text-[#0E1420] dark:text-[#F0F4FA]">
                Choose from Gallery
              </p>
              <p className="text-xs text-[#526074] dark:text-[#9AA8BC]">
                Select photos · automatically resized for fast sending
              </p>
            </div>
          </button>

          <button
            type="button"
            onClick={() => {
              onClose();
              onAttachPdf();
            }}
            className="w-full min-h-[60px] px-3 py-2.5 rounded-2xl flex items-center gap-3.5 text-left hover:bg-black/5 dark:hover:bg-white/8 transition-colors"
          >
            <div className="w-11 h-11 rounded-2xl bg-[#FCE8E6] dark:bg-[#4E1B18] text-[#D93025] dark:text-[#FF8A80] flex items-center justify-center shrink-0">
              <FileText className="w-5 h-5" />
            </div>
            <div className="min-w-0">
              <p className="text-sm font-medium text-[#0E1420] dark:text-[#F0F4FA]">
                Attach PDF
              </p>
              <p className="text-xs text-[#526074] dark:text-[#9AA8BC]">
                Ask questions about PDF documents · up to 15 MB
              </p>
            </div>
          </button>
        </div>
      </div>
    </div>
  );
}
