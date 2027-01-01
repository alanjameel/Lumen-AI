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
      className="fixed inset-0 z-40 flex items-end justify-center bg-black/45 backdrop-blur-[2px]"
      role="dialog"
      aria-modal="true"
      aria-label="Attach media or document"
      onClick={onClose}
    >
      <div
        className="w-full max-w-lg rounded-t-3xl bg-white dark:bg-[#1C211E] border-t border-x border-[#DCE3DD] dark:border-[#2A312C] px-4 pt-3 pb-6 shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Material 3 Bottom Sheet Drag Handle */}
        <div className="w-10 h-1.5 rounded-full bg-[#C5CFC7] dark:bg-[#3A433D] mx-auto mb-4" />

        <h2 className="font-display text-base font-semibold px-2 mb-2 text-[#161D19] dark:text-[#EDF2EE]">
          Add attachment
        </h2>

        <div className="space-y-1">
          <button
            type="button"
            onClick={() => {
              onClose();
              onTakePhoto();
            }}
            className="w-full min-h-[60px] px-3 py-2.5 rounded-2xl flex items-center gap-3.5 text-left hover:bg-[#EFF4F0] dark:hover:bg-[#252C28] transition-colors"
          >
            <div className="w-11 h-11 rounded-2xl bg-[#D3EFE0] dark:bg-[#124838] text-[#1B5E4B] dark:text-[#7BD9B3] flex items-center justify-center shrink-0">
              <Camera className="w-5 h-5" />
            </div>
            <div className="min-w-0">
              <p className="text-sm font-medium text-[#161D19] dark:text-[#EDF2EE]">
                Take Photo
              </p>
              <p className="text-xs text-[#54625A] dark:text-[#96A59C]">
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
            className="w-full min-h-[60px] px-3 py-2.5 rounded-2xl flex items-center gap-3.5 text-left hover:bg-[#EFF4F0] dark:hover:bg-[#252C28] transition-colors"
          >
            <div className="w-11 h-11 rounded-2xl bg-[#D3EFE0] dark:bg-[#124838] text-[#1B5E4B] dark:text-[#7BD9B3] flex items-center justify-center shrink-0">
              <ImageIcon className="w-5 h-5" />
            </div>
            <div className="min-w-0">
              <p className="text-sm font-medium text-[#161D19] dark:text-[#EDF2EE]">
                Choose from Gallery
              </p>
              <p className="text-xs text-[#54625A] dark:text-[#96A59C]">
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
            className="w-full min-h-[60px] px-3 py-2.5 rounded-2xl flex items-center gap-3.5 text-left hover:bg-[#EFF4F0] dark:hover:bg-[#252C28] transition-colors"
          >
            <div className="w-11 h-11 rounded-2xl bg-[#FCE8E6] dark:bg-[#4E1B18] text-[#BA1A1A] dark:text-[#FFB4AB] flex items-center justify-center shrink-0">
              <FileText className="w-5 h-5" />
            </div>
            <div className="min-w-0">
              <p className="text-sm font-medium text-[#161D19] dark:text-[#EDF2EE]">
                Attach PDF
              </p>
              <p className="text-xs text-[#54625A] dark:text-[#96A59C]">
                Ask questions about PDF documents · up to 15 MB
              </p>
            </div>
          </button>
        </div>
      </div>
    </div>
  );
}
