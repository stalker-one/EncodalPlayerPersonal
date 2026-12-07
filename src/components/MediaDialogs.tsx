import React, { useState } from 'react';
import {
  ArrowLeft,
  ArrowUpDown,
  Check,
  Edit3,
  FolderPlus,
  Globe,
  Heart,
  Info,
  Link2,
  ListPlus,
  Lock,
  Play,
  RotateCcw,
  Share2,
  Trash2,
  X,
  ZoomIn,
  ZoomOut,
} from 'lucide-react';
import type { LibraryFilter, LibrarySort, ListViewMode, MediaEntry, PlaylistItem } from '../types/media';
import { LIBRARY_SORT_LABELS } from '../types/media';
import { formatDuration, formatFileSize, getFormatBadge, getResolutionLabel, sortDirectionLabels } from '../utils/format';

export const ScreenTopBar: React.FC<{
  title: string;
  subtitle?: string;
  onBack?: () => void;
  actions?: React.ReactNode;
}> = ({ title, subtitle, onBack, actions }) => (
  <header className="w-full border-b border-[var(--encodal-outline-variant)] bg-gradient-to-b from-[color-mix(in_srgb,var(--encodal-primary)_18%,transparent)] to-[var(--encodal-bg)]">
    <div className="flex items-center gap-2 px-3 sm:px-5 py-3.5">
      {onBack && (
        <button
          type="button"
          onClick={onBack}
          aria-label="Back"
          className="p-2 rounded-xl hover:bg-[var(--encodal-surface-elevated)] text-[var(--encodal-text)] transition"
        >
          <ArrowLeft className="w-5 h-5" />
        </button>
      )}
      <div className="flex-1 min-w-0">
        <h1 className="font-display text-xl sm:text-2xl font-bold truncate text-[var(--encodal-text)]">{title}</h1>
        {subtitle && <p className="text-xs sm:text-sm text-[var(--encodal-text-muted)] truncate">{subtitle}</p>}
      </div>
      {actions && <div className="flex items-center gap-1.5">{actions}</div>}
    </div>
  </header>
);

export const AddStreamDialog: React.FC<{
  open: boolean;
  onClose: () => void;
  onConfirm: (url: string, title?: string) => void;
}> = ({ open, onClose, onConfirm }) => {
  const [url, setUrl] = useState('');
  const [title, setTitle] = useState('');
  if (!open) return null;

  const isValid =
    url.trim().toLowerCase().startsWith('http://') ||
    url.trim().toLowerCase().startsWith('https://') ||
    url.trim().toLowerCase().startsWith('rtsp://');

  return (
    <div className="fixed inset-0 z-50 bg-black/70 backdrop-blur-sm flex items-center justify-center p-4" onClick={onClose}>
      <div
        className="w-full max-w-md rounded-3xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-6 space-y-4 shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <div className="w-10 h-10 rounded-xl bg-[var(--encodal-primary)]/15 flex items-center justify-center text-[var(--encodal-primary)]">
              <Globe className="w-5 h-5" />
            </div>
            <div>
              <h3 className="font-display font-bold text-lg">Add Network Stream</h3>
              <p className="text-xs text-[var(--encodal-text-muted)]">HLS (.m3u8), MP4, WebM, Audio URL</p>
            </div>
          </div>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg hover:bg-[var(--encodal-surface-elevated)]">
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="space-y-3">
          <div>
            <label className="text-xs font-semibold text-[var(--encodal-text-muted)] block mb-1">Stream URL</label>
            <div className="flex items-center gap-2 rounded-xl border border-[var(--encodal-outline)] bg-[var(--encodal-bg)] px-3 py-2.5">
              <Link2 className="w-4 h-4 text-[var(--encodal-text-muted)] shrink-0" />
              <input
                type="url"
                value={url}
                onChange={(e) => setUrl(e.target.value)}
                placeholder="https://example.com/playlist.m3u8"
                className="w-full bg-transparent text-sm outline-none"
                autoFocus
              />
            </div>
          </div>
          <div>
            <label className="text-xs font-semibold text-[var(--encodal-text-muted)] block mb-1">Custom Name (optional)</label>
            <input
              type="text"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="Live Event / Channel Name"
              className="w-full rounded-xl border border-[var(--encodal-outline)] bg-[var(--encodal-bg)] px-3 py-2.5 text-sm outline-none"
            />
          </div>
        </div>

        <div className="flex justify-end gap-2 pt-2">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 rounded-xl text-sm font-semibold hover:bg-[var(--encodal-surface-elevated)]"
          >
            Cancel
          </button>
          <button
            type="button"
            disabled={!isValid}
            onClick={() => {
              onConfirm(url.trim(), title.trim() || undefined);
              setUrl('');
              setTitle('');
              onClose();
            }}
            className="px-5 py-2 rounded-xl text-sm font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] disabled:opacity-40"
          >
            Stream Now
          </button>
        </div>
      </div>
    </div>
  );
};

