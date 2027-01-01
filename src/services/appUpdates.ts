export interface LatestAndroidRelease {
  tagName: string;
  versionName: string;
  apkUrl: string;
  sizeBytes: number;
}

const REPO_OWNER = 'alanjameel';
const REPO_NAME = 'Lumen-AI';
const LATEST_RELEASE_API = `https://api.github.com/repos/${REPO_OWNER}/${REPO_NAME}/releases/latest`;
const ALLOWED_DOWNLOAD_PREFIX = `https://github.com/${REPO_OWNER}/${REPO_NAME}/releases/download/`;

export async function fetchLatestAndroidRelease(): Promise<LatestAndroidRelease | null> {
  const res = await fetch(LATEST_RELEASE_API, {
    headers: { Accept: 'application/vnd.github+json' },
  });
  if (res.status === 404) return null;
  if (!res.ok) throw new Error(`HTTP ${res.status}`);

  const json = (await res.json()) as {
    draft?: boolean;
    tag_name?: string;
    assets?: { name?: string; browser_download_url?: string; size?: number }[];
  };
  if (json.draft || !json.tag_name) return null;

  const asset = json.assets?.find(
    (a) =>
      typeof a.name === 'string' &&
      a.name.toLowerCase().endsWith('.apk') &&
      typeof a.browser_download_url === 'string' &&
      a.browser_download_url.startsWith(ALLOWED_DOWNLOAD_PREFIX)
  );
  if (!asset || !asset.browser_download_url) return null;

  return {
    tagName: json.tag_name,
    versionName: json.tag_name.replace(/^v/i, ''),
    apkUrl: asset.browser_download_url,
    sizeBytes: typeof asset.size === 'number' ? asset.size : 0,
  };
}

export async function checkWebAppUpdate(): Promise<'updated' | 'up-to-date' | 'unavailable'> {
  if (!('serviceWorker' in navigator)) return 'unavailable';
  const reg = await navigator.serviceWorker.getRegistration();
  if (!reg) return 'unavailable';

  await reg.update();

  if (reg.waiting) {
    reg.waiting.postMessage({ type: 'SKIP_WAITING' });
    return 'updated';
  }
  return 'up-to-date';
}
