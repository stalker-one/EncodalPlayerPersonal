import React, { useMemo, useState } from 'react';
import { Globe, Heart, Link2, MoreVertical, Play } from 'lucide-react';
import { useApp } from '../context/AppContext';
import type { MediaEntry } from '../types/media';
import { MediaThumb } from '../components/MediaThumb';
import { MediaActionsSheet } from '../components/MediaDialogs';
import { getFormatBadge } from '../utils/format';

export const StreamsScreen: React.FC = () => {
  const {
    entries,
    addStream,
    loadSampleStreams,
    playMedia,
    toggleFavorite,
    renameEntry,
    moveMediaToVault,
    softDeleteToBin,
    setPendingPlaylistMedia,
    setInfoMedia,
    setSelectedTransferIds,
    navigateToTab,
  } = useApp();

  const [url, setUrl] = useState('');
  const [title, setTitle] = useState('');
  const [menuEntry, setMenuEntry] = useState<MediaEntry | null>(null);

  const streams = useMemo(() => entries.filter((e) => e.isStream), [entries]);
  const isValidUrl =
    url.trim().toLowerCase().startsWith('http://') ||
    url.trim().toLowerCase().startsWith('https://') ||
    url.trim().toLowerCase().startsWith('rtsp://');

  return (
    <div className="h-full overflow-y-auto p-4 sm:p-6 pb-24 space-y-4">
      {/* Encodal Tube Hero Card */}
      <div className="rounded-3xl bg-[var(--encodal-surface)] border border-[#0084FF]/30 p-5 space-y-3">
        <div className="flex items-center gap-3">
          <div className="w-12 h-12 rounded-2xl bg-[#0084FF] text-[#090B0E] flex items-center justify-center shrink-0">
            <Play className="w-7 h-7 fill-current" />
          </div>
          <div className="flex-1 min-w-0">
            <h1 className="font-display text-xl sm:text-2xl font-extrabold">Encodal Tube</h1>
            <p className="text-[11px] font-bold tracking-widest text-[#0084FF] uppercase">Online Media Player</p>
          </div>
          <span className="px-2.5 py-1.5 rounded-lg bg-[#0084FF]/15 text-[#0084FF] text-[11px] font-bold shrink-0">
            VIP • FREE
          </span>
        </div>

        <p className="text-sm text-[var(--encodal-text-secondary)]">
          Your streams, one-tap playback. Add an online media link or open a saved stream below.
        </p>

        <div className="flex flex-wrap gap-2">
          {['HLS', 'DASH', 'MP4', 'MKV', 'RTSP'].map((fmt) => (
            <span key={fmt} className="px-2.5 py-1 rounded-lg bg-[#0084FF]/12 text-[#0084FF] text-[11px] font-bold">
              {fmt}
            </span>
          ))}
        </div>

        <div className="text-xs text-[var(--encodal-text-muted)]">
          {streams.length} saved stream{streams.length === 1 ? '' : 's'}
        </div>
      </div>

      {/* Add Stream Card */}
      <div className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-4 sm:p-5 space-y-3">
        <div>
          <label className="text-xs font-semibold text-[var(--encodal-text-muted)] block mb-1">Paste Stream URL</label>
          <div className="flex items-center gap-2 rounded-xl border border-[var(--encodal-outline)] bg-[var(--encodal-bg)] px-3 py-2.5">
            <Link2 className="w-4 h-4 text-[var(--encodal-text-muted)] shrink-0" />
            <input
              type="url"
              value={url}
              onChange={(e) => setUrl(e.target.value)}
              placeholder="https://example.com/playlist.m3u8"
              className="w-full bg-transparent text-sm outline-none"
            />
          </div>
        </div>

        <div>
          <label className="text-xs font-semibold text-[var(--encodal-text-muted)] block mb-1">Custom Name (optional)</label>
          <input
            type="text"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            placeholder="Custom stream title"
            className="w-full rounded-xl border border-[var(--encodal-outline)] bg-[var(--encodal-bg)] px-3 py-2.5 text-sm outline-none"
          />
        </div>

        <div className="flex items-center gap-2.5 pt-1">
          <button
            type="button"
            disabled={!isValidUrl}
            onClick={() => {
              addStream(url.trim(), title.trim() || null, true);
              setUrl('');
              setTitle('');
            }}
            className="flex-1 py-2.5 px-4 rounded-xl bg-[#0084FF] text-[#090B0E] font-bold text-sm flex items-center justify-center gap-2 disabled:opacity-40"
          >
            <Play className="w-4 h-4 fill-current" />
            Stream Now
          </button>
          <button
            type="button"
            onClick={loadSampleStreams}
            className="py-2.5 px-4 rounded-xl border border-[var(--encodal-outline)] bg-[var(--encodal-surface-elevated)] font-semibold text-sm flex items-center gap-2"
          >
            <Globe className="w-4 h-4 text-[#0084FF]" />
            Samples
          </button>
        </div>
      </div>

      {/* Saved Streams List */}
      <div className="space-y-2.5">
        <h2 className="font-display font-bold text-base">Saved Streams ({streams.length})</h2>
        {streams.length === 0 ? (
          <p className="text-sm text-[var(--encodal-text-muted)] py-4">
            No saved streams yet. Paste a media URL above or tap Samples to test HLS/MP4 playback.
          </p>
        ) : (
          streams.map((stream) => (
            <div
              key={stream.id}
              onClick={() => playMedia(stream, streams)}
              className="flex items-center gap-3 p-3 rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] hover:border-[var(--encodal-outline)] cursor-pointer transition"
            >
              <MediaThumb entry={stream} showFormatBadge className="w-28 h-16" />
              <div className="flex-1 min-w-0">
                <h4 className="font-semibold text-sm truncate">{stream.title}</h4>
                <p className="text-xs text-[var(--encodal-text-muted)] truncate mt-0.5">{stream.uri}</p>
                <span className="inline-block mt-1 px-1.5 py-0.5 rounded bg-[#0084FF]/15 text-[#0084FF] text-[10px] font-bold">
                  {getFormatBadge(stream)}
                </span>
              </div>
              <div className="flex items-center gap-1" onClick={(e) => e.stopPropagation()}>
                <button
                  type="button"
                  onClick={() => toggleFavorite(stream)}
                  className="p-2 rounded-xl hover:bg-[var(--encodal-surface-elevated)]"
                >
                  <Heart
                    className={`w-4 h-4 ${
                      stream.isFavorite ? 'fill-rose-500 text-rose-500' : 'text-[var(--encodal-text-muted)]'
                    }`}
                  />
                </button>
                <button
                  type="button"
                  onClick={() => setMenuEntry(stream)}
                  className="p-2 rounded-xl hover:bg-[var(--encodal-surface-elevated)]"
                >
                  <MoreVertical className="w-4 h-4 text-[var(--encodal-text-muted)]" />
                </button>
              </div>
            </div>
          ))
        )}
      </div>

      <MediaActionsSheet
        entry={menuEntry}
        onClose={() => setMenuEntry(null)}
        onPlay={(e) => playMedia(e, streams)}
        onToggleFavorite={toggleFavorite}
        onAddToPlaylist={(e) => setPendingPlaylistMedia(e)}
        onRename={renameEntry}
        onMoveToVault={(e) => void moveMediaToVault(e)}
        onSend={(e) => {
          setSelectedTransferIds([e.id]);
          navigateToTab('transfer');
        }}
        onShowInfo={(e) => setInfoMedia(e)}
        onDelete={softDeleteToBin}
      />
    </div>
  );
};
