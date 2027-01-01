import { useState } from 'react';
import { initializeApp } from 'firebase/app';
import {
  browserPopupRedirectResolver,
  GoogleAuthProvider,
  initializeAuth,
  inMemoryPersistence,
  signInWithPopup,
} from 'firebase/auth';
import firebaseConfig from '../../firebase-applet-config.json';
import { buildReturnLink, readAppKey } from '../services/appSignIn';

// A separate session that is forgotten when this page closes, so that signing in to the
// Android app does not also sign this browser in to the website
const auth = initializeAuth(initializeApp(firebaseConfig, 'android-app-sign-in'), {
  persistence: inMemoryPersistence,
  popupRedirectResolver: browserPopupRedirectResolver,
});
const provider = new GoogleAuthProvider();
provider.setCustomParameters({ prompt: 'select_account' });

const buttonClass =
  'flex w-full items-center justify-center rounded-2xl bg-[#0066E5] px-5 py-4 text-base font-semibold text-white transition active:scale-[0.98] disabled:opacity-60';

/** Opened by the Android app: signs in with Google here and hands the result back to the app. */
export default function AppSignIn() {
  const [appKey] = useState(() => readAppKey(window.location.hash));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [returnLink, setReturnLink] = useState('');

  const signIn = async () => {
    if (!appKey) return;
    setBusy(true);
    setError('');
    try {
      const result = await signInWithPopup(auth, provider);
      const idToken = GoogleAuthProvider.credentialFromResult(result)?.idToken;
      if (!idToken) throw new Error('Google sent no ID token');
      setReturnLink(await buildReturnLink(appKey, idToken));
    } catch (err) {
      const code = (err as { code?: string }).code ?? '';
      console.error('App sign-in failed:', err);
      if (code === 'auth/popup-blocked') {
        setError('Your browser blocked the Google window. Allow pop-ups for this page, then try again.');
      } else if (code !== 'auth/popup-closed-by-user' && code !== 'auth/cancelled-popup-request') {
        setError('Sign-in could not be completed. Please try again.');
      }
    } finally {
      setBusy(false);
    }
  };

  return (
    <main className="ios-ambient-bg flex min-h-full items-center justify-center p-6 text-[#0F1729] dark:text-[#F2F5FA]">
      <div className="ios-glass-strong w-full max-w-sm rounded-[28px] p-7 text-center">
        <img src="/pwa-192x192.png" alt="" className="mx-auto mb-5 h-16 w-16 rounded-2xl" />
        {!appKey ? (
          <>
            <h1 className="mb-2 text-xl font-bold">Start from the app</h1>
            <p className="text-sm opacity-75">
              Open Lumen AI on your phone, then tap Sign in with Google in the menu.
            </p>
          </>
        ) : returnLink ? (
          <>
            <h1 className="mb-2 text-xl font-bold">Almost done</h1>
            <p className="mb-6 text-sm opacity-75">Go back to the app to finish signing in.</p>
            <a href={returnLink} className={buttonClass}>
              Open Lumen AI
            </a>
            <p className="mt-4 text-xs opacity-60">You can close this page afterwards.</p>
          </>
        ) : (
          <>
            <h1 className="mb-2 text-xl font-bold">Sign in to the Lumen AI app</h1>
            <p className="mb-6 text-sm opacity-75">
              Your chats are saved to your account and also show on the website.
            </p>
            <button type="button" onClick={() => void signIn()} disabled={busy} className={buttonClass}>
              {busy ? 'Waiting for Google…' : 'Continue with Google'}
            </button>
            {error && (
              <p role="alert" className="mt-4 text-sm text-red-600 dark:text-red-400">
                {error}
              </p>
            )}
          </>
        )}
      </div>
    </main>
  );
}
