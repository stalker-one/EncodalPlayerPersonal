import React, { useMemo, useRef, useState } from 'react';
import {
  ArrowLeft,
  Check,
  CheckSquare,
  Folder,
  FolderOpen,
  FolderPlus,
  Globe,
  Grid,
  Heart,
  Link2,
  List,
  MoreVertical,
  Play,
  Plus,
  Search,
  Share2,
  SlidersHorizontal,
  Trash2,
  Upload,
  X,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import type { MediaEntry } from '../types/media';
import { formatDuration, formatFileSize, folderTintFor, getFormatBadge, getResolutionLabel } from '../utils/format';
import { MediaThumb } from '../components/MediaThumb';
import { MediaActionsSheet, ViewOptionsSheet } from '../components/MediaDialogs';

export const LibraryScreen: React.FC = () => {
  const {
    entries,
    visibleEntries,
    folders,
    folderEntries,
    selectedFolder,
    setSelectedFolder,
    searchQuery,
    setSearchQuery,
    filter,
    setFilter,
    isGridMode,
    setGridMode,
    importing,
    importFiles,
    importDirectory,
    loadSampleStreams,
    toggleFavorite,
    softDeleteToBin,
    renameEntry,
    moveMediaToVault,
    playMedia,
    settings,
    updateSettings,
    setSort,
    setListViewMode,
    navigate,
    navigateToTab,
    setShowAddStreamModal,
    setPendingPlaylistMedia,
    setInfoMedia,
    setSelectedTransferIds,
  } = useApp();

  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [showViewOptions, setShowViewOptions] = useState(false);
  const [menuEntry, setMenuEntry] = useState<MediaEntry | null>(null);
  const [selectedIds, setSelectedIds] = useState<string[]>([]);
  const [selectionMode, setSelectionMode] = useState(false);
  const [dragOver, setDragOver] = useState(false);

  const resumeCandidate = useMemo(
    () =>
      [...entries]
        .filter((e) => !e.isImage && e.lastPlayedAt > 0)
        .sort((a, b) => b.lastPlayedAt - a.lastPlayedAt)[0] ?? null,
    [entries]
  );

  const isInsideFolder = selectedFolder !== null && settings.listViewMode !== 'FILES';
  const displayedFiles = isInsideFolder ? folderEntries : visibleEntries;

  const toggleSelectId = (id: string) => {
    setSelectedIds((prev) => {
      const next = prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id];
      if (next.length === 0) setSelectionMode(false);
      return next;
    });
  };

  const handleToggleField = (field: 'size' | 'resolution' | 'date' | 'format' | 'length') => {
    if (field === 'size') updateSettings({ fieldShowSize: !settings.fieldShowSize });
    if (field === 'resolution') updateSettings({ fieldShowResolution: !settings.fieldShowResolution });
    if (field === 'date') updateSettings({ fieldShowDate: !settings.fieldShowDate });
    if (field === 'format') updateSettings({ fieldShowFormat: !settings.fieldShowFormat });
    if (field === 'length') updateSettings({ showLengthOnThumbnail: !settings.showLengthOnThumbnail });
  };

  const renderMediaRow = (entry: MediaEntry) => {
    const selected = selectedIds.includes(entry.id);
    const res = getResolutionLabel(entry.width, entry.height);
    const badge = getFormatBadge(entry);
    const isNew = Date.now() - entry.addedAt < 24 * 60 * 60 * 1000 && entry.lastPlayedAt === 0;

    return (
      <div
        key={entry.id}
        onClick={() => {
          if (selectionMode) toggleSelectId(entry.id);
          else playMedia(entry, displayedFiles);
        }}
        onContextMenu={(e) => {
          e.preventDefault();
          setSelectionMode(true);
          toggleSelectId(entry.id);
        }}
        className={`group flex items-center gap-3 p-2.5 rounded-2xl border transition cursor-pointer ${
          selected
            ? 'bg-[var(--encodal-primary)]/12 border-[var(--encodal-primary)]'
            : 'bg-[var(--encodal-surface)] border-[var(--encodal-outline-variant)] hover:border-[var(--encodal-outline)]'
        }`}
      >
        {selectionMode && (
          <div
            className={`w-5 h-5 rounded-md border flex items-center justify-center shrink-0 ${
              selected
                ? 'bg-[var(--encodal-primary)] border-transparent text-[var(--encodal-on-primary)]'
                : 'border-[var(--encodal-outline)]'
            }`}
          >
            {selected && <Check className="w-3.5 h-3.5" />}
          </div>
        )}

        <MediaThumb
          entry={entry}
          showDuration={settings.showLengthOnThumbnail}
          showThumbnails={settings.fieldShowThumbnails}
          showFormatBadge={settings.fieldShowFormat}
          className="w-28 h-16 sm:w-32 sm:h-[72px]"
        />

        <div className="flex-1 min-w-0">
          <div className="flex items-center gap-1.5">
            <h4 className="font-semibold text-sm truncate text-[var(--encodal-text)]">{entry.title}</h4>
            {isNew && settings.fieldShowNewTag && (
              <span className="px-1.5 py-0.5 text-[9px] font-bold rounded bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] shrink-0">
                NEW
              </span>
            )}
          </div>
          <div className="flex flex-wrap items-center gap-x-2 gap-y-0.5 mt-1 text-xs text-[var(--encodal-text-muted)]">
            {settings.fieldShowResolution && res && <span className="font-mono-tabular">{res}</span>}
            {settings.fieldShowSize && entry.fileSizeBytes > 0 && (
              <span className="font-mono-tabular">{formatFileSize(entry.fileSizeBytes)}</span>
            )}
            {settings.fieldShowFormat && <span>{badge}</span>}
            {settings.fieldShowDate && <span>{new Date(entry.addedAt).toLocaleDateString()}</span>}
            {entry.isStream && <span className="text-[var(--encodal-primary)] font-medium">Stream</span>}
          </div>
        </div>

        <div className="flex items-center gap-1 shrink-0" onClick={(e) => e.stopPropagation()}>
          <button
            type="button"
            onClick={() => toggleFavorite(entry)}
            className="p-2 rounded-xl hover:bg-[var(--encodal-surface-elevated)]"
            aria-label="Favorite"
          >
            <Heart
              className={`w-4 h-4 ${entry.isFavorite ? 'fill-rose-500 text-rose-500' : 'text-[var(--encodal-text-muted)]'}`}
            />
          </button>
          <button
            type="button"
            onClick={() => setMenuEntry(entry)}
            className="p-2 rounded-xl hover:bg-[var(--encodal-surface-elevated)] text-[var(--encodal-text-muted)]"
            aria-label="More options"
          >
            <MoreVertical className="w-4 h-4" />
          </button>
        </div>
      </div>
    );
  };

  const renderMediaGridCard = (entry: MediaEntry) => {
    const selected = selectedIds.includes(entry.id);
    const res = getResolutionLabel(entry.width, entry.height);

    return (
      <div
        key={entry.id}
        onClick={() => {
          if (selectionMode) toggleSelectId(entry.id);
          else playMedia(entry, displayedFiles);
        }}
        className={`rounded-2xl border overflow-hidden cursor-pointer transition flex flex-col ${
          selected
            ? 'bg-[var(--encodal-primary)]/12 border-[var(--encodal-primary)]'
            : 'bg-[var(--encodal-surface)] border-[var(--encodal-outline-variant)] hover:border-[var(--encodal-outline)]'
        }`}
      >
        <MediaThumb
          entry={entry}
          showDuration={settings.showLengthOnThumbnail}
          showThumbnails={settings.fieldShowThumbnails}
          showFormatBadge={settings.fieldShowFormat}
          className="w-full aspect-video rounded-none border-0"
        />
        <div className="p-2.5 flex items-start justify-between gap-1.5">
          <div className="min-w-0">
            <div className="text-xs font-semibold truncate">{entry.title}</div>
            <div className="text-[11px] text-[var(--encodal-text-muted)] mt-0.5 flex items-center gap-1.5 font-mono-tabular">
              {settings.fieldShowResolution && res && <span>{res}</span>}
              {settings.fieldShowSize && entry.fileSizeBytes > 0 && <span>{formatFileSize(entry.fileSizeBytes)}</span>}
            </div>
          </div>
          <button
            type="button"
            onClick={(e) => {
              e.stopPropagation();
              setMenuEntry(entry);
            }}
            className="p-1 rounded-lg hover:bg-[var(--encodal-surface-elevated)] shrink-0"
          >
            <MoreVertical className="w-4 h-4 text-[var(--encodal-text-muted)]" />
          </button>
        </div>
      </div>
    );
  };

  return (
    <div
      className="h-full flex flex-col relative"
      onDragOver={(e) => {
        e.preventDefault();
        setDragOver(true);
      }}
      onDragLeave={() => setDragOver(false)}
      onDrop={(e) => {
        e.preventDefault();
        setDragOver(false);
        if (e.dataTransfer.files?.length) {
          void importFiles(e.dataTransfer.files);
        }
      }}
    >
      {/* Hidden file picker */}
      <input
        ref={fileInputRef}
        type="file"
        multiple
        accept="video/*,audio/*,image/*,.mkv,.avi,.mov,.flac,.m4a"
        className="hidden"
        onChange={(e) => {
          if (e.target.files?.length) void importFiles(e.target.files);
          e.target.value = '';
        }}
      />

      {/* Top App Bar */}
      <header className="px-4 sm:px-6 pt-4 pb-3 border-b border-[var(--encodal-outline-variant)] bg-[var(--encodal-bg)] space-y-3">
        {selectionMode ? (
          <div className="flex items-center justify-between gap-3 py-1">
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => {
                  setSelectionMode(false);
                  setSelectedIds([]);
                }}
                className="p-2 rounded-xl hover:bg-[var(--encodal-surface-elevated)]"
              >
                <X className="w-5 h-5" />
              </button>
              <span className="font-display font-bold text-base">{selectedIds.length} selected</span>
            </div>
            <div className="flex items-center gap-1.5">
              <button
                type="button"
                onClick={() => setSelectedIds(displayedFiles.map((e) => e.id))}
                className="px-3 py-1.5 rounded-xl text-xs font-semibold bg-[var(--encodal-surface-elevated)]"
              >
                All
              </button>
              <button
                type="button"
                onClick={() => {
                  selectedIds.forEach((id) => {
                    const found = entries.find((e) => e.id === id);
                    if (found) toggleFavorite(found);
                  });
                  setSelectionMode(false);
                  setSelectedIds([]);
                }}
                className="p-2 rounded-xl hover:bg-[var(--encodal-surface-elevated)]"
                title="Favorite selected"
              >
                <Heart className="w-4 h-4" />
              </button>
              <button
                type="button"
                onClick={() => {
                  setSelectedTransferIds(selectedIds);
                  setSelectionMode(false);
                  setSelectedIds([]);
                  navigateToTab('transfer');
                }}
                className="p-2 rounded-xl hover:bg-[var(--encodal-surface-elevated)]"
                title="Send selected"
              >
                <Share2 className="w-4 h-4" />
              </button>
              <button
                type="button"
                onClick={() => {
                  selectedIds.forEach((id) => {
                    const found = entries.find((e) => e.id === id);
                    if (found) softDeleteToBin(found);
                  });
                  setSelectionMode(false);
                  setSelectedIds([]);
                }}
                className="p-2 rounded-xl hover:bg-rose-500/15 text-rose-500"
                title="Move to Recycle Bin"
              >
                <Trash2 className="w-4 h-4" />
              </button>
            </div>
          </div>
        ) : (
          <div className="flex items-center justify-between gap-3">
            <div className="flex items-center gap-2.5 min-w-0">
              {isInsideFolder ? (
                <button
                  type="button"
                  onClick={() => setSelectedFolder(null)}
                  className="p-2 -ml-2 rounded-xl hover:bg-[var(--encodal-surface-elevated)]"
                  aria-label="Back to folders"
                >
                  <ArrowLeft className="w-5 h-5" />
                </button>
              ) : (
                <img
                  src="/assets/encodal_play_icon.jpg"
                  alt="Encodal"
                  className="w-9 h-9 rounded-xl object-cover border border-[var(--encodal-outline)] shrink-0"
                />
              )}
              <div className="min-w-0">
                <h1 className="font-display text-xl font-bold truncate">
                  {isInsideFolder ? selectedFolder : 'Encodal Library'}
                </h1>
                <p className="text-xs text-[var(--encodal-text-muted)]">
                  {isInsideFolder
                    ? `${displayedFiles.length} item${displayedFiles.length === 1 ? '' : 's'}`
                    : `${entries.length} media item${entries.length === 1 ? '' : 's'} • ${folders.length} folder${folders.length === 1 ? '' : 's'}`}
                </p>
              </div>
            </div>

            <div className="flex items-center gap-1.5">
              <button
                type="button"
                onClick={() => setGridMode(!isGridMode)}
                className="p-2 rounded-xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] hover:bg-[var(--encodal-surface-elevated)]"
                title={isGridMode ? 'List view' : 'Grid view'}
              >
                {isGridMode ? <List className="w-4 h-4" /> : <Grid className="w-4 h-4" />}
              </button>
              <button
                type="button"
                onClick={() => setSelectionMode(true)}
                className="p-2 rounded-xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] hover:bg-[var(--encodal-surface-elevated)]"
                title="Multi-select"
              >
                <CheckSquare className="w-4 h-4" />
              </button>
              <button
                type="button"
                onClick={() => setShowViewOptions(true)}
                className="p-2 rounded-xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] hover:bg-[var(--encodal-surface-elevated)]"
                title="View options"
              >
                <SlidersHorizontal className="w-4 h-4" />
              </button>
            </div>
          </div>
        )}

        {/* Search + Quick Actions */}
        <div className="flex flex-col sm:flex-row gap-2.5">
          <div className="flex-1 flex items-center gap-2 rounded-xl border border-[var(--encodal-outline)] bg-[var(--encodal-surface)] px-3 py-2">
            <Search className="w-4 h-4 text-[var(--encodal-text-muted)] shrink-0" />
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Search videos, audio, folders..."
              className="w-full bg-transparent text-sm outline-none"
            />
            {searchQuery && (
              <button type="button" onClick={() => setSearchQuery('')} className="text-[var(--encodal-text-muted)]">
                <X className="w-4 h-4" />
              </button>
            )}
          </div>

          <div className="flex items-center gap-2 overflow-x-auto pb-0.5">
            <button
              type="button"
              onClick={() => fileInputRef.current?.click()}
              className="px-3 py-2 rounded-xl text-xs font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] flex items-center gap-1.5 shrink-0"
            >
              <Plus className="w-3.5 h-3.5" />
              Add Media
            </button>
            <button
              type="button"
              onClick={() => void importDirectory()}
              className="px-3 py-2 rounded-xl text-xs font-semibold bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] flex items-center gap-1.5 shrink-0"
            >
              <FolderPlus className="w-3.5 h-3.5 text-[#0084FF]" />
              Link Folder
            </button>
            <button
              type="button"
              onClick={() => setShowAddStreamModal(true)}
              className="px-3 py-2 rounded-xl text-xs font-semibold bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] flex items-center gap-1.5 shrink-0"
            >
              <Link2 className="w-3.5 h-3.5 text-[#10B981]" />
              Stream URL
            </button>
            <button
              type="button"
              onClick={() => navigate({ name: 'transfer' })}
              className="px-3 py-2 rounded-xl text-xs font-semibold bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] flex items-center gap-1.5 shrink-0"
            >
              <Share2 className="w-3.5 h-3.5 text-[#F59E0B]" />
              Transfer
            </button>
          </div>
        </div>
      </header>

      {/* Main Content */}
      <div className="flex-1 overflow-y-auto px-4 sm:px-6 py-4 pb-24">
        {importing && (
          <div className="mb-4 px-4 py-3 rounded-2xl bg-[var(--encodal-primary)]/15 border border-[var(--encodal-primary)]/40 text-sm font-medium flex items-center gap-2">
            <Upload className="w-4 h-4 animate-bounce text-[var(--encodal-primary)]" />
            Importing media & extracting thumbnails...
          </div>
        )}

        {entries.length === 0 ? (
          <div className="max-w-xl mx-auto mt-6 rounded-3xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-6 sm:p-8 text-center space-y-5">
            <img
              src="/assets/encodal_logo_full.jpg"
              alt="Encodal Player"
              className="w-24 h-24 rounded-2xl mx-auto object-cover border border-[var(--encodal-outline)]"
            />
            <div className="space-y-1.5">
              <h2 className="font-display text-2xl font-bold">Welcome to Encodal Player</h2>
              <p className="text-sm text-[var(--encodal-text-muted)]">
                Drop video, music, or photo files anywhere here, link a local folder, or load open sample HLS/MP4 streams to test every player feature.
              </p>
            </div>
            <div className="flex flex-wrap justify-center gap-2.5">
              <button
                type="button"
                onClick={() => fileInputRef.current?.click()}
                className="px-5 py-2.5 rounded-xl text-sm font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] flex items-center gap-2"
              >
                <FolderOpen className="w-4 h-4" />
                Select Local Files
              </button>
              <button
                type="button"
                onClick={loadSampleStreams}
                className="px-5 py-2.5 rounded-xl text-sm font-semibold bg-[var(--encodal-surface-elevated)] border border-[var(--encodal-outline)] flex items-center gap-2"
              >
                <Globe className="w-4 h-4 text-[var(--encodal-primary)]" />
                Load Sample Streams
              </button>
            </div>
          </div>
        ) : !isInsideFolder && settings.listViewMode !== 'FILES' ? (
          folders.length === 0 ? (
            <div className="py-16 text-center text-sm text-[var(--encodal-text-muted)]">
              No media matches the current search or filter.
            </div>
          ) : isGridMode ? (
            <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-3">
              {folders.map((folder) => {
                const tint = folderTintFor(folder.name);
                return (
                  <div
                    key={folder.name}
                    onClick={() => setSelectedFolder(folder.name)}
                    className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] hover:border-[var(--encodal-outline)] p-3.5 cursor-pointer transition space-y-2.5"
                  >
                    <div
                      className="w-12 h-12 rounded-2xl flex items-center justify-center"
                      style={{ backgroundColor: `${tint}22`, color: tint }}
                    >
                      <Folder className="w-6 h-6" />
                    </div>
                    <div>
                      <h3 className="font-semibold text-sm truncate">{folder.name}</h3>
                      <p className="text-xs text-[var(--encodal-text-muted)] mt-0.5">
                        {folder.fileCount} item{folder.fileCount === 1 ? '' : 's'}
                        {folder.totalSizeBytes > 0 ? ` • ${formatFileSize(folder.totalSizeBytes)}` : ''}
                      </p>
                    </div>
                  </div>
                );
              })}
            </div>
          ) : (
            <div className="space-y-2.5">
              {folders.map((folder) => {
                const tint = folderTintFor(folder.name);
                return (
                  <div
                    key={folder.name}
                    onClick={() => setSelectedFolder(folder.name)}
                    className="flex items-center gap-3.5 p-3 rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] hover:border-[var(--encodal-outline)] cursor-pointer transition"
                  >
                    <div
                      className="w-12 h-12 rounded-2xl flex items-center justify-center shrink-0"
                      style={{ backgroundColor: `${tint}22`, color: tint }}
                    >
                      <Folder className="w-6 h-6" />
                    </div>
                    <div className="flex-1 min-w-0">
                      <h3 className="font-semibold text-base truncate">{folder.name}</h3>
                      <p className="text-xs text-[var(--encodal-text-muted)]">
                        {folder.fileCount} item{folder.fileCount === 1 ? '' : 's'}
                        {folder.videoCount > 0 ? ` • ${folder.videoCount} video` : ''}
                        {folder.audioCount > 0 ? ` • ${folder.audioCount} audio` : ''}
                        {folder.imageCount > 0 ? ` • ${folder.imageCount} photo` : ''}
                        {folder.totalSizeBytes > 0 ? ` • ${formatFileSize(folder.totalSizeBytes)}` : ''}
                      </p>
                    </div>
                  </div>
                );
              })}
            </div>
          )
        ) : displayedFiles.length === 0 ? (
          <div className="py-16 text-center text-sm text-[var(--encodal-text-muted)]">No files in this view.</div>
        ) : isGridMode ? (
          <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-3">
            {displayedFiles.map(renderMediaGridCard)}
          </div>
        ) : (
          <div className="space-y-2.5">{displayedFiles.map(renderMediaRow)}</div>
        )}
      </div>

      {/* Resume Last Floating Button */}
      {resumeCandidate && !selectionMode && (
        <button
          type="button"
          onClick={() => playMedia(resumeCandidate)}
          className="fixed bottom-20 md:bottom-6 right-5 z-20 px-4 py-3 rounded-2xl bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] shadow-xl flex items-center gap-2 font-bold text-sm hover:brightness-110 transition"
        >
          <Play className="w-4 h-4 fill-current" />
          <span className="max-w-[160px] truncate">Resume: {resumeCandidate.title}</span>
          {resumeCandidate.lastPositionMs > 0 && (
            <span className="text-xs opacity-80 font-mono-tabular">
              {formatDuration(resumeCandidate.lastPositionMs)}
            </span>
          )}
        </button>
      )}

      {/* Drag Overlay */}
      {dragOver && (
        <div className="absolute inset-0 z-30 bg-[var(--encodal-primary)]/20 border-2 border-dashed border-[var(--encodal-primary)] backdrop-blur-xs flex items-center justify-center pointer-events-none">
          <div className="px-6 py-4 rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] shadow-xl text-center">
            <Upload className="w-8 h-8 mx-auto text-[var(--encodal-primary)] mb-2" />
            <p className="font-display font-bold">Drop media files to import into Encodal</p>
          </div>
        </div>
      )}

      <ViewOptionsSheet
        open={showViewOptions}
        onClose={() => setShowViewOptions(false)}
        listViewMode={settings.listViewMode}
        onListViewMode={setListViewMode}
        isGridMode={isGridMode}
        onGridMode={setGridMode}
        filter={filter}
        onFilter={setFilter}
        sort={settings.uiSort}
        sortAscending={settings.uiSortAscending}
        onSort={setSort}
        fieldShowSize={settings.fieldShowSize}
        fieldShowResolution={settings.fieldShowResolution}
        fieldShowDate={settings.fieldShowDate}
        fieldShowFormat={settings.fieldShowFormat}
        showLengthOnThumbnail={settings.showLengthOnThumbnail}
        onToggleField={handleToggleField}
      />

      <MediaActionsSheet
        entry={menuEntry}
        onClose={() => setMenuEntry(null)}
        onPlay={(e) => playMedia(e, displayedFiles)}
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
