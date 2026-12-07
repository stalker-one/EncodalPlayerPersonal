import type {
  MediaEntry,
  PlayerSettings,
  PlaylistItem,
  PrivateVaultItem,
  StatusItem,
  TransferHistoryEntry,
} from '../types/media';
import { DEFAULT_PLAYER_SETTINGS } from '../types/media';

const DB_NAME = 'encodal_player_db';
const DB_VERSION = 1;
const STORE_MEDIA_BLOBS = 'media_blobs';
const STORE_VAULT_BLOBS = 'vault_blobs';
const STORE_STATUS_BLOBS = 'status_blobs';

const LS_MEDIA = 'encodal_media_entries_v1';
const LS_PLAYLISTS = 'encodal_playlists_v1';
const LS_SETTINGS = 'encodal_settings_v1';
const LS_VAULT_META = 'encodal_vault_meta_v1';
const LS_STATUS_META = 'encodal_status_meta_v1';
const LS_TRANSFER_HISTORY = 'encodal_transfer_history_v1';

let dbPromise: Promise<IDBDatabase> | null = null;

function openDb(): Promise<IDBDatabase> {
  if (dbPromise) return dbPromise;
  dbPromise = new Promise((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, DB_VERSION);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains(STORE_MEDIA_BLOBS)) db.createObjectStore(STORE_MEDIA_BLOBS);
      if (!db.objectStoreNames.contains(STORE_VAULT_BLOBS)) db.createObjectStore(STORE_VAULT_BLOBS);
      if (!db.objectStoreNames.contains(STORE_STATUS_BLOBS)) db.createObjectStore(STORE_STATUS_BLOBS);
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
  return dbPromise;
}

export async function putBlob(storeName: string, id: string, blob: Blob): Promise<void> {
  try {
    const db = await openDb();
    await new Promise<void>((resolve, reject) => {
      const tx = db.transaction(storeName, 'readwrite');
      tx.objectStore(storeName).put(blob, id);
      tx.oncomplete = () => resolve();
      tx.onerror = () => reject(tx.error);
    });
  } catch {
    // IndexedDB quota or privacy mode fallback
  }
}

export async function getBlob(storeName: string, id: string): Promise<Blob | null> {
  try {
    const db = await openDb();
    return await new Promise<Blob | null>((resolve, reject) => {
      const tx = db.transaction(storeName, 'readonly');
      const req = tx.objectStore(storeName).get(id);
      req.onsuccess = () => resolve((req.result as Blob) || null);
      req.onerror = () => reject(req.error);
    });
  } catch {
    return null;
  }
}

export async function deleteBlob(storeName: string, id: string): Promise<void> {
  try {
    const db = await openDb();
    await new Promise<void>((resolve, reject) => {
      const tx = db.transaction(storeName, 'readwrite');
      tx.objectStore(storeName).delete(id);
      tx.oncomplete = () => resolve();
      tx.onerror = () => reject(tx.error);
    });
  } catch {
    // ignore
  }
}

export const STORES = {
  MEDIA: STORE_MEDIA_BLOBS,
  VAULT: STORE_VAULT_BLOBS,
  STATUS: STORE_STATUS_BLOBS,
};

// In-memory ObjectURL cache for blobs during active session
const objectUrlCache = new Map<string, string>();

export function registerObjectUrl(id: string, blob: Blob): string {
  const existing = objectUrlCache.get(id);
  if (existing) return existing;
  const url = URL.createObjectURL(blob);
  objectUrlCache.set(id, url);
  return url;
}

export async function resolveMediaPlayableUrl(entry: MediaEntry): Promise<string> {
  if (entry.isStream) return entry.uri;
  if (entry.uri.startsWith('blob:') || entry.uri.startsWith('http://') || entry.uri.startsWith('https://') || entry.uri.startsWith('/')) {
    // Check if blob URL is still valid or rehydrate from IndexedDB
    if (!entry.uri.startsWith('blob:')) return entry.uri;
    const cached = objectUrlCache.get(entry.id);
    if (cached) return cached;
  }
  const blob = await getBlob(STORE_MEDIA_BLOBS, entry.id);
  if (blob) {
    return registerObjectUrl(entry.id, blob);
  }
  return entry.uri;
}

