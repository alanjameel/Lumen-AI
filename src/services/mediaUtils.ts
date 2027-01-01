import type { PendingAttachment } from '../types/chat';

export const MAX_PDF_BYTES = 15 * 1024 * 1024; // 15 MB inline cap
export const MAX_IMAGE_EDGE_PX = 1024;
export const IMAGE_JPEG_QUALITY = 0.8;
export const MAX_ATTACHMENTS_PER_MESSAGE = 6;

export function generateSafeId(prefix: string): string {
  const rand =
    typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
      ? crypto.randomUUID().replace(/[^a-zA-Z0-9_-]/g, '')
      : `${Date.now()}_${Math.random().toString(36).slice(2, 10)}`;
  return `${prefix}_${rand}`.slice(0, 64);
}

export function formatFileSize(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes < 0) return '0 B';
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(0)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

function loadImageElement(src: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const img = new Image();
    img.onload = () => resolve(img);
    img.onerror = () => reject(new Error('Could not decode the selected image.'));
    img.src = src;
  });
}

function arrayBufferToBase64(buffer: ArrayBuffer): string {
  const bytes = new Uint8Array(buffer);
  const chunkSize = 0x8000;
  let binary = '';
  for (let i = 0; i < bytes.length; i += chunkSize) {
    const chunk = bytes.subarray(i, i + chunkSize);
    binary += String.fromCharCode(...chunk);
  }
  return btoa(binary);
}

export async function compressImageFile(
  file: File | Blob,
  fallbackName = 'photo.jpg'
): Promise<PendingAttachment> {
  const rawName = file instanceof File && file.name ? file.name : fallbackName;
  const sanitizedName = rawName.slice(0, 200);
  const objectUrl = URL.createObjectURL(file);

  try {
    const img = await loadImageElement(objectUrl);
    const naturalW = img.naturalWidth || img.width;
    const naturalH = img.naturalHeight || img.height;

    const longestEdge = Math.max(naturalW, naturalH, 1);
    const scale = longestEdge > MAX_IMAGE_EDGE_PX ? MAX_IMAGE_EDGE_PX / longestEdge : 1;
    const targetW = Math.max(1, Math.round(naturalW * scale));
    const targetH = Math.max(1, Math.round(naturalH * scale));

    const canvas = document.createElement('canvas');
    canvas.width = targetW;
    canvas.height = targetH;
    const ctx = canvas.getContext('2d');
    if (!ctx) {
      throw new Error('Image processing is unavailable in this browser.');
    }

    ctx.fillStyle = '#FFFFFF';
    ctx.fillRect(0, 0, targetW, targetH);
    ctx.drawImage(img, 0, 0, targetW, targetH);

    const dataUrl = canvas.toDataURL('image/jpeg', IMAGE_JPEG_QUALITY);
    const base64 = dataUrl.split(',')[1] || '';
    const estimatedBytes = Math.round((base64.length * 3) / 4);

    return {
      id: generateSafeId('img'),
      type: 'image',
      name: sanitizedName.replace(/\.[^.]+$/, '') + '.jpg',
      mimeType: 'image/jpeg',
      sizeBytes: estimatedBytes,
      dataBase64: base64,
      previewUrl: dataUrl,
    };
  } finally {
    URL.revokeObjectURL(objectUrl);
  }
}

export async function processPdfFile(file: File): Promise<PendingAttachment> {
  const isPdf =
    file.type === 'application/pdf' || file.name.toLowerCase().endsWith('.pdf');
  if (!isPdf) {
    throw new Error('Please choose a valid PDF document.');
  }

  if (file.size > MAX_PDF_BYTES) {
    throw new Error(
      `PDF is too large (${formatFileSize(file.size)}). Maximum supported size is 15 MB.`
    );
  }

  if (file.size === 0) {
    throw new Error('The selected PDF file appears to be empty.');
  }

  const buffer = await file.arrayBuffer();
  const base64 = arrayBufferToBase64(buffer);

  return {
    id: generateSafeId('pdf'),
    type: 'pdf',
    name: file.name.slice(0, 200) || 'document.pdf',
    mimeType: 'application/pdf',
    sizeBytes: file.size,
    dataBase64: base64,
  };
}
