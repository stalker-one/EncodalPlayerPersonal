import type { LibrarySort, MediaEntry } from '../types/media';

export function formatDuration(ms: number): string {
  if (!Number.isFinite(ms) || ms <= 0) return '00:00';
  const totalSeconds = Math.floor(ms / 1000);
  const hours = Math.floor(totalSeconds / 3600);
  const minutes = Math.floor((totalSeconds % 3600) / 60);
  const seconds = totalSeconds % 60;
  const pad = (n: number) => String(n).padStart(2, '0');
  if (hours > 0) {
    return `${hours}:${pad(minutes)}:${pad(seconds)}`;
  }
  return `${pad(minutes)}:${pad(seconds)}`;
}

export function formatSignedDelta(deltaMs: number): string {
  const sign = deltaMs >= 0 ? '+' : '-';
  return `${sign}${formatDuration(Math.abs(deltaMs))}`;
}

export function formatFileSize(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes <= 0) return '';
  const kb = 1024;
  const mb = kb * 1024;
  const gb = mb * 1024;
  if (bytes >= gb) return `${(bytes / gb).toFixed(2)} GB`;
  if (bytes >= mb) return `${(bytes / mb).toFixed(1)} MB`;
  if (bytes >= kb) return `${Math.round(bytes / kb)} KB`;
  return `${bytes} B`;
}

export function getFormatBadge(entry: Pick<MediaEntry, 'uri' | 'mimeType' | 'isImage' | 'isAudioOnly' | 'isStream'>): string {
  const lowerUri = entry.uri.toLowerCase();
  const mime = entry.mimeType.toLowerCase();
  if (lowerUri.includes('.m3u8') || mime.includes('mpegurl')) return 'HLS';
  if (lowerUri.includes('.mpd') || mime.includes('dash')) return 'DASH';
  if (lowerUri.startsWith('rtsp://')) return 'RTSP';
  if (lowerUri.includes('.mkv') || mime.includes('matroska')) return 'MKV';
  if (lowerUri.includes('.webm') || mime.includes('webm')) return 'WEBM';
  if (lowerUri.includes('.flac') || mime.includes('flac')) return 'FLAC';
  if (lowerUri.includes('.mp3') || mime.includes('mpeg')) return 'MP3';
  if (lowerUri.includes('.aac') || lowerUri.includes('.m4a')) return 'AAC';
  if (lowerUri.includes('.png') || mime.includes('png')) return 'PNG';
  if (lowerUri.includes('.webp') || mime.includes('webp')) return 'WEBP';
  if (lowerUri.includes('.gif') || mime.includes('gif')) return 'GIF';
  if (lowerUri.includes('.heic') || mime.includes('heic')) return 'HEIC';
  if (lowerUri.includes('.jpg') || lowerUri.includes('.jpeg') || mime.includes('jpeg')) return 'JPG';
  if (entry.isImage) return 'IMG';
  if (entry.isAudioOnly) return 'AUDIO';
  if (entry.isStream) return 'STREAM';
  return 'MP4';
}

export function getResolutionLabel(width: number, height: number): string | null {
  if (width >= 3840 || height >= 2160) return '4K';
  if (width >= 1920 || height >= 1080) return '1080p';
  if (width >= 1280 || height >= 720) return '720p';
  if (width > 0 && height > 0) return `${height}p`;
  return null;
}

export function folderTintFor(name: string): string {
  const lower = name.toLowerCase();
  if (lower.includes('camera') || lower.includes('dcim')) return '#3B82F6';
  if (lower.includes('movie') || lower.includes('video')) return '#FBBF24';
  if (lower.includes('download')) return '#34D399';
  if (lower.includes('whatsapp')) return '#22C55E';
  if (lower.includes('screen')) return '#A78BFA';
  if (lower.includes('anime')) return '#FB7185';
  return '#0084FF';
}

export function defaultAscendingForSort(sort: LibrarySort): boolean {
  return sort === 'NAME' || sort === 'PATH' || sort === 'TYPE';
}

export function sortDirectionLabels(sort: LibrarySort): [string, string] {
  switch (sort) {
    case 'RECENT':
    case 'PLAYED_TIME':
      return ['Oldest', 'Newest'];
    case 'NAME':
    case 'PATH':
    case 'TYPE':
      return ['A → Z', 'Z → A'];
    case 'DURATION':
      return ['Shortest', 'Longest'];
    case 'SIZE':
      return ['Smallest', 'Largest'];
    case 'RESOLUTION':
    case 'FRAME_RATE':
      return ['Lowest', 'Highest'];
    case 'STATUS':
      return ['Unwatched first', 'Watched first'];
  }
}

export function sortMediaEntries(items: MediaEntry[], sort: LibrarySort, ascending: boolean): MediaEntry[] {
  const dir = ascending ? 1 : -1;
  return [...items].sort((a, b) => {
    let cmp = 0;
    switch (sort) {
      case 'RECENT':
        cmp = a.addedAt - b.addedAt;
        break;
      case 'NAME':
      case 'FRAME_RATE':
        cmp = a.title.toLowerCase().localeCompare(b.title.toLowerCase());
        break;
      case 'DURATION':
        cmp = a.durationMs - b.durationMs;
        break;
      case 'SIZE':
        cmp = a.fileSizeBytes - b.fileSizeBytes;
        break;
      case 'PLAYED_TIME':
        cmp = a.lastPlayedAt - b.lastPlayedAt;
        break;
      case 'STATUS': {
        const pa = a.durationMs > 0 ? a.lastPositionMs / a.durationMs : 0;
        const pb = b.durationMs > 0 ? b.lastPositionMs / b.durationMs : 0;
        cmp = pa - pb;
        break;
      }
      case 'RESOLUTION':
        cmp = a.width * a.height - b.width * b.height;
        break;
      case 'PATH':
        cmp = `${a.folderName}/${a.title}`.toLowerCase().localeCompare(`${b.folderName}/${b.title}`.toLowerCase());
        break;
      case 'TYPE':
        cmp = getFormatBadge(a).localeCompare(getFormatBadge(b));
        break;
    }
    return cmp * dir;
  });
}

export async function sha256Hex(input: string): Promise<string> {
  const encoder = new TextEncoder();
  const data = encoder.encode(input);
  const hashBuffer = await crypto.subtle.digest('SHA-256', data);
  return Array.from(new Uint8Array(hashBuffer))
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
}
