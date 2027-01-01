import { useCallback, useEffect, useRef, useState } from 'react';
import { Camera, Check, RefreshCw, RotateCcw, Upload, X } from 'lucide-react';

interface CameraCaptureModalProps {
  open: boolean;
  onClose: () => void;
  onCaptureBlob: (blob: Blob) => void;
  onError: (message: string) => void;
}

export function CameraCaptureModal({
  open,
  onClose,
  onCaptureBlob,
  onError,
}: CameraCaptureModalProps) {
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const fallbackInputRef = useRef<HTMLInputElement | null>(null);

  const [facingMode, setFacingMode] = useState<'environment' | 'user'>('environment');
  const [cameraError, setCameraError] = useState<string | null>(null);
  const [capturedUrl, setCapturedUrl] = useState<string | null>(null);
  const [capturedBlob, setCapturedBlob] = useState<Blob | null>(null);

  const stopStream = useCallback(() => {
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    }
  }, []);

  const startCamera = useCallback(
    async (mode: 'environment' | 'user') => {
      stopStream();
      setCameraError(null);

      if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
        setCameraError('Live camera access is unavailable in this browser.');
        return;
      }

      try {
        const stream = await navigator.mediaDevices.getUserMedia({
          video: { facingMode: { ideal: mode } },
          audio: false,
        });
        streamRef.current = stream;
        if (videoRef.current) {
          videoRef.current.srcObject = stream;
          await videoRef.current.play().catch(() => undefined);
        }
      } catch (err) {
        const message =
          err instanceof DOMException && err.name === 'NotAllowedError'
            ? 'Camera permission was denied. Allow camera access or pick a photo below.'
            : 'Could not open the camera on this device.';
        setCameraError(message);
        onError(message);
      }
    },
    [stopStream, onError]
  );

  useEffect(() => {
    if (!open) {
      stopStream();
      if (capturedUrl) {
        URL.revokeObjectURL(capturedUrl);
        setCapturedUrl(null);
      }
      setCapturedBlob(null);
      setCameraError(null);
      return;
    }
    if (!capturedUrl) {
      void startCamera(facingMode);
    }
    return () => {
      stopStream();
    };
  }, [open, facingMode, capturedUrl, startCamera, stopStream]);

  if (!open) return null;

  const handleSnap = () => {
    const video = videoRef.current;
    if (!video || video.videoWidth === 0) return;

    const canvas = document.createElement('canvas');
    canvas.width = video.videoWidth;
    canvas.height = video.videoHeight;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
    canvas.toBlob(
      (blob) => {
        if (!blob) return;
        stopStream();
        setCapturedBlob(blob);
        setCapturedUrl(URL.createObjectURL(blob));
      },
      'image/jpeg',
      0.9
    );
  };

  const handleRetake = () => {
    if (capturedUrl) URL.revokeObjectURL(capturedUrl);
    setCapturedUrl(null);
    setCapturedBlob(null);
  };

  const handleUsePhoto = () => {
    if (capturedBlob) {
      onCaptureBlob(capturedBlob);
      onClose();
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex flex-col bg-black text-white"
      role="dialog"
      aria-modal="true"
      aria-label="Take a photo"
    >
      <div className="flex items-center justify-between px-4 py-3 bg-black/60">
        <button
          type="button"
          onClick={onClose}
          className="min-w-[44px] min-h-[44px] rounded-full flex items-center justify-center hover:bg-white/15 transition-colors"
          aria-label="Close camera"
        >
          <X className="w-5 h-5" />
        </button>
        <span className="font-display text-sm font-medium">Camera</span>
        <button
          type="button"
          onClick={() => setFacingMode((m) => (m === 'environment' ? 'user' : 'environment'))}
          disabled={Boolean(capturedUrl || cameraError)}
          className="min-w-[44px] min-h-[44px] rounded-full flex items-center justify-center hover:bg-white/15 disabled:opacity-35 transition-colors"
          aria-label="Switch camera"
        >
          <RefreshCw className="w-5 h-5" />
        </button>
      </div>

      <div className="flex-1 relative flex items-center justify-center overflow-hidden bg-black">
        {cameraError ? (
          <div className="max-w-sm text-center px-6 space-y-4">
            <p className="text-sm text-white/85">{cameraError}</p>
            <input
              ref={fallbackInputRef}
              type="file"
              accept="image/*"
              capture="environment"
              className="hidden"
              onChange={(e) => {
                const file = e.target.files?.[0];
                if (file) {
                  onCaptureBlob(file);
                  onClose();
                }
              }}
            />
            <button
              type="button"
              onClick={() => fallbackInputRef.current?.click()}
              className="min-h-[44px] px-5 rounded-full bg-[#7BD9B3] text-[#003828] font-medium text-sm inline-flex items-center gap-2"
            >
              <Upload className="w-4 h-4" />
              <span>Use device camera / file</span>
            </button>
          </div>
        ) : capturedUrl ? (
          <img
            src={capturedUrl}
            alt="Captured preview"
            className="max-w-full max-h-full object-contain"
          />
        ) : (
          <video
            ref={videoRef}
            autoPlay
            playsInline
            muted
            className="w-full h-full object-contain"
          />
        )}
      </div>

      <div className="px-6 py-6 bg-black/80 flex items-center justify-center gap-6">
        {capturedUrl ? (
          <>
            <button
              type="button"
              onClick={handleRetake}
              className="min-h-[48px] px-5 rounded-full bg-white/15 hover:bg-white/25 text-white text-sm font-medium inline-flex items-center gap-2 transition-colors"
            >
              <RotateCcw className="w-4 h-4" />
              <span>Retake</span>
            </button>
            <button
              type="button"
              onClick={handleUsePhoto}
              className="min-h-[48px] px-6 rounded-full bg-[#7BD9B3] text-[#003828] text-sm font-semibold inline-flex items-center gap-2 hover:opacity-95 transition-opacity"
            >
              <Check className="w-4 h-4" />
              <span>Use photo</span>
            </button>
          </>
        ) : !cameraError ? (
          <button
            type="button"
            onClick={handleSnap}
            className="w-16 h-16 rounded-full bg-white border-4 border-white/40 flex items-center justify-center active:scale-95 transition-transform"
            aria-label="Capture photo"
          >
            <Camera className="w-6 h-6 text-[#111412]" />
          </button>
        ) : null}
      </div>
    </div>
  );
}
