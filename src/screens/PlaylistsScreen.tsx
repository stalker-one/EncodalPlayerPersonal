import React, { useState } from 'react';
import { ChevronDown, ChevronRight, ListMusic, Play, Plus, Trash2, X } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { ScreenTopBar } from '../components/MediaDialogs';
import { formatDuration } from '../utils/format';

export const PlaylistsScreen: React.FC = () => {
  const {
    playlists,
    entries,
    createPlaylist,
    deletePlaylist,
    playPlaylist,
    removeMediaFromPlaylist,
    goBack,
    setShowCreatePlaylistModal,
  } = useApp();

  const [expandedId, setExpandedId] = useState<string | null>(null);

  return (
    <div className="h-full flex flex-col">
      <ScreenTopBar
        title="Video & Media Playlists"
        subtitle={`${playlists.length} saved playlist${playlists.length === 1 ? '' : 's'}`}
        onBack={goBack}
        actions={
          <button
            type="button"
            onClick={() => setShowCreatePlaylistModal(true)}
            className="px-3 py-1.5 rounded-xl text-xs font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] flex items-center gap-1"
          >
            <Plus className="w-3.5 h-3.5" />
            New
          </button>
        }
      />

      <div className="flex-1 overflow-y-auto p-4 sm:p-6 space-y-3">
        {playlists.length === 0 ? (
          <div className="py-20 text-center space-y-3">
            <ListMusic className="w-12 h-12 mx-auto text-[var(--encodal-text-muted)] opacity-50" />
            <p className="text-sm text-[var(--encodal-text-muted)]">No playlists yet. Tap New to organize your videos or tracks.</p>
            <button
              type="button"
              onClick={() => createPlaylist('Watch Later')}
              className="px-4 py-2 rounded-xl text-xs font-bold bg-[var(--encodal-surface-elevated)] border border-[var(--encodal-outline)]"
            >
              Create "Watch Later"
            </button>
          </div>
        ) : (
          playlists.map((pl) => {
            const expanded = expandedId === pl.id;
            const resolved = pl.mediaIds
              .map((id) => entries.find((e) => e.id === id))
              .filter((e): e is NonNullable<typeof e> => Boolean(e));

            return (
              <div
                key={pl.id}
                className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] overflow-hidden"
              >
                <div
                  onClick={() => setExpandedId(expanded ? null : pl.id)}
                  className="flex items-center gap-3 p-4 cursor-pointer hover:bg-[var(--encodal-surface-elevated)]/40"
                >
                  <div className="w-11 h-11 rounded-xl bg-[var(--encodal-primary)]/15 text-[var(--encodal-primary)] flex items-center justify-center shrink-0">
                    <ListMusic className="w-5 h-5" />
                  </div>
                  <div className="flex-1 min-w-0">
                    <h3 className="font-semibold text-base truncate">{pl.name}</h3>
                    <p className="text-xs text-[var(--encodal-text-muted)]">{resolved.length} items</p>
                  </div>
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      playPlaylist(pl.id);
                    }}
                    className="px-3 py-1.5 rounded-xl text-xs font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] flex items-center gap-1"
                  >
                    <Play className="w-3.5 h-3.5 fill-current" />
                    Play
                  </button>
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      deletePlaylist(pl.id);
                    }}
                    className="p-2 rounded-xl text-rose-500 hover:bg-rose-500/10"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                  {expanded ? <ChevronDown className="w-4 h-4" /> : <ChevronRight className="w-4 h-4" />}
                </div>

                {expanded && (
                  <div className="border-t border-[var(--encodal-outline-variant)] divide-y divide-[var(--encodal-outline-variant)]/50">
                    {resolved.length === 0 ? (
                      <div className="p-4 text-xs text-[var(--encodal-text-muted)]">No valid media items in this playlist.</div>
                    ) : (
                      resolved.map((item, idx) => (
                        <div key={item.id} className="flex items-center justify-between px-4 py-2.5 text-sm">
                          <button
                            type="button"
                            onClick={() => playPlaylist(pl.id, idx)}
                            className="flex-1 text-left truncate font-medium hover:text-[var(--encodal-primary)]"
                          >
                            {idx + 1}. {item.title}
                            {item.durationMs > 0 ? (
                              <span className="ml-2 text-xs font-mono-tabular text-[var(--encodal-text-muted)]">
                                {formatDuration(item.durationMs)}
                              </span>
                            ) : null}
                          </button>
                          <button
                            type="button"
                            onClick={() => removeMediaFromPlaylist(pl.id, item.id)}
                            className="p-1.5 rounded-lg text-[var(--encodal-text-muted)] hover:text-rose-500"
                          >
                            <X className="w-3.5 h-3.5" />
                          </button>
                        </div>
                      ))
                    )}
                  </div>
                )}
              </div>
            );
          })
        )}
      </div>
    </div>
  );
};