export const CreatePlaylistDialog: React.FC<{
  open: boolean;
  onClose: () => void;
  onCreate: (name: string) => void;
}> = ({ open, onClose, onCreate }) => {
  const [name, setName] = useState('');
  if (!open) return null;

  return (
    <div className="fixed inset-0 z-50 bg-black/70 backdrop-blur-sm flex items-center justify-center p-4" onClick={onClose}>
      <div
        className="w-full max-w-sm rounded-3xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-6 space-y-4 shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        <h3 className="font-display font-bold text-lg">Create New Playlist</h3>
        <input
          type="text"
          value={name}
          onChange={(e) => setName(e.target.value)}
          placeholder="Playlist name..."
          className="w-full rounded-xl border border-[var(--encodal-outline)] bg-[var(--encodal-bg)] px-3.5 py-2.5 text-sm outline-none"
          autoFocus
        />
        <div className="flex justify-end gap-2">
          <button type="button" onClick={onClose} className="px-4 py-2 rounded-xl text-sm font-semibold">
            Cancel
          </button>
          <button
            type="button"
            disabled={!name.trim()}
            onClick={() => {
              onCreate(name.trim());
              setName('');
              onClose();
            }}
            className="px-5 py-2 rounded-xl text-sm font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] disabled:opacity-40"
          >
            Create
          </button>
        </div>
      </div>
    </div>
  );
};

export const AddToPlaylistDialog: React.FC<{
  entry: MediaEntry | null;
  playlists: PlaylistItem[];
  onClose: () => void;
  onSelectPlaylist: (playlistId: string) => void;
  onCreatePlaylist: (name: string) => PlaylistItem;
}> = ({ entry, playlists, onClose, onSelectPlaylist, onCreatePlaylist }) => {
  const [newName, setNewName] = useState('');
  if (!entry) return null;

  return (
    <div className="fixed inset-0 z-50 bg-black/70 backdrop-blur-sm flex items-center justify-center p-4" onClick={onClose}>
      <div
        className="w-full max-w-md rounded-3xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-6 space-y-4 shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between">
          <div>
            <h3 className="font-display font-bold text-lg">Add to Playlist</h3>
            <p className="text-xs text-[var(--encodal-text-muted)] truncate max-w-xs">{entry.title}</p>
          </div>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg hover:bg-[var(--encodal-surface-elevated)]">
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="flex gap-2">
          <input
            type="text"
            value={newName}
            onChange={(e) => setNewName(e.target.value)}
            placeholder="Quick create playlist..."
            className="flex-1 rounded-xl border border-[var(--encodal-outline)] bg-[var(--encodal-bg)] px-3 py-2 text-sm outline-none"
          />
          <button
            type="button"
            disabled={!newName.trim()}
            onClick={() => {
              const pl = onCreatePlaylist(newName.trim());
              onSelectPlaylist(pl.id);
              setNewName('');
              onClose();
            }}
            className="px-3.5 py-2 rounded-xl text-xs font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] disabled:opacity-40 flex items-center gap-1"
          >
            <FolderPlus className="w-4 h-4" />
            Add
          </button>
        </div>

        <div className="max-h-60 overflow-y-auto divide-y divide-[var(--encodal-outline-variant)]">
          {playlists.length === 0 ? (
            <p className="py-6 text-center text-sm text-[var(--encodal-text-muted)]">No playlists yet. Create one above.</p>
          ) : (
            playlists.map((pl) => {
              const alreadyIn = pl.mediaIds.includes(entry.id);
              return (
                <button
                  key={pl.id}
                  type="button"
                  onClick={() => {
                    onSelectPlaylist(pl.id);
                    onClose();
                  }}
                  className="w-full flex items-center justify-between py-3 px-2 hover:bg-[var(--encodal-surface-elevated)] rounded-xl text-left"
                >
                  <div>
                    <div className="font-semibold text-sm">{pl.name}</div>
                    <div className="text-xs text-[var(--encodal-text-muted)]">{pl.mediaIds.length} items</div>
                  </div>
                  {alreadyIn && <Check className="w-4 h-4 text-[var(--encodal-primary)]" />}
                </button>
              );
            })
          )}
        </div>
      </div>
    </div>
  );
};

