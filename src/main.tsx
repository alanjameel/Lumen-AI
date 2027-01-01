import { lazy, Suspense } from 'react';
import { createRoot } from 'react-dom/client';
import { registerSW } from 'virtual:pwa-register';
import App from './App.tsx';
import { ErrorBoundary } from './components/ErrorBoundary.tsx';
import { APP_SIGN_IN_PATH } from './services/appSignIn.ts';
import './index.css';

const AppSignIn = lazy(() => import('./components/AppSignIn.tsx'));
const isAppSignIn = window.location.pathname === APP_SIGN_IN_PATH;

// An update reloads the page, which would interrupt a sign-in
if (!isAppSignIn) registerSW({ immediate: true });

createRoot(document.getElementById('root')!).render(
  <ErrorBoundary>
    {isAppSignIn ? (
      <Suspense fallback={null}>
        <AppSignIn />
      </Suspense>
    ) : (
      <App />
    )}
  </ErrorBoundary>
);
