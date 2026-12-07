import React from 'react';
import { Film, Globe, Image as ImageIcon, Music } from 'lucide-react';
import type { MediaEntry } from '../types/media';
import { formatDuration, getFormatBadge } from '../utils/format';

interface MediaThumbProps {
  entry: MediaEntry;
  showDuration?: boolean;
  showThumbnails?: boolean;
  showFormatBadge?: boolean;
  className?: string;
}

export const MediaThumb: React.FC<MediaThumbProps> = ({
  entry,
  showDuration = true,
  showThumbnails = true,
  showFormatBadge = false,
  className = 'w-28 h-16',
}) => {
  const thumbSrc = showThumbnails ? entry.thumbnailDataUrl || (entry.isImage ? entry.uri : undefined) : undefined;
  const badge = getFormatBadge(entry);

  return (
    <div
      className={`relative overflow-hidden rounded-xl border border-[var(--encodal-outline)] bg-[var(--encodal-surface-elevated)] shrink-0 flex items-center justify-center ${className}`}
    >
      {thumbSrc ? (
        <img src={thumbSrc} alt={entry.title} className="w-full h-full object-cover" loading="lazy" />
      ) : (
        <div className="flex flex-col items-center justify-center text-[var(--encodal-text-muted)]">
          {entry.isStream ? (
            <Globe className="w-6 h-6 text-[#0084FF]" />
          ) : entry.isAudioOnly ? (
            <Music className="w-6 h-6 text-[#A78BFA]" />
          ) : entry.isImage ? (
            <ImageIcon className="w-6 h-6 text-[#34D399]" />
          ) : (
            <Film className="w-6 h-6 text-[#0084FF]" />
          )}
        </div>
      )}

      {showFormatBadge && (
        <span className="absolute top-1 left-1 px-1.5 py-0.5 text-[9px] font-bold rounded bg-black/75 text-white tracking-wide">
          {badge}
        </span>
      )}

      {showDuration && entry.durationMs > 0 && !entry.isImage && (
        <span className="absolute bottom-1 right-1 px-1.5 py-0.5 text-[10px] font-semibold font-mono-tabular rounded bg-black/80 text-white">
          {formatDuration(entry.durationMs)}
        </span>
      )}

      {entry.durationMs > 0 && entry.lastPositionMs > 1500 && !entry.isImage && (
        <div className="absolute bottom-0 left-0 right-0 h-1 bg-black/40">
          <div
            className="h-full bg-[var(--encodal-primary)]"
            style={{ width: `${Math.min(100, Math.round((entry.lastPositionMs / entry.durationMs) * 100))}%` }}
          />
        </div>
      )}
    </div>
  );
};