export const MediaInfoDialog: React.FC<{
  entry: MediaEntry | null;
  onClose: () => void;
}> = ({ entry, onClose }) => {
  if (!entry) return null;
  const res = getResolutionLabel(entry.width, entry.height);
  const rows: Array<[string, string]> = [
    ['Title', entry.title],
    ['Folder', entry.folderName],
    ['Format', getFormatBadge(entry)],
    ['MIME Type', entry.mimeType || 'Unknown'],
    ['Duration', entry.durationMs > 0 ? formatDuration(entry.durationMs) : 'N/A'],
    ['Resolution', res ? `${entry.width} × ${entry.height} (${res})` : 'N/A'],
    ['File Size', entry.fileSizeBytes > 0 ? formatFileSize(entry.fileSizeBytes) : 'Stream'],
    ['Added', new Date(entry.addedAt).toLocaleString()],
    ['Source', entry.isStream ? entry.uri : 'Local IndexedDB Vault'],
  ];

  return (
    <div className="fixed inset-0 z-50 bg-black/70 backdrop-blur-sm flex items-center justify-center p-4" onClick={onClose}>
      <div
        className="w-full max-w-md rounded-3xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-6 space-y-4 shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between">
          <h3 className="font-display font-bold text-lg">Media Properties</h3>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg hover:bg-[var(--encodal-surface-elevated)]">
            <X className="w-5 h-5" />
          </button>
        </div>
        <div className="space-y-2.5 text-sm">
          {rows.map(([label, val]) => (
            <div key={label} className="flex justify-between gap-4 border-b border-[var(--encodal-outline-variant)]/60 pb-2">
              <span className="text-[var(--encodal-text-muted)] shrink-0">{label}</span>
              <span className="font-medium text-right break-all">{val}</span>
            </div>
          ))}
        </div>
        <div className="flex justify-end">
          <button
            type="button"
            onClick={onClose}
            className="px-5 py-2 rounded-xl text-sm font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)]"
          >
            Close
          </button>
        </div>
      </div>
    </div>
  );
};

