/**
 * Hands a Google sign-in from this website to the Android app.
 *
 * The app makes a one-time key pair and opens this page with the public key. The Google token
 * is encrypted for that key, so only the app that started the sign-in can read it. The link
 * also names the app's package, so no other app can receive it.
 *
 * The path starts with /api because the offline copy of the website leaves those paths alone,
 * which means people always get the current version of this page.
 */
export const APP_SIGN_IN_PATH = '/api/app-sign-in';

const ANDROID_PACKAGE = 'com.lumenchat.app';

const toBase64Url = (data: ArrayBuffer | Uint8Array): string =>
  btoa(String.fromCharCode(...new Uint8Array(data)))
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/, '');

const fromBase64Url = (text: string): Uint8Array<ArrayBuffer> =>
  Uint8Array.from(atob(text.replace(/-/g, '+').replace(/_/g, '/')), (c) => c.charCodeAt(0));

/** The app's public key from "#k=...", or null when the page was not opened by the app. */
export function readAppKey(hash: string): string | null {
  return /^#k=([A-Za-z0-9_-]{100,200})$/.exec(hash)?.[1] ?? null;
}

export async function buildReturnLink(appKey: string, idToken: string): Promise<string> {
  const curve = { name: 'ECDH', namedCurve: 'P-256' };
  const appPublicKey = await crypto.subtle.importKey('spki', fromBase64Url(appKey), curve, false, []);
  const pageKeys = await crypto.subtle.generateKey(curve, false, ['deriveBits']);
  const shared = await crypto.subtle.deriveBits(
    { name: 'ECDH', public: appPublicKey },
    pageKeys.privateKey,
    256
  );
  const secret = await crypto.subtle.importKey(
    'raw',
    await crypto.subtle.digest('SHA-256', shared),
    'AES-GCM',
    false,
    ['encrypt']
  );
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const encrypted = await crypto.subtle.encrypt(
    { name: 'AES-GCM', iv },
    secret,
    new TextEncoder().encode(idToken)
  );
  const pagePublicKey = await crypto.subtle.exportKey('spki', pageKeys.publicKey);
  const data = [pagePublicKey, iv, encrypted].map(toBase64Url).join('.');
  return `intent://sign-in?d=${data}#Intent;scheme=lumenai;package=${ANDROID_PACKAGE};end`;
}
