import React, { useMemo, useRef, useState } from 'react';
import {
  ArrowUpDown,
  Disc3,
  Folder,
  Heart,
  ListMusic,
  MoreVertical,
  Music,
  Pause,
  Play,
  Plus,
  Search,
  Shuffle,
  Trash2,
  User,
  X,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import type { MediaEntry } from '../types/media';
import { formatDuration, getFormatBadge } from '../utils/format';
import { MediaActionsSheet } from '../components/MediaDialogs';

type MusicTab = 'tracks' | 'playlists' | 'albums' | 'artists' | 'folders';

export const MusicScreen: React.FC = () => {
  const {
    entries,
    playlists,
    deletePlaylist,
    playMedia,
    playPlaylist,
    activeMedia,
    activePlayerMode,
    isPlaying,
    togglePlayPause,
    navigate,
    toggleFavorite,
    renameEntry,
    moveMediaToVault,
    softDeleteToBin,
    setPendingPlaylistMedia,
    setInfoMedia,
    setSelectedTransferIds,
    navigateToTab,
    importFiles,
    setShowCreatePlaylistModal,
  } = useApp();

  const [activeTab, setActiveTab] = useState<MusicTab>('tracks');
  const [search, setSearch] = useState('');
  const [sortAsc, setSortAsc] = useState(true);
  const [menuEntry, setMenuEntry] = useState<MediaEntry | null>(null);
  const audioPickerRef = useRef<HTMLInputElement | null>(null);

  const audioTracks = useMemo(() => {
    const q = search.trim().toLowerCase();
    return entries
      .filter((e) => e.isAudioOnly)
      .filter((e) => !q || e.title.toLowerCase().includes(q) || (e.artist && e.artist.toLowerCase().includes(q)))
      .sort((a, b) => (sortAsc ? a.title.localeCompare(b.title) : b.title.localeCompare(a.title)));
  }, [entries, search, sortAsc]);

  const albums = useMemo(() => {
    const map = new Map<string, MediaEntry[]>();
    for (const t of audioTracks) {
      const key = t.album || t.folderName || 'Unknown Album';
      const arr = map.get(key) ?? [];
      arr.push(t);
      map.set(key, arr);
    }
    return Array.from(map.entries());
  }, [audioTracks]);

  const artists = useMemo(() => {
    const map = new Map<string, MediaEntry[]>();
    for (const t of audioTracks) {
      const key = t.artist || 'Unknown Artist';
      const arr = map.get(key) ?? [];
      arr.push(t);
      map.set(key, arr);
    }
    return Array.from(map.entries());
  }, [audioTracks]);

  const folders = useMemo(() => {
    const map = new Map<string, MediaEntry[]>();
    for (const t of audioTracks) {
      const key = t.folderName || 'Music';
      const arr = map.get(key) ?? [];
      arr.push(t);
      map.set(key, arr);
    }
    return Array.from(map.entries());
  }, [audioTracks]);

  const shuffleAll = () => {
    if (audioTracks.length === 0) return;
    const shuffled = [...audioTracks].sort(() => Math.random() - 0.5);
    playMedia(shuffled[0], shuffled, true);
  };

  return (
    <div className="h-full flex flex-col">
      <input
        ref={audioPickerRef}
        type="file"
        multiple
        accept="audio/*,.mp3,.flac,.aac,.m4a,.ogg,.wav,.opus"
        className="hidden"
        onChange={(e) => {
          if (e.target.files?.length) void importFiles(e.target.files, 'Music');
          e.target.value = '';
        }}
      />

      <header className="px-4 sm:px-6 pt-4 pb-3 border-b border-[var(--encodal-outline-variant)] space-y-3">
        <div className="flex items-center justify-between gap-3">
          <div>
            <h1 className="font-display text-xl font-bold">Music & Playlists</h1>
            <p className="text-xs text-[var(--encodal-text-muted)]">
              {audioTracks.length} audio track{audioTracks.length === 1 ? '' : 's'} • {playlists.length} playlist
              {playlists.length === 1 ? '' : 's'}
            </p>
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => audioPickerRef.current?.click()}
              className="px-3 py-2 rounded-xl text-xs font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] flex items-center gap-1.5"
            >
              <Plus className="w-3.5 h-3.5" />
              Add Audio
            </button>
            {audioTracks.length > 0 && (
              <button
                type="button"
                onClick={shuffleAll}
                className="px-3 py-2 rounded-xl text-xs font-semibold bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] flex items-center gap-1.5"
              >
                <Shuffle className="w-3.5 h-3.5 text-[var(--encodal-primary)]" />
                Shuffle All
              </button>
            )}
          </div>
        </div>

        {/* Search & Sort */}
        <div className="flex items-center gap-2">
          <div className="flex-1 flex items-center gap-2 rounded-xl border border-[var(--encodal-outline)] bg-[var(--encodal-surface)] px-3 py-2">
            <Search className="w-4 h-4 text-[var(--encodal-text-muted)] shrink-0" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Filter tracks, artists, albums..."
              className="w-full bg-transparent text-sm outline-none"
            />
            {search && (
              <button type="button" onClick={() => setSearch('')}>
                <X className="w-4 h-4 text-[var(--encodal-text-muted)]" />
              </button>
            )}
          </div>
          <button
            type="button"
            onClick={() => setSortAsc((v) => !v)}
            className="p-2.5 rounded-xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)]"
            title="Toggle sort direction"
          >
            <ArrowUpDown className="w-4 h-4" />
          </button>
        </div>

        {/* 5 Tabs */}
        <div className="flex gap-1.5 overflow-x-auto pb-0.5">
          {(
            [
              ['tracks', 'Tracks'],
              ['playlists', 'Playlists'],
              ['albums', 'Albums'],
              ['artists', 'Artists'],
              ['folders', 'Folders'],
            ] as Array<[MusicTab, string]>
          ).map(([key, label]) => (
            <button
              key={key}
              type="button"
              onClick={() => setActiveTab(key)}
              className={`px-3.5 py-1.5 rounded-xl text-xs font-semibold transition shrink-0 ${
                activeTab === key
                  ? 'bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)]'
                  : 'bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] text-[var(--encodal-text-muted)]'
              }`}
            >
              {label}
            </button>
          ))}
        </div>
      </header>

      <div className="flex-1 overflow-y-auto px-4 sm:px-6 py-4 pb-24 space-y-2.5">
        {activeTab === 'tracks' && (
          <>
            {audioTracks.length === 0 ? (
              <div className="py-16 text-center space-y-3">
                <Disc3 className="w-12 h-12 mx-auto text-[var(--encodal-text-muted)] opacity-50" />
                <p className="text-sm text-[var(--encodal-text-muted)]">
                  No audio tracks yet. Import MP3, FLAC, AAC, or WAV files to play with the Vinyl Deck & 5-band Equalizer.
                </p>
              </div>
            ) : (
              audioTracks.map((track) => {
                const isCurrent = activeMedia?.id === track.id;
                return (
                  <div
                    key={track.id}
                    onClick={() => playMedia(track, audioTracks, true)}
                    className={`flex items-center gap-3 p-3 rounded-2xl border cursor-pointer transition ${
                      isCurrent
                        ? 'bg-[var(--encodal-primary)]/12 border-[var(--encodal-primary)]'
                        : 'bg-[var(--encodal-surface)] border-[var(--encodal-outline-variant)] hover:border-[var(--encodal-outline)]'
                    }`}
                  >
                    <div className="w-11 h-11 rounded-xl bg-[#A78BFA]/15 text-[#A78BFA] flex items-center justify-center shrink-0">
                      <Music className="w-5 h-5" />
                    </div>
                    <div className="flex-1 min-w-0">
                      <h4 className="font-semibold text-sm truncate">{track.title}</h4>
                      <p className="text-xs text-[var(--encodal-text-muted)] truncate">
                        {track.artist || track.folderName} • {getFormatBadge(track)}
                        {track.durationMs > 0 ? ` • ${formatDuration(track.durationMs)}` : ''}
                      </p>
                    </div>
                    <div className="flex items-center gap-1" onClick={(e) => e.stopPropagation()}>
                      <button
                        type="button"
                        onClick={() => toggleFavorite(track)}
                        className="p-2 rounded-xl hover:bg-[var(--encodal-surface-elevated)]"
                      >
                        <Heart
                          className={`w-4 h-4 ${
                            track.isFavorite ? 'fill-rose-500 text-rose-500' : 'text-[var(--encodal-text-muted)]'
                          }`}
                        />
                      </button>
                      <button
                        type="button"
                        onClick={() => setMenuEntry(track)}
                        className="p-2 rounded-xl hover:bg-[var(--encodal-surface-elevated)]"
                      >
                        <MoreVertical className="w-4 h-4 text-[var(--encodal-text-muted)]" />
                      </button>
                    </div>
                  </div>
                );
              })
            )}
          </>
        )}

        {activeTab === 'playlists' && (
          <div className="space-y-3">
            <div className="flex justify-between items-center">
              <span className="text-xs font-bold uppercase tracking-wider text-[var(--encodal-text-muted)]">
                Your Playlists ({playlists.length})
              </span>
              <button
                type="button"
                onClick={() => setShowCreatePlaylistModal(true)}
                className="px-3 py-1.5 rounded-xl text-xs font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] flex items-center gap-1"
              >
                <Plus className="w-3.5 h-3.5" />
                New Playlist
              </button>
            </div>

            {playlists.length === 0 ? (
              <div className="py-12 text-center text-sm text-[var(--encodal-text-muted)]">
                No playlists created yet. Create one or add any video/track from its menu.
              </div>
            ) : (
              playlists.map((pl) => (
                <div
                  key={pl.id}
                  className="flex items-center gap-3.5 p-3.5 rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)]"
                >
                  <div className="w-12 h-12 rounded-2xl bg-[var(--encodal-primary)]/15 text-[var(--encodal-primary)] flex items-center justify-center shrink-0">
                    <ListMusic className="w-6 h-6" />
                  </div>
                  <div className="flex-1 min-w-0">
                    <h4 className="font-semibold text-base truncate">{pl.name}</h4>
                    <p className="text-xs text-[var(--encodal-text-muted)]">{pl.mediaIds.length} items</p>
                  </div>
                  <button
                    type="button"
                    onClick={() => playPlaylist(pl.id)}
                    className="px-3.5 py-2 rounded-xl text-xs font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] flex items-center gap-1"
                  >
                    <Play className="w-3.5 h-3.5 fill-current" />
                    Play
                  </button>
                  <button
                    type="button"
                    onClick={() => deletePlaylist(pl.id)}
                    className="p-2 rounded-xl text-rose-500 hover:bg-rose-500/10"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              ))
            )}
          </div>
        )}

        {(activeTab === 'albums' || activeTab === 'artists' || activeTab === 'folders') && (
          <div className="space-y-2.5">
            {(activeTab === 'albums' ? albums : activeTab === 'artists' ? artists : folders).map(([name, groupTracks]) => {
              const Icon = activeTab === 'albums' ? Disc3 : activeTab === 'artists' ? User : Folder;
              return (
                <div
                  key={name}
                  onClick={() => playMedia(groupTracks[0], groupTracks, true)}
                  className="flex items-center gap-3.5 p-3.5 rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] hover:border-[var(--encodal-outline)] cursor-pointer"
                >
                  <div className="w-11 h-11 rounded-xl bg-[var(--encodal-primary)]/15 text-[var(--encodal-primary)] flex items-center justify-center shrink-0">
                    <Icon className="w-5 h-5" />
                  </div>
                  <div className="flex-1 min-w-0">
                    <h4 className="font-semibold text-sm truncate">{name}</h4>
                    <p className="text-xs text-[var(--encodal-text-muted)]">
                      {groupTracks.length} track{groupTracks.length === 1 ? '' : 's'}
                    </p>
                  </div>
                  <Play className="w-4 h-4 text-[var(--encodal-primary)]" />
                </div>
              );
            })}
            {(activeTab === 'albums' ? albums : activeTab === 'artists' ? artists : folders).length === 0 && (
              <div className="py-12 text-center text-sm text-[var(--encodal-text-muted)]">No grouped audio tracks yet.</div>
            )}
          </div>
        )}
      </div>

      {/* Mini Audio Player Bar */}
      {activeMedia && activePlayerMode === 'audio' && (
        <div
          onClick={() => navigate({ name: 'player', mediaId: activeMedia.id, audio: true })}
          className="mx-3 mb-3 p-3 rounded-2xl bg-[var(--encodal-surface-elevated)] border border-[var(--encodal-outline)] flex items-center gap-3 cursor-pointer shadow-lg"
        >
          <div className={`w-10 h-10 rounded-full bg-[#090B0E] border-2 border-[var(--encodal-primary)] flex items-center justify-center shrink-0 ${isPlaying ? 'animate-vinyl' : 'animate-vinyl-paused'}`}>
            <Disc3 className="w-5 h-5 text-[var(--encodal-primary)]" />
          </div>
          <div className="flex-1 min-w-0">
            <div className="font-semibold text-sm truncate">{activeMedia.title}</div>
            <div className="text-xs text-[var(--encodal-text-muted)] truncate">{activeMedia.artist || activeMedia.folderName}</div>
          </div>
          <button
            type="button"
            onClick={(e) => {
              e.stopPropagation();
              togglePlayPause();
            }}
            className="p-2.5 rounded-xl bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)]"
          >
            {isPlaying ? <Pause className="w-4 h-4 fill-current" /> : <Play className="w-4 h-4 fill-current" />}
          </button>
        </div>
      )}

      <MediaActionsSheet
        entry={menuEntry}
        onClose={() => setMenuEntry(null)}
        onPlay={(e) => playMedia(e, audioTracks, true)}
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