export const ImageViewerDialog: React.FC<{
  entry: MediaEntry | null;
  onClose: () => void;
}> = ({ entry, onClose }) => {
  const [scale, setScale] = useState(1);
  const [offset, setOffset] = useState({ x: 0, y: 0 });
  const [dragging, setDragging] = useState(false);
  const [lastPt, setLastPt] = useState({ x: 0, y: 0 });

  if (!entry) return null;

  const reset = () => {
    setScale(1);
    setOffset({ x: 0, y: 0 });
  };

  return (
    <div className="fixed inset-0 z-50 bg-black flex flex-col select-none">
      <div className="flex items-center justify-between px-4 py-3 bg-gradient-to-b from-black/80 to-transparent z-10 text-white">
        <div className="flex items-center gap-3 min-w-0">
          <button type="button" onClick={onClose} className="p-2 rounded-full bg-white/10 hover:bg-white/20">
            <X className="w-5 h-5" />
          </button>
          <span className="font-semibold truncate">{entry.title}</span>
        </div>
        <div className="flex items-center gap-1.5">
          <button
            type="button"
            onClick={() => setScale((s) => Math.max(1, Number((s - 0.5).toFixed(2))))}
            className="p-2 rounded-full bg-white/10 hover:bg-white/20"
            title="Zoom Out"
          >
            <ZoomOut className="w-4 h-4" />
          </button>
          <span className="text-xs font-mono-tabular px-2">{Math.round(scale * 100)}%</span>
          <button
            type="button"
            onClick={() => setScale((s) => Math.min(5, Number((s + 0.5).toFixed(2))))}
            className="p-2 rounded-full bg-white/10 hover:bg-white/20"
            title="Zoom In"
          >
            <ZoomIn className="w-4 h-4" />
          </button>
          <button type="button" onClick={reset} className="p-2 rounded-full bg-white/10 hover:bg-white/20" title="Reset">
            <RotateCcw className="w-4 h-4" />
          </button>
        </div>
      </div>

      <div
        className="flex-1 flex items-center justify-center overflow-hidden cursor-grab active:cursor-grabbing"
        onDoubleClick={() => {
          if (scale > 1.2) reset();
          else setScale(2.5);
        }}
        onPointerDown={(e) => {
          setDragging(true);
          setLastPt({ x: e.clientX, y: e.clientY });
        }}
        onPointerMove={(e) => {
          if (!dragging || scale <= 1) return;
          setOffset((prev) => ({
            x: prev.x + (e.clientX - lastPt.x),
            y: prev.y + (e.clientY - lastPt.y),
          }));
          setLastPt({ x: e.clientX, y: e.clientY });
        }}
        onPointerUp={() => setDragging(false)}
        onPointerLeave={() => setDragging(false)}
      >
        <img
          src={entry.uri}
          alt={entry.title}
          draggable={false}
          className="max-w-full max-h-full object-contain transition-transform duration-100"
          style={{ transform: `translate(${offset.x}px, ${offset.y}px) scale(${scale})` }}
        />
      </div>
    </div>
  );
};