export function loadStoredMedia(): MediaEntry[] {
  try {
    const raw = localStorage.getItem(LS_MEDIA);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export function saveStoredMedia(entries: MediaEntry[]): void {
  try {
    localStorage.setItem(LS_MEDIA, JSON.stringify(entries));
  } catch {
    // ignore quota errors
  }
}

export function loadStoredPlaylists(): PlaylistItem[] {
  try {
    const raw = localStorage.getItem(LS_PLAYLISTS);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export function saveStoredPlaylists(playlists: PlaylistItem[]): void {
  try {
    localStorage.setItem(LS_PLAYLISTS, JSON.stringify(playlists));
  } catch {
    // ignore
  }
}

export function loadStoredSettings(): PlayerSettings {
  try {
    const raw = localStorage.getItem(LS_SETTINGS);
    if (!raw) return DEFAULT_PLAYER_SETTINGS;
    return { ...DEFAULT_PLAYER_SETTINGS, ...JSON.parse(raw) };
  } catch {
    return DEFAULT_PLAYER_SETTINGS;
  }
}

export function saveStoredSettings(settings: PlayerSettings): void {
  try {
    localStorage.setItem(LS_SETTINGS, JSON.stringify(settings));
  } catch {
    // ignore
  }
}

export function loadVaultMeta(): PrivateVaultItem[] {
  try {
    const raw = localStorage.getItem(LS_VAULT_META);
    return raw ? JSON.parse(raw) : [];
  } catch {
    return [];
  }
}

export function saveVaultMeta(items: PrivateVaultItem[]): void {
  try {
    localStorage.setItem(LS_VAULT_META, JSON.stringify(items));
  } catch {
    // ignore
  }
}

export function loadStatusMeta(): StatusItem[] {
  try {
    const raw = localStorage.getItem(LS_STATUS_META);
    return raw ? JSON.parse(raw) : [];
  } catch {
    return [];
  }
}

export function saveStatusMeta(items: StatusItem[]): void {
  try {
    localStorage.setItem(LS_STATUS_META, JSON.stringify(items));
  } catch {
    // ignore
  }
}

export function loadTransferHistory(): TransferHistoryEntry[] {
  try {
    const raw = localStorage.getItem(LS_TRANSFER_HISTORY);
    return raw ? JSON.parse(raw) : [];
  } catch {
    return [];
  }
}

export function saveTransferHistory(items: TransferHistoryEntry[]): void {
  try {
    localStorage.setItem(LS_TRANSFER_HISTORY, JSON.stringify(items));
  } catch {
    // ignore
  }
}

export async function extractMediaMetadata(
  file: File,
  objectUrl: string
): Promise<{ durationMs: number; width: number; height: number; thumbnailDataUrl?: string }> {
  const mime = file.type.toLowerCase();
  const nameLower = file.name.toLowerCase();
  const isImage =
    mime.startsWith('image/') ||
    ['.jpg', '.jpeg', '.png', '.webp', '.gif', '.bmp', '.heic'].some((ext) => nameLower.endsWith(ext));
  const isAudio =
    !isImage &&
    (mime.startsWith('audio/') ||
      ['.mp3', '.flac', '.aac', '.m4a', '.ogg', '.wav', '.opus'].some((ext) => nameLower.endsWith(ext)));

  if (isImage) {
    return new Promise((resolve) => {
      const img = new Image();
      img.onload = () => {
        try {
          const canvas = document.createElement('canvas');
          const maxDim = 320;
          const scale = Math.min(1, maxDim / Math.max(img.width || 1, img.height || 1));
          canvas.width = Math.max(1, Math.round(img.width * scale));
          canvas.height = Math.max(1, Math.round(img.height * scale));
          const ctx = canvas.getContext('2d');
          ctx?.drawImage(img, 0, 0, canvas.width, canvas.height);
          resolve({
            durationMs: 0,
            width: img.naturalWidth,
            height: img.naturalHeight,
            thumbnailDataUrl: canvas.toDataURL('image/jpeg', 0.72),
          });
        } catch {
          resolve({ durationMs: 0, width: img.naturalWidth, height: img.naturalHeight });
        }
      };
      img.onerror = () => resolve({ durationMs: 0, width: 0, height: 0 });
      img.src = objectUrl;
    });
  }

  if (isAudio) {
    return new Promise((resolve) => {
      const audio = document.createElement('audio');
      audio.preload = 'metadata';
      const done = (dur: number) => {
        audio.src = '';
        resolve({ durationMs: dur, width: 0, height: 0 });
      };
      audio.onloadedmetadata = () => done(Number.isFinite(audio.duration) ? Math.round(audio.duration * 1000) : 0);
      audio.onerror = () => done(0);
      setTimeout(() => done(0), 2500);
      audio.src = objectUrl;
    });
  }

  // Video metadata + thumbnail frame
  return new Promise((resolve) => {
    const video = document.createElement('video');
    video.preload = 'metadata';
    video.muted = true;
    video.playsInline = true;
    let settled = false;
    const finish = (durationMs: number, width: number, height: number, thumbnailDataUrl?: string) => {
      if (settled) return;
      settled = true;
      video.src = '';
      resolve({ durationMs, width, height, thumbnailDataUrl });
    };

    video.onloadedmetadata = () => {
      const dur = Number.isFinite(video.duration) ? Math.round(video.duration * 1000) : 0;
      const w = video.videoWidth || 0;
      const h = video.videoHeight || 0;
      if (w === 0 || h === 0) {
        finish(dur, w, h);
        return;
      }
      const targetSec = Math.min(Math.max(0.5, (video.duration || 2) * 0.15), 5);
      video.currentTime = targetSec;
    };

    video.onseeked = () => {
      const dur = Number.isFinite(video.duration) ? Math.round(video.duration * 1000) : 0;
      const w = video.videoWidth || 0;
      const h = video.videoHeight || 0;
      try {
        const canvas = document.createElement('canvas');
        const maxW = 360;
        const scale = Math.min(1, maxW / Math.max(w, 1));
        canvas.width = Math.max(1, Math.round(w * scale));
        canvas.height = Math.max(1, Math.round(h * scale));
        const ctx = canvas.getContext('2d');
        ctx?.drawImage(video, 0, 0, canvas.width, canvas.height);
        finish(dur, w, h, canvas.toDataURL('image/jpeg', 0.72));
      } catch {
        finish(dur, w, h);
      }
    };

    video.onerror = () => finish(0, 0, 0);
    setTimeout(() => finish(0, 0, 0), 3500);
    video.src = objectUrl;
  });
}

export const PUBLIC_SAMPLE_STREAMS: Array<{ title: string; uri: string; mimeType: string; durationMs: number; width: number; height: number }> = [
  {
    title: 'Big Buck Bunny (1080p MP4)',
    uri: 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4',
    mimeType: 'video/mp4',
    durationMs: 596_000,
    width: 1920,
    height: 1080,
  },
  {
    title: 'Elephant Dream (HD MP4)',
    uri: 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4',
    mimeType: 'video/mp4',
    durationMs: 653_000,
    width: 1280,
    height: 720,
  },
  {
    title: 'Tears of Steel (HLS Adaptive)',
    uri: 'https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8',
    mimeType: 'application/x-mpegURL',
    durationMs: 734_000,
    width: 1920,
    height: 1080,
  },
];