export const ViewOptionsSheet: React.FC<{
  open: boolean;
  onClose: () => void;
  listViewMode: ListViewMode;
  onListViewMode: (m: ListViewMode) => void;
  isGridMode: boolean;
  onGridMode: (v: boolean) => void;
  filter: LibraryFilter;
  onFilter: (f: LibraryFilter) => void;
  sort: LibrarySort;
  sortAscending: boolean;
  onSort: (s: LibrarySort, asc?: boolean) => void;
  fieldShowSize: boolean;
  fieldShowResolution: boolean;
  fieldShowDate: boolean;
  fieldShowFormat: boolean;
  showLengthOnThumbnail: boolean;
  onToggleField: (field: 'size' | 'resolution' | 'date' | 'format' | 'length') => void;
}> = ({
  open,
  onClose,
  listViewMode,
  onListViewMode,
  isGridMode,
  onGridMode,
  filter,
  onFilter,
  sort,
  sortAscending,
  onSort,
  fieldShowSize,
  fieldShowResolution,
  fieldShowDate,
  fieldShowFormat,
  showLengthOnThumbnail,
  onToggleField,
}) => {
  if (!open) return null;
  const [ascLabel, descLabel] = sortDirectionLabels(sort);

  return (
    <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-sm flex items-end sm:items-center justify-center p-0 sm:p-4" onClick={onClose}>
      <div
        className="w-full max-w-lg max-h-[88vh] overflow-y-auto rounded-t-3xl sm:rounded-3xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-5 space-y-5 shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between">
          <h3 className="font-display font-bold text-lg">View Options</h3>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg hover:bg-[var(--encodal-surface-elevated)]">
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* View Mode */}
        <div className="space-y-2">
          <div className="text-xs font-bold uppercase tracking-wider text-[var(--encodal-text-muted)]">View Mode</div>
          <div className="grid grid-cols-3 gap-2">
            {(
              [
                ['ALL_FOLDERS', 'All Folders'],
                ['FOLDERS', 'Folders Only'],
                ['FILES', 'Files Flat'],
              ] as Array<[ListViewMode, string]>
            ).map(([mode, label]) => (
              <button
                key={mode}
                type="button"
                onClick={() => onListViewMode(mode)}
                className={`py-2 px-3 rounded-xl text-xs font-semibold border transition ${
                  listViewMode === mode
                    ? 'bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] border-transparent'
                    : 'bg-[var(--encodal-bg)] border-[var(--encodal-outline)] text-[var(--encodal-text)]'
                }`}
              >
                {label}
              </button>
            ))}
          </div>
          <div className="grid grid-cols-2 gap-2 pt-1">
            <button
              type="button"
              onClick={() => onGridMode(false)}
              className={`py-2 rounded-xl text-xs font-semibold border ${
                !isGridMode
                  ? 'bg-[var(--encodal-primary)]/15 border-[var(--encodal-primary)] text-[var(--encodal-primary)]'
                  : 'border-[var(--encodal-outline)]'
              }`}
            >
              List Layout
            </button>
            <button
              type="button"
              onClick={() => onGridMode(true)}
              className={`py-2 rounded-xl text-xs font-semibold border ${
                isGridMode
                  ? 'bg-[var(--encodal-primary)]/15 border-[var(--encodal-primary)] text-[var(--encodal-primary)]'
                  : 'border-[var(--encodal-outline)]'
              }`}
            >
              Grid Layout
            </button>
          </div>
        </div>

        {/* Media Filter */}
        <div className="space-y-2">
          <div className="text-xs font-bold uppercase tracking-wider text-[var(--encodal-text-muted)]">Filter Media</div>
          <div className="flex flex-wrap gap-2">
            {(['ALL', 'VIDEOS', 'AUDIO', 'IMAGES', 'STREAMS', 'FAVORITES'] as LibraryFilter[]).map((f) => (
              <button
                key={f}
                type="button"
                onClick={() => onFilter(f)}
                className={`px-3 py-1.5 rounded-xl text-xs font-semibold border ${
                  filter === f
                    ? 'bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] border-transparent'
                    : 'bg-[var(--encodal-bg)] border-[var(--encodal-outline)]'
                }`}
              >
                {f.charAt(0) + f.slice(1).toLowerCase()}
              </button>
            ))}
          </div>
        </div>

        {/* Sort By */}
        <div className="space-y-2">
          <div className="flex items-center justify-between">
            <span className="text-xs font-bold uppercase tracking-wider text-[var(--encodal-text-muted)]">Sort By</span>
            <button
              type="button"
              onClick={() => onSort(sort, !sortAscending)}
              className="flex items-center gap-1 text-xs font-semibold text-[var(--encodal-primary)]"
            >
              <ArrowUpDown className="w-3.5 h-3.5" />
              {sortAscending ? ascLabel : descLabel}
            </button>
          </div>
          <div className="grid grid-cols-2 sm:grid-cols-3 gap-2">
            {(Object.keys(LIBRARY_SORT_LABELS) as LibrarySort[]).map((s) => (
              <button
                key={s}
                type="button"
                onClick={() => onSort(s)}
                className={`py-2 px-3 rounded-xl text-xs font-semibold border text-left truncate ${
                  sort === s
                    ? 'bg-[var(--encodal-primary)]/15 border-[var(--encodal-primary)] text-[var(--encodal-primary)]'
                    : 'bg-[var(--encodal-bg)] border-[var(--encodal-outline)]'
                }`}
              >
                {LIBRARY_SORT_LABELS[s]}
              </button>
            ))}
          </div>
        </div>

        {/* Visible Fields */}
        <div className="space-y-2">
          <div className="text-xs font-bold uppercase tracking-wider text-[var(--encodal-text-muted)]">Display Fields</div>
          <div className="flex flex-wrap gap-2">
            {(
              [
                ['length', 'Duration', showLengthOnThumbnail],
                ['resolution', 'Resolution', fieldShowResolution],
                ['size', 'Size', fieldShowSize],
                ['format', 'Format', fieldShowFormat],
                ['date', 'Date', fieldShowDate],
              ] as const
            ).map(([key, label, active]) => (
              <button
                key={key}
                type="button"
                onClick={() => onToggleField(key)}
                className={`px-3 py-1.5 rounded-xl text-xs font-semibold border flex items-center gap-1.5 ${
                  active
                    ? 'bg-[var(--encodal-primary)]/15 border-[var(--encodal-primary)] text-[var(--encodal-primary)]'
                    : 'border-[var(--encodal-outline)] text-[var(--encodal-text-muted)]'
                }`}
              >
                {active && <Check className="w-3 h-3" />}
                {label}
              </button>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
};

export const MediaActionsSheet: React.FC<{
  entry: MediaEntry | null;
  onClose: () => void;
  onPlay: (entry: MediaEntry) => void;
  onToggleFavorite: (entry: MediaEntry) => void;
  onAddToPlaylist: (entry: MediaEntry) => void;
  onRename: (entry: MediaEntry, newTitle: string) => void;
  onMoveToVault: (entry: MediaEntry) => void;
  onSend: (entry: MediaEntry) => void;
  onShowInfo: (entry: MediaEntry) => void;
  onDelete: (entry: MediaEntry) => void;
}> = ({
  entry,
  onClose,
  onPlay,
  onToggleFavorite,
  onAddToPlaylist,
  onRename,
  onMoveToVault,
  onSend,
  onShowInfo,
  onDelete,
}) => {
  const [renaming, setRenaming] = useState(false);
  const [draftTitle, setDraftTitle] = useState('');

  if (!entry) return null;

  return (
    <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-sm flex items-end sm:items-center justify-center p-0 sm:p-4" onClick={onClose}>
      <div
        className="w-full max-w-md rounded-t-3xl sm:rounded-3xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-5 space-y-3 shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between pb-2 border-b border-[var(--encodal-outline-variant)]">
          <div className="min-w-0 pr-2">
            <h4 className="font-display font-bold truncate">{entry.title}</h4>
            <p className="text-xs text-[var(--encodal-text-muted)]">
              {entry.folderName} • {getFormatBadge(entry)}
            </p>
          </div>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg hover:bg-[var(--encodal-surface-elevated)]">
            <X className="w-5 h-5" />
          </button>
        </div>

        {renaming ? (
          <div className="space-y-3 py-2">
            <input
              type="text"
              value={draftTitle}
              onChange={(e) => setDraftTitle(e.target.value)}
              className="w-full rounded-xl border border-[var(--encodal-outline)] bg-[var(--encodal-bg)] px-3.5 py-2.5 text-sm outline-none"
              autoFocus
            />
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setRenaming(false)} className="px-3 py-1.5 rounded-xl text-xs font-semibold">
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  onRename(entry, draftTitle);
                  setRenaming(false);
                  onClose();
                }}
                className="px-4 py-1.5 rounded-xl text-xs font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)]"
              >
                Save Name
              </button>
            </div>
          </div>
        ) : (
          <div className="space-y-1">
            {[
              { icon: Play, label: 'Play Now', onClick: () => { onPlay(entry); onClose(); } },
              {
                icon: Heart,
                label: entry.isFavorite ? 'Remove from Favorites' : 'Add to Favorites',
                onClick: () => { onToggleFavorite(entry); onClose(); },
              },
              { icon: ListPlus, label: 'Add to Playlist', onClick: () => { onAddToPlaylist(entry); onClose(); } },
              {
                icon: Edit3,
                label: 'Rename',
                onClick: () => { setDraftTitle(entry.title); setRenaming(true); },
              },
              ...(!entry.isStream
                ? [{ icon: Lock, label: 'Move to Private Folder', onClick: () => { onMoveToVault(entry); onClose(); } }]
                : []),
              { icon: Share2, label: 'Send via File Transfer', onClick: () => { onSend(entry); onClose(); } },
              { icon: Info, label: 'Properties', onClick: () => { onShowInfo(entry); onClose(); } },
              {
                icon: Trash2,
                label: 'Move to Recycle Bin',
                danger: true,
                onClick: () => { onDelete(entry); onClose(); },
              },
            ].map((item) => {
              const Icon = item.icon;
              return (
                <button
                  key={item.label}
                  type="button"
                  onClick={item.onClick}
                  className={`w-full flex items-center gap-3 px-3.5 py-2.5 rounded-xl text-sm font-medium hover:bg-[var(--encodal-surface-elevated)] transition ${
                    item.danger ? 'text-rose-500' : 'text-[var(--encodal-text)]'
                  }`}
                >
                  <Icon className="w-4 h-4 shrink-0" />
                  <span>{item.label}</span>
                </button>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
};
