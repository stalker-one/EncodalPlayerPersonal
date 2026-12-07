import React, { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import type {
  ActiveRoute,
  AppTab,
  EqualizerState,
  FolderSummary,
  LibraryFilter,
  LibrarySort,
  ListViewMode,
  MediaEntry,
  PlayerSettings,
  PlaylistItem,
  PrivateVaultItem,
  StatusItem,
  ThemeMode,
  TransferHistoryEntry,
  TransferPeer,
} from '../types/media';
import { DEFAULT_PLAYER_SETTINGS } from '../types/media';
import {
  STORES,
  deleteBlob,
  extractMediaMetadata,
  getBlob,
  loadStatusMeta,
  loadStoredMedia,
  loadStoredPlaylists,
  loadStoredSettings,
  loadTransferHistory,
  loadVaultMeta,
  PUBLIC_SAMPLE_STREAMS,
  putBlob,
  registerObjectUrl,
  resolveMediaPlayableUrl,
  saveStatusMeta,
  saveStoredMedia,
  saveStoredPlaylists,
  saveStoredSettings,
  saveTransferHistory,
  saveVaultMeta,
} from '../utils/mediaStorage';
import { defaultAscendingForSort, sha256Hex, sortMediaEntries } from '../utils/format';
import { parseSubtitles } from '../utils/subtitles';
import { createInitialEqualizerState, EQ_PRESETS, WebAudioEqualizer } from '../utils/equalizer';

export type RepeatMode = 'OFF' | 'ALL' | 'ONE';

export type UpdateState =
  | { status: 'idle' }
  | { status: 'checking' }
  | { status: 'up_to_date'; releaseNotes: string; latestTag: string }
  | {
      status: 'available';
      latestTag: string;
      releaseTitle: string;
      releaseNotes: string;
      downloadUrl: string;
      releaseUrl: string;
      sizeBytes: number;
    }
  | { status: 'error'; message: string };

export interface TransferSessionState {
  role: 'idle' | 'sending' | 'receiving';
  peerName: string;
  fileName: string;
  bytesTransferred: number;
  totalBytes: number;
  speedBytesPerSec: number;
  completed: boolean;
  error?: string;
}

interface AppContextValue {
  // Navigation
  route: ActiveRoute;
  currentTab: AppTab;
  navigate: (next: ActiveRoute) => void;
  navigateToTab: (tab: AppTab) => void;
  goBack: () => void;

  // Snackbar
  snackbar: string | null;
  showMessage: (msg: string) => void;

  // Library & Media
  allEntries: MediaEntry[];
  entries: MediaEntry[];
  trashedEntries: MediaEntry[];
  visibleEntries: MediaEntry[];
  folders: FolderSummary[];
  folderEntries: MediaEntry[];
  selectedFolder: string | null;
  setSelectedFolder: (folder: string | null) => void;
  searchQuery: string;
  setSearchQuery: (q: string) => void;
  filter: LibraryFilter;
  setFilter: (f: LibraryFilter) => void;
  isGridMode: boolean;
  setGridMode: (v: boolean) => void;
  importing: boolean;
  importFiles: (files: FileList | File[], folderOverride?: string) => Promise<MediaEntry[]>;
  importDirectory: () => Promise<void>;
  addStream: (url: string, title?: string | null, autoPlay?: boolean) => MediaEntry | null;
  loadSampleStreams: () => void;
  toggleFavorite: (entry: MediaEntry) => void;
  softDeleteToBin: (entry: MediaEntry) => void;
  restoreFromBin: (entry: MediaEntry) => void;
  deleteForever: (entry: MediaEntry) => void;
  emptyRecycleBin: () => void;
  renameEntry: (entry: MediaEntry, newTitle: string) => void;
  updatePlaybackProgress: (mediaId: string, posMs: number, durationMs?: number) => void;
  attachSubtitleFile: (entry: MediaEntry, file: File) => Promise<void>;
  clearSubtitle: (entry: MediaEntry) => void;

  // Playlists
  playlists: PlaylistItem[];
  createPlaylist: (name: string) => PlaylistItem;
  deletePlaylist: (id: string) => void;
  addMediaToPlaylist: (playlistId: string, mediaId: string) => void;
  removeMediaFromPlaylist: (playlistId: string, mediaId: string) => void;

  // Settings
  settings: PlayerSettings;
  updateSettings: (patch: Partial<PlayerSettings>) => void;
  setThemeChoice: (mode: ThemeMode, accentHex: string) => void;
  setSort: (sort: LibrarySort, ascending?: boolean) => void;
  setListViewMode: (mode: ListViewMode) => void;
  unlinkFolder: (folderName: string) => void;

  // Active Playback (Audio / MiniPlayer / Queue / Video launcher)
  activeMedia: MediaEntry | null;
  activeMediaUrl: string;
  queue: MediaEntry[];
  currentIndex: number;
  isPlaying: boolean;
  positionMs: number;
  durationMs: number;
  playbackSpeed: number;
  repeatMode: RepeatMode;
  shuffleEnabled: boolean;
  abLoopStartMs: number | null;
  abLoopEndMs: number | null;
  equalizerState: EqualizerState;
  sleepTimerMinutes: number | null;
  sleepTimerSecondsLeft: number;
  sleepAtEndOfMedia: boolean;
  activePlayerMode: 'none' | 'audio' | 'video';
  popupEntry: MediaEntry | null;
  setPopupEntry: (entry: MediaEntry | null) => void;

  playMedia: (entry: MediaEntry, customQueue?: MediaEntry[], forceAudioOnly?: boolean) => void;
  playPlaylist: (playlistId: string, startIndex?: number) => void;
  playNext: () => void;
  playPrevious: () => void;
  togglePlayPause: () => void;
  seekTo: (ms: number) => void;
  setPlaybackSpeed: (speed: number) => void;
  cycleRepeatMode: () => void;
  toggleShuffle: () => void;
  setAbLoopPoint: () => void;
  clearAbLoop: () => void;
  setEqEnabled: (enabled: boolean) => void;
  setEqBandLevel: (bandIndex: number, levelMb: number) => void;
  applyEqPreset: (presetIndex: number) => void;
  attachEqToElement: (el: HTMLMediaElement | null) => boolean;
  setSleepTimer: (minutes: number | null, atEnd?: boolean) => void;
  removeFromQueue: (index: number) => void;
  jumpToQueueIndex: (index: number) => void;
  stopPlayback: () => void;

  // Audio playback element sync (for MusicScreen/MusicPlayerScreen/MiniPlayer)
  audioElRef: React.RefObject<HTMLAudioElement | null>;

  // Image viewer modal
  imageViewerEntry: MediaEntry | null;
  setImageViewerEntry: (entry: MediaEntry | null) => void;

  // Vault
  vaultItems: PrivateVaultItem[];
  vaultUnlocked: boolean;
  unlockVault: (pin: string) => Promise<boolean>;
  setupVaultPin: (pin: string) => Promise<void>;
  lockVault: () => void;
  addFilesToVault: (files: FileList | File[]) => Promise<void>;
  moveMediaToVault: (entry: MediaEntry) => Promise<void>;
  restoreFromVault: (item: PrivateVaultItem) => Promise<void>;
  deleteFromVault: (item: PrivateVaultItem) => Promise<void>;

  // Status Saver
  statusItems: StatusItem[];
  addStatusFiles: (files: FileList | File[]) => Promise<void>;
  saveStatusToLibrary: (item: StatusItem) => Promise<void>;
  deleteStatusItem: (item: StatusItem) => Promise<void>;

  // Transfer
  localDeviceName: string;
  localPin: string;
  peers: TransferPeer[];
  transferHistory: TransferHistoryEntry[];
  transferSession: TransferSessionState;
  selectedTransferIds: string[];
  setSelectedTransferIds: React.Dispatch<React.SetStateAction<string[]>>;
  toggleTransferSelection: (id: string) => void;
  sendSelectedToPeer: (peerHost: string, peerPort: number, pin: string, peerName?: string) => Promise<void>;
  connectByQrPayload: (payload: string) => { host: string; port: number; pin: string } | null;
  clearTransferHistory: () => void;

  // Updates
  updateState: UpdateState;
  checkForUpdates: () => Promise<void>;

  // Modals
  showAddStreamModal: boolean;
  setShowAddStreamModal: (v: boolean) => void;
  showCreatePlaylistModal: boolean;
  setShowCreatePlaylistModal: (v: boolean) => void;
  pendingPlaylistMedia: MediaEntry | null;
  setPendingPlaylistMedia: (entry: MediaEntry | null) => void;
  infoMedia: MediaEntry | null;
  setInfoMedia: (entry: MediaEntry | null) => void;
}

const AppContext = createContext<AppContextValue | null>(null);

const THIRTY_DAYS_MS = 30 * 24 * 60 * 60 * 1000;

function generatePin(): string {
  return String(Math.floor(1000 + Math.random() * 9000));
}

function getOrCreateDeviceId(): string {
  const key = 'encodal_device_id';
  let id = sessionStorage.getItem(key);
  if (!id) {
    id = `tab-${Math.random().toString(36).slice(2, 7)}`;
    sessionStorage.setItem(key, id);
  }
  return id;
}

function getBrowserDeviceLabel(): string {
  const ua = navigator.userAgent;
  if (/Android/i.test(ua)) return 'Encodal Android Web';
  if (/iPhone|iPad/i.test(ua)) return 'Encodal iOS Safari';
  if (/Mac/i.test(ua)) return 'Encodal Mac Studio';
  if (/Windows/i.test(ua)) return 'Encodal Windows PC';
  return 'Encodal Web Client';
}

export const AppProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [routeStack, setRouteStack] = useState<ActiveRoute[]>([{ name: 'library' }]);
  const route = routeStack[routeStack.length - 1];

  const [snackbar, setSnackbar] = useState<string | null>(null);
  const snackTimerRef = useRef<number | null>(null);

  const showMessage = useCallback((msg: string) => {
    setSnackbar(msg);
    if (snackTimerRef.current) window.clearTimeout(snackTimerRef.current);
    snackTimerRef.current = window.setTimeout(() => setSnackbar(null), 2800);
  }, []);

  // Core persisted states
  const [allEntries, setAllEntries] = useState<MediaEntry[]>(() => {
    const loaded = loadStoredMedia();
    const now = Date.now();
    // Auto-purge items trashed > 30 days ago
    return loaded.filter((e) => !e.trashedAt || now - e.trashedAt < THIRTY_DAYS_MS);
  });
  const [playlists, setPlaylists] = useState<PlaylistItem[]>(() => loadStoredPlaylists());
  const [settings, setSettings] = useState<PlayerSettings>(() => loadStoredSettings());
  const [vaultItems, setVaultItems] = useState<PrivateVaultItem[]>(() => loadVaultMeta());
  const [statusItems, setStatusItems] = useState<StatusItem[]>(() => loadStatusMeta());
  const [transferHistory, setTransferHistory] = useState<TransferHistoryEntry[]>(() => loadTransferHistory());

  useEffect(() => saveStoredMedia(allEntries), [allEntries]);
  useEffect(() => saveStoredPlaylists(playlists), [playlists]);
  useEffect(() => saveStoredSettings(settings), [settings]);
  useEffect(() => saveVaultMeta(vaultItems), [vaultItems]);
  useEffect(() => saveStatusMeta(statusItems), [statusItems]);
  useEffect(() => saveTransferHistory(transferHistory), [transferHistory]);

  // Navigation helpers
  const currentTab: AppTab = useMemo(() => {
    switch (route.name) {
      case 'music':
      case 'playlists':
        return 'music';
      case 'streams':
        return 'streams';
      case 'transfer':
      case 'transfer_pick':
        return 'transfer';
      case 'me':
      case 'private':
      case 'bin':
      case 'status':
      case 'cloud':
      case 'popup':
      case 'manager':
      case 'theme':
      case 'settings_home':
      case 'settings_section':
        return 'me';
      default:
        return 'library';
    }
  }, [route]);

  const navigate = useCallback((next: ActiveRoute) => {
    setRouteStack((prev) => [...prev, next]);
  }, []);

  const navigateToTab = useCallback((tab: AppTab) => {
    setRouteStack([{ name: tab }]);
  }, []);

  const goBack = useCallback(() => {
    setRouteStack((prev) => (prev.length > 1 ? prev.slice(0, -1) : [{ name: 'library' }]));
  }, []);

  // Library filtering & folders
  const [selectedFolder, setSelectedFolder] = useState<string | null>(null);
  const [searchQuery, setSearchQuery] = useState('');
  const [filter, setFilterState] = useState<LibraryFilter>(settings.uiFilter);
  const [isGridMode, setGridModeState] = useState<boolean>(settings.uiGridMode);
  const [importing, setImporting] = useState(false);

  const updateSettings = useCallback((patch: Partial<PlayerSettings>) => {
    setSettings((prev) => ({ ...prev, ...patch }));
  }, []);

  const setFilter = useCallback(
    (f: LibraryFilter) => {
      setFilterState(f);
      updateSettings({ uiFilter: f });
    },
    [updateSettings]
  );

  const setGridMode = useCallback(
    (v: boolean) => {
      setGridModeState(v);
      updateSettings({ uiGridMode: v });
    },
    [updateSettings]
  );

  const setThemeChoice = useCallback(
    (mode: ThemeMode, accentHex: string) => {
      updateSettings({
        themeMode: mode,
        accentColor: accentHex,
        useDarkTheme: mode === 'DARK',
      });
    },
    [updateSettings]
  );

  const setSort = useCallback(
    (sort: LibrarySort, ascending?: boolean) => {
      const asc = ascending ?? (settings.uiSort === sort ? !settings.uiSortAscending : defaultAscendingForSort(sort));
      updateSettings({ uiSort: sort, uiSortAscending: asc });
    },
    [settings.uiSort, settings.uiSortAscending, updateSettings]
  );

  const setListViewMode = useCallback(
    (mode: ListViewMode) => {
      updateSettings({ listViewMode: mode, uiFoldersView: mode !== 'FILES' });
    },
    [updateSettings]
  );

  const unlinkFolder = useCallback(
    (folderName: string) => {
      updateSettings({
        linkedFolderNames: settings.linkedFolderNames.filter((f) => f !== folderName),
      });
      showMessage(`Unlinked "${folderName}"`);
    },
    [settings.linkedFolderNames, showMessage, updateSettings]
  );

  const entries = useMemo(() => allEntries.filter((e) => !e.trashedAt), [allEntries]);
  const trashedEntries = useMemo(() => allEntries.filter((e) => Boolean(e.trashedAt)), [allEntries]);

  const applyFilterAndSearch = useCallback(
    (items: MediaEntry[]) => {
      let list = items;
      if (!settings.showHiddenFiles) {
        list = list.filter((e) => !e.title.startsWith('.') && !e.folderName.startsWith('.'));
      }
      if (filter === 'VIDEOS') list = list.filter((e) => !e.isAudioOnly && !e.isImage && !e.isStream);
      else if (filter === 'IMAGES') list = list.filter((e) => e.isImage);
      else if (filter === 'AUDIO') list = list.filter((e) => e.isAudioOnly);
      else if (filter === 'STREAMS') list = list.filter((e) => e.isStream);
      else if (filter === 'FAVORITES') list = list.filter((e) => e.isFavorite);

      const q = searchQuery.trim().toLowerCase();
      if (q) {
        list = list.filter(
          (e) =>
            e.title.toLowerCase().includes(q) ||
            e.folderName.toLowerCase().includes(q) ||
            (e.artist && e.artist.toLowerCase().includes(q)) ||
            (e.album && e.album.toLowerCase().includes(q))
        );
      }
      return sortMediaEntries(list, settings.uiSort, settings.uiSortAscending);
    },
    [filter, searchQuery, settings.showHiddenFiles, settings.uiSort, settings.uiSortAscending]
  );

  const visibleEntries = useMemo(() => applyFilterAndSearch(entries), [applyFilterAndSearch, entries]);

  const folders = useMemo<FolderSummary[]>(() => {
    const map = new Map<string, MediaEntry[]>();
    for (const entry of visibleEntries) {
      const folder = entry.folderName || 'Local Media';
      const arr = map.get(folder) ?? [];
      arr.push(entry);
      map.set(folder, arr);
    }
    const list: FolderSummary[] = [];
    for (const [name, listItems] of map.entries()) {
      list.push({
        name,
        fileCount: listItems.length,
        videoCount: listItems.filter((e) => !e.isAudioOnly && !e.isImage).length,
        imageCount: listItems.filter((e) => e.isImage).length,
        audioCount: listItems.filter((e) => e.isAudioOnly).length,
        totalSizeBytes: listItems.reduce((acc, e) => acc + (e.fileSizeBytes || 0), 0),
        thumb: listItems.find((e) => e.thumbnailDataUrl || e.isImage) ?? listItems[0],
      });
    }
    return list.sort((a, b) => a.name.localeCompare(b.name));
  }, [visibleEntries]);

  const folderEntries = useMemo(() => {
    if (!selectedFolder) return [];
    return visibleEntries.filter((e) => (e.folderName || 'Local Media') === selectedFolder);
  }, [selectedFolder, visibleEntries]);

  // Import media files into IndexedDB + state
  const importFiles = useCallback(
    async (files: FileList | File[], folderOverride?: string): Promise<MediaEntry[]> => {
      const arr = Array.from(files);
      if (arr.length === 0) return [];
      setImporting(true);
      const added: MediaEntry[] = [];
      try {
        for (const file of arr) {
          const lower = file.name.toLowerCase();
          const mime = file.type.toLowerCase();
          const isImage =
            mime.startsWith('image/') ||
            ['.jpg', '.jpeg', '.png', '.webp', '.gif', '.bmp', '.heic'].some((ext) => lower.endsWith(ext));
          const isAudioOnly =
            !isImage &&
            (mime.startsWith('audio/') ||
              ['.mp3', '.flac', '.aac', '.m4a', '.ogg', '.wav', '.opus'].some((ext) => lower.endsWith(ext)));
          const isVideo =
            !isImage &&
            !isAudioOnly &&
            (mime.startsWith('video/') ||
              ['.mp4', '.mkv', '.webm', '.mov', '.avi', '.m4v', '.ts'].some((ext) => lower.endsWith(ext)));

          if (!isImage && !isAudioOnly && !isVideo) continue;

          const id = `${Date.now()}_${Math.random().toString(36).slice(2, 9)}`;
          await putBlob(STORES.MEDIA, id, file);
          const url = registerObjectUrl(id, file);
          const meta = settings.fieldShowThumbnails
            ? await extractMediaMetadata(file, url)
            : { durationMs: 0, width: 0, height: 0 };

          const relPath = (file as File & { webkitRelativePath?: string }).webkitRelativePath || '';
          const derivedFolder =
            folderOverride ||
            (relPath.includes('/') ? relPath.split('/')[0] : isAudioOnly ? 'Music' : isImage ? 'Pictures' : 'Videos');

          const cleanTitle = file.name.replace(/\.[^.]+$/, '') || file.name;
          const entry: MediaEntry = {
            id,
            uri: url,
            title: cleanTitle,
            folderName: derivedFolder,
            mimeType: file.type || (isVideo ? 'video/mp4' : isAudioOnly ? 'audio/mpeg' : 'image/jpeg'),
            durationMs: meta.durationMs,
            lastPositionMs: 0,
            fileSizeBytes: file.size,
            width: meta.width,
            height: meta.height,
            isStream: false,
            isAudioOnly,
            isImage,
            isFavorite: false,
            artist: isAudioOnly ? derivedFolder : undefined,
            album: isAudioOnly ? derivedFolder : undefined,
            thumbnailDataUrl: meta.thumbnailDataUrl,
            lastPlayedAt: 0,
            addedAt: Date.now(),
            hasBlob: true,
          };
          added.push(entry);
        }

        if (added.length > 0) {
          setAllEntries((prev) => [...added, ...prev]);
          showMessage(`Imported ${added.length} media file${added.length === 1 ? '' : 's'}`);
        } else {
          showMessage('No supported video, audio, or image files found');
        }
      } finally {
        setImporting(false);
      }
      return added;
    },
    [settings.fieldShowThumbnails, showMessage]
  );

  const importDirectory = useCallback(async () => {
    const picker = (window as unknown as { showDirectoryPicker?: () => Promise<FileSystemDirectoryHandle> }).showDirectoryPicker;
    if (picker) {
      try {
        const dirHandle = await picker();
        const collected: File[] = [];
        async function walk(handle: FileSystemDirectoryHandle, depth = 0) {
          if (depth > 3) return;
          for await (const entry of (handle as unknown as AsyncIterable<[string, FileSystemHandle]>)) {
            const [, item] = entry;
            if (item.kind === 'file') {
              const file = await (item as FileSystemFileHandle).getFile();
              collected.push(file);
            } else if (item.kind === 'directory') {
              await walk(item as FileSystemDirectoryHandle, depth + 1);
            }
          }
        }
        await walk(dirHandle);
        if (!settings.linkedFolderNames.includes(dirHandle.name)) {
          updateSettings({ linkedFolderNames: [...settings.linkedFolderNames, dirHandle.name] });
        }
        await importFiles(collected, dirHandle.name);
        return;
      } catch (err) {
        if ((err as Error)?.name === 'AbortError') return;
      }
    }
    // Fallback: trigger hidden webkitdirectory file input handled via custom event
    window.dispatchEvent(new CustomEvent('encodal:open-folder-picker'));
  }, [importFiles, settings.linkedFolderNames, updateSettings]);

  // Playback engine state
  const [activeMedia, setActiveMedia] = useState<MediaEntry | null>(null);
  const [activeMediaUrl, setActiveMediaUrl] = useState<string>('');
  const [queue, setQueue] = useState<MediaEntry[]>([]);
  const [currentIndex, setCurrentIndex] = useState<number>(0);
  const [isPlaying, setIsPlaying] = useState<boolean>(false);
  const [positionMs, setPositionMs] = useState<number>(0);
  const [durationMs, setDurationMs] = useState<number>(0);
  const [playbackSpeed, setPlaybackSpeedState] = useState<number>(settings.defaultPlaybackSpeed);
  const [repeatMode, setRepeatMode] = useState<RepeatMode>('OFF');
  const [shuffleEnabled, setShuffleEnabled] = useState<boolean>(false);
  const [abLoopStartMs, setAbLoopStartMs] = useState<number | null>(null);
  const [abLoopEndMs, setAbLoopEndMs] = useState<number | null>(null);
  const [activePlayerMode, setActivePlayerMode] = useState<'none' | 'audio' | 'video'>('none');
  const [popupEntry, setPopupEntry] = useState<MediaEntry | null>(null);
  const [imageViewerEntry, setImageViewerEntry] = useState<MediaEntry | null>(null);

  // Equalizer
  const eqRef = useRef<WebAudioEqualizer | null>(null);
  if (!eqRef.current) eqRef.current = new WebAudioEqualizer();
  const [equalizerState, setEqualizerState] = useState<EqualizerState>(() => createInitialEqualizerState());

  // Sleep timer
  const [sleepTimerMinutes, setSleepTimerMinutes] = useState<number | null>(null);
  const [sleepTimerSecondsLeft, setSleepTimerSecondsLeft] = useState<number>(0);
  const [sleepAtEndOfMedia, setSleepAtEndOfMedia] = useState<boolean>(false);

  const audioElRef = useRef<HTMLAudioElement | null>(null);

  const attachEqToElement = useCallback(
    (el: HTMLMediaElement | null) => {
      const ok = eqRef.current?.attach(el) ?? false;
      eqRef.current?.applyState(equalizerState.isEnabled, equalizerState.bands);
      return ok;
    },
    [equalizerState.bands, equalizerState.isEnabled]
  );

  const setEqEnabled = useCallback((enabled: boolean) => {
    setEqualizerState((prev) => {
      eqRef.current?.applyState(enabled, prev.bands);
      return { ...prev, isEnabled: enabled };
    });
  }, []);

  const setEqBandLevel = useCallback((bandIndex: number, levelMb: number) => {
    const clamped = Math.max(-1500, Math.min(1500, levelMb));
    setEqualizerState((prev) => {
      const bands = prev.bands.map((b) => (b.bandIndex === bandIndex ? { ...b, levelMb: clamped } : b));
      eqRef.current?.applyState(prev.isEnabled, bands);
      return { ...prev, bands };
    });
  }, []);

  const applyEqPreset = useCallback((presetIndex: number) => {
    setEqualizerState((prev) => {
      const name = prev.presets[presetIndex];
      const levels = EQ_PRESETS[name] ?? [0, 0, 0, 0, 0];
      const bands = prev.bands.map((b, i) => ({ ...b, levelMb: levels[i] ?? 0 }));
      eqRef.current?.applyState(true, bands);
      return { ...prev, isEnabled: true, activePresetIndex: presetIndex, bands };
    });
  }, []);

  const updatePlaybackProgress = useCallback((mediaId: string, posMs: number, durMs?: number) => {
    setAllEntries((prev) =>
      prev.map((e) =>
        e.id === mediaId
          ? {
              ...e,
              lastPositionMs: posMs,
              durationMs: durMs && durMs > 0 ? durMs : e.durationMs,
              lastPlayedAt: Date.now(),
            }
          : e
      )
    );
  }, []);

  const launchEntryPlayback = useCallback(
    async (entry: MediaEntry, newQueue: MediaEntry[], index: number, forceAudioOnly = false) => {
      if (entry.isImage) {
        setImageViewerEntry(entry);
        return;
      }
      const playableUrl = await resolveMediaPlayableUrl(entry);
      setActiveMedia(entry);
      setActiveMediaUrl(playableUrl);
      setQueue(newQueue);
      setCurrentIndex(index);
      setAbLoopStartMs(null);
      setAbLoopEndMs(null);
      const startPos = settings.resumePlayback && entry.lastPositionMs > 2000 && entry.durationMs > 0 && entry.lastPositionMs < entry.durationMs - 3000 ? entry.lastPositionMs : 0;
      setPositionMs(startPos);
      setDurationMs(entry.durationMs || 0);
      setPlaybackSpeedState(settings.defaultPlaybackSpeed);

      if (entry.isAudioOnly || forceAudioOnly) {
        setActivePlayerMode('audio');
        setIsPlaying(true);
        setAllEntries((prev) => prev.map((e) => (e.id === entry.id ? { ...e, lastPlayedAt: Date.now() } : e)));
        navigate({ name: 'player', mediaId: entry.id, audio: true });
      } else {
        setActivePlayerMode('video');
        setPopupEntry(null);
        setIsPlaying(true);
        setAllEntries((prev) => prev.map((e) => (e.id === entry.id ? { ...e, lastPlayedAt: Date.now() } : e)));
        navigate({ name: 'player', mediaId: entry.id, audio: false });
      }
    },
    [navigate, settings.defaultPlaybackSpeed, settings.resumePlayback]
  );

  const playMedia = useCallback(
    (entry: MediaEntry, customQueue?: MediaEntry[], forceAudioOnly = false) => {
      if (entry.isImage) {
        setImageViewerEntry(entry);
        return;
      }
      const baseQueue = customQueue && customQueue.length > 0 ? customQueue : entries.filter((e) => !e.isImage && e.isAudioOnly === entry.isAudioOnly);
      const finalQueue = baseQueue.some((e) => e.id === entry.id) ? baseQueue : [entry, ...baseQueue];
      const idx = Math.max(0, finalQueue.findIndex((e) => e.id === entry.id));
      void launchEntryPlayback(entry, finalQueue, idx, forceAudioOnly);
    },
    [entries, launchEntryPlayback]
  );

  const playPlaylist = useCallback(
    (playlistId: string, startIndex = 0) => {
      const pl = playlists.find((p) => p.id === playlistId);
      if (!pl) return;
      const resolved = pl.mediaIds
        .map((id) => entries.find((e) => e.id === id))
        .filter((e): e is MediaEntry => Boolean(e));
      if (resolved.length === 0) {
        showMessage('Playlist is empty');
        return;
      }
      const idx = Math.max(0, Math.min(startIndex, resolved.length - 1));
      void launchEntryPlayback(resolved[idx], resolved, idx, resolved[idx].isAudioOnly);
    },
    [entries, launchEntryPlayback, playlists, showMessage]
  );

  const jumpToQueueIndex = useCallback(
    (index: number) => {
      if (index < 0 || index >= queue.length) return;
      const target = queue[index];
      void launchEntryPlayback(target, queue, index, activePlayerMode === 'audio');
    },
    [activePlayerMode, launchEntryPlayback, queue]
  );

  const playNext = useCallback(() => {
    if (queue.length === 0) return;
    if (shuffleEnabled && queue.length > 1) {
      let nextIdx = currentIndex;
      while (nextIdx === currentIndex) {
        nextIdx = Math.floor(Math.random() * queue.length);
      }
      jumpToQueueIndex(nextIdx);
      return;
    }
    if (currentIndex + 1 < queue.length) {
      jumpToQueueIndex(currentIndex + 1);
    } else if (repeatMode === 'ALL') {
      jumpToQueueIndex(0);
    } else {
      setIsPlaying(false);
    }
  }, [currentIndex, jumpToQueueIndex, queue.length, repeatMode, shuffleEnabled]);

  const playPrevious = useCallback(() => {
    if (queue.length === 0) return;
    if (positionMs > 4000) {
      setPositionMs(0);
      if (audioElRef.current && activePlayerMode === 'audio') {
        audioElRef.current.currentTime = 0;
      }
      window.dispatchEvent(new CustomEvent('encodal:seek-to', { detail: 0 }));
      return;
    }
    if (currentIndex > 0) {
      jumpToQueueIndex(currentIndex - 1);
    } else if (repeatMode === 'ALL') {
      jumpToQueueIndex(queue.length - 1);
    }
  }, [activePlayerMode, currentIndex, jumpToQueueIndex, positionMs, queue.length, repeatMode]);

  const togglePlayPause = useCallback(() => {
    if (activePlayerMode === 'audio' && audioElRef.current) {
      if (audioElRef.current.paused) {
        eqRef.current?.resumeContext();
        audioElRef.current.play().catch(() => {});
        setIsPlaying(true);
      } else {
        audioElRef.current.pause();
        setIsPlaying(false);
      }
    } else {
      window.dispatchEvent(new CustomEvent('encodal:toggle-play'));
    }
  }, [activePlayerMode]);

  const seekTo = useCallback(
    (ms: number) => {
      const clamped = Math.max(0, ms);
      setPositionMs(clamped);
      if (activePlayerMode === 'audio' && audioElRef.current) {
        audioElRef.current.currentTime = clamped / 1000;
      } else {
        window.dispatchEvent(new CustomEvent('encodal:seek-to', { detail: clamped }));
      }
    },
    [activePlayerMode]
  );

  const setPlaybackSpeed = useCallback(
    (speed: number) => {
      const clamped = Math.max(0.25, Math.min(4, speed));
      setPlaybackSpeedState(clamped);
      if (activePlayerMode === 'audio' && audioElRef.current) {
        audioElRef.current.playbackRate = clamped;
      }
    },
    [activePlayerMode]
  );

  const cycleRepeatMode = useCallback(() => {
    setRepeatMode((prev) => (prev === 'OFF' ? 'ALL' : prev === 'ALL' ? 'ONE' : 'OFF'));
  }, []);

  const toggleShuffle = useCallback(() => {
    setShuffleEnabled((prev) => !prev);
  }, []);

  const setAbLoopPoint = useCallback(() => {
    if (abLoopStartMs === null) {
      setAbLoopStartMs(positionMs);
      showMessage(`A point set at ${Math.floor(positionMs / 1000)}s`);
    } else if (abLoopEndMs === null) {
      if (positionMs > abLoopStartMs + 500) {
        setAbLoopEndMs(positionMs);
        showMessage('A-B Loop active');
      } else {
        showMessage('B point must be after A point');
      }
    } else {
      setAbLoopStartMs(null);
      setAbLoopEndMs(null);
      showMessage('A-B Loop cleared');
    }
  }, [abLoopEndMs, abLoopStartMs, positionMs, showMessage]);

  const clearAbLoop = useCallback(() => {
    setAbLoopStartMs(null);
    setAbLoopEndMs(null);
  }, []);

  const removeFromQueue = useCallback(
    (index: number) => {
      setQueue((prev) => prev.filter((_, i) => i !== index));
      if (index < currentIndex) setCurrentIndex((i) => Math.max(0, i - 1));
    },
    [currentIndex]
  );

  const stopPlayback = useCallback(() => {
    if (audioElRef.current) {
      audioElRef.current.pause();
      audioElRef.current.src = '';
    }
    setActiveMedia(null);
    setActiveMediaUrl('');
    setActivePlayerMode('none');
    setIsPlaying(false);
    setPopupEntry(null);
  }, []);

  // Sleep timer countdown
  const setSleepTimer = useCallback((minutes: number | null, atEnd = false) => {
    setSleepAtEndOfMedia(atEnd);
    if (atEnd || minutes === null) {
      setSleepTimerMinutes(null);
      setSleepTimerSecondsLeft(0);
    } else {
      setSleepTimerMinutes(minutes);
      setSleepTimerSecondsLeft(minutes * 60);
    }
  }, []);

  useEffect(() => {
    if (sleepTimerSecondsLeft <= 0) return;
    const timer = window.setInterval(() => {
      setSleepTimerSecondsLeft((prev) => {
        if (prev <= 1) {
          setSleepTimerMinutes(null);
          if (audioElRef.current) audioElRef.current.pause();
          window.dispatchEvent(new CustomEvent('encodal:force-pause'));
          setIsPlaying(false);
          showMessage('Sleep timer paused playback');
          return 0;
        }
        return prev - 1;
      });
    }, 1000);
    return () => window.clearInterval(timer);
  }, [showMessage, sleepTimerSecondsLeft]);

  // Sync shared <audio> element when in audio mode
  useEffect(() => {
    const audio = audioElRef.current;
    if (!audio || activePlayerMode !== 'audio' || !activeMediaUrl) return;
    if (audio.src !== activeMediaUrl) {
      audio.src = activeMediaUrl;
      audio.playbackRate = playbackSpeed;
      if (positionMs > 0) {
        audio.currentTime = positionMs / 1000;
      }
      audio.play().catch(() => setIsPlaying(false));
    }
  }, [activeMediaUrl, activePlayerMode, playbackSpeed, positionMs]);

  useEffect(() => {
    const audio = audioElRef.current;
    if (!audio || activePlayerMode !== 'audio') return;
    audio.playbackRate = playbackSpeed;
  }, [activePlayerMode, playbackSpeed]);

  // Streams
  const addStream = useCallback(
    (url: string, title?: string | null, autoPlay = true): MediaEntry | null => {
      const trimmed = url.trim();
      if (!trimmed) return null;
      const derivedTitle =
        title?.trim() ||
        trimmed
          .split('/')
          .pop()
          ?.split('?')[0]
          ?.replace(/\.[^.]+$/, '') ||
        'Network Stream';

      const entry: MediaEntry = {
        id: `stream_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`,
        uri: trimmed,
        title: derivedTitle,
        folderName: 'Streams',
        mimeType: trimmed.toLowerCase().includes('.m3u8') ? 'application/x-mpegURL' : 'video/mp4',
        durationMs: 0,
        lastPositionMs: 0,
        fileSizeBytes: 0,
        width: 0,
        height: 0,
        isStream: true,
        isAudioOnly: false,
        isImage: false,
        isFavorite: false,
        lastPlayedAt: 0,
        addedAt: Date.now(),
      };
      setAllEntries((prev) => [entry, ...prev]);
      showMessage(`Saved stream "${derivedTitle}"`);
      if (autoPlay) {
        playMedia(entry, [entry]);
      }
      return entry;
    },
    [playMedia, showMessage]
  );

  const loadSampleStreams = useCallback(() => {
    const existingUris = new Set(allEntries.map((e) => e.uri));
    const toAdd: MediaEntry[] = [];
    for (const s of PUBLIC_SAMPLE_STREAMS) {
      if (existingUris.has(s.uri)) continue;
      toAdd.push({
        id: `sample_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
        uri: s.uri,
        title: s.title,
        folderName: 'Streams',
        mimeType: s.mimeType,
        durationMs: s.durationMs,
        lastPositionMs: 0,
        fileSizeBytes: 0,
        width: s.width,
        height: s.height,
        isStream: true,
        isAudioOnly: false,
        isImage: false,
        isFavorite: false,
        lastPlayedAt: 0,
        addedAt: Date.now(),
      });
    }
    if (toAdd.length > 0) {
      setAllEntries((prev) => [...toAdd, ...prev]);
      showMessage(`Added ${toAdd.length} sample stream${toAdd.length === 1 ? '' : 's'}`);
    } else {
      showMessage('Sample streams are already in your library');
    }
  }, [allEntries, showMessage]);

  const toggleFavorite = useCallback((entry: MediaEntry) => {
    setAllEntries((prev) => prev.map((e) => (e.id === entry.id ? { ...e, isFavorite: !e.isFavorite } : e)));
  }, []);

  const softDeleteToBin = useCallback(
    (entry: MediaEntry) => {
      setAllEntries((prev) => prev.map((e) => (e.id === entry.id ? { ...e, trashedAt: Date.now() } : e)));
      showMessage(`Moved "${entry.title}" to Recycle Bin`);
    },
    [showMessage]
  );

  const restoreFromBin = useCallback(
    (entry: MediaEntry) => {
      setAllEntries((prev) => prev.map((e) => (e.id === entry.id ? { ...e, trashedAt: undefined } : e)));
      showMessage(`Restored "${entry.title}"`);
    },
    [showMessage]
  );

  const deleteForever = useCallback(
    (entry: MediaEntry) => {
      setAllEntries((prev) => prev.filter((e) => e.id !== entry.id));
      void deleteBlob(STORES.MEDIA, entry.id);
      showMessage(`Deleted "${entry.title}" permanently`);
    },
    [showMessage]
  );

  const emptyRecycleBin = useCallback(() => {
    const toRemove = allEntries.filter((e) => Boolean(e.trashedAt));
    toRemove.forEach((e) => void deleteBlob(STORES.MEDIA, e.id));
    setAllEntries((prev) => prev.filter((e) => !e.trashedAt));
    showMessage('Recycle Bin emptied');
  }, [allEntries, showMessage]);

  const renameEntry = useCallback(
    (entry: MediaEntry, newTitle: string) => {
      const trimmed = newTitle.trim();
      if (!trimmed) return;
      setAllEntries((prev) => prev.map((e) => (e.id === entry.id ? { ...e, title: trimmed } : e)));
      if (activeMedia?.id === entry.id) {
        setActiveMedia((prev) => (prev ? { ...prev, title: trimmed } : prev));
      }
      showMessage(`Renamed to "${trimmed}"`);
    },
    [activeMedia?.id, showMessage]
  );

  const attachSubtitleFile = useCallback(
    async (entry: MediaEntry, file: File) => {
      const text = await file.text();
      const cues = parseSubtitles(text);
      setAllEntries((prev) =>
        prev.map((e) =>
          e.id === entry.id
            ? { ...e, subtitleLabel: file.name, subtitleCues: cues }
            : e
        )
      );
      if (activeMedia?.id === entry.id) {
        setActiveMedia((prev) => (prev ? { ...prev, subtitleLabel: file.name, subtitleCues: cues } : prev));
      }
      showMessage(`Loaded ${cues.length} subtitle cues from ${file.name}`);
    },
    [activeMedia?.id, showMessage]
  );

  const clearSubtitle = useCallback(
    (entry: MediaEntry) => {
      setAllEntries((prev) =>
        prev.map((e) => (e.id === entry.id ? { ...e, subtitleLabel: undefined, subtitleCues: undefined } : e))
      );
      if (activeMedia?.id === entry.id) {
        setActiveMedia((prev) => (prev ? { ...prev, subtitleLabel: undefined, subtitleCues: undefined } : prev));
      }
      showMessage('Subtitles turned off');
    },
    [activeMedia?.id, showMessage]
  );

  // Playlists
  const createPlaylist = useCallback(
    (name: string) => {
      const item: PlaylistItem = {
        id: `pl_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
        name: name.trim() || 'Untitled Playlist',
        mediaIds: [],
        createdAt: Date.now(),
      };
      setPlaylists((prev) => [item, ...prev]);
      showMessage(`Created playlist "${item.name}"`);
      return item;
    },
    [showMessage]
  );

  const deletePlaylist = useCallback(
    (id: string) => {
      setPlaylists((prev) => prev.filter((p) => p.id !== id));
      showMessage('Playlist deleted');
    },
    [showMessage]
  );

  const addMediaToPlaylist = useCallback(
    (playlistId: string, mediaId: string) => {
      setPlaylists((prev) =>
        prev.map((p) =>
          p.id === playlistId && !p.mediaIds.includes(mediaId)
            ? { ...p, mediaIds: [...p.mediaIds, mediaId] }
            : p
        )
      );
      showMessage('Added to playlist');
    },
    [showMessage]
  );

  const removeMediaFromPlaylist = useCallback((playlistId: string, mediaId: string) => {
    setPlaylists((prev) =>
      prev.map((p) => (p.id === playlistId ? { ...p, mediaIds: p.mediaIds.filter((id) => id !== mediaId) } : p))
    );
  }, []);

  // Private Vault
  const [vaultUnlocked, setVaultUnlocked] = useState<boolean>(false);

  const setupVaultPin = useCallback(
    async (pin: string) => {
      const hash = await sha256Hex(pin);
      updateSettings({ privatePinHash: hash });
      setVaultUnlocked(true);
      showMessage('Private Vault PIN saved');
    },
    [showMessage, updateSettings]
  );

  const unlockVault = useCallback(
    async (pin: string) => {
      if (!settings.privatePinHash) return false;
      const hash = await sha256Hex(pin);
      const ok = hash === settings.privatePinHash;
      if (ok) setVaultUnlocked(true);
      return ok;
    },
    [settings.privatePinHash]
  );

  const lockVault = useCallback(() => setVaultUnlocked(false), []);

  const addFilesToVault = useCallback(
    async (files: FileList | File[]) => {
      const arr = Array.from(files);
      const added: PrivateVaultItem[] = [];
      for (const file of arr) {
        const id = `vault_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;
        await putBlob(STORES.VAULT, id, file);
        added.push({
          id,
          name: file.name,
          mimeType: file.type || 'application/octet-stream',
          sizeBytes: file.size,
          addedAt: Date.now(),
        });
      }
      if (added.length > 0) {
        setVaultItems((prev) => [...added, ...prev]);
        showMessage(`Locked ${added.length} file${added.length === 1 ? '' : 's'} into Private Folder`);
      }
    },
    [showMessage]
  );

  const moveMediaToVault = useCallback(
    async (entry: MediaEntry) => {
      if (entry.isStream) {
        showMessage('Network streams cannot be moved into Private Folder');
        return;
      }
      const blob = await getBlob(STORES.MEDIA, entry.id);
      if (!blob) {
        showMessage('Source file data is unavailable');
        return;
      }
      const vaultId = `vault_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;
      await putBlob(STORES.VAULT, vaultId, blob);
      await deleteBlob(STORES.MEDIA, entry.id);
      setAllEntries((prev) => prev.filter((e) => e.id !== entry.id));
      setVaultItems((prev) => [
        {
          id: vaultId,
          name: entry.title,
          mimeType: entry.mimeType,
          sizeBytes: entry.fileSizeBytes,
          addedAt: Date.now(),
        },
        ...prev,
      ]);
      showMessage(`Moved "${entry.title}" to Private Folder`);
    },
    [showMessage]
  );

  const restoreFromVault = useCallback(
    async (item: PrivateVaultItem) => {
      const blob = await getBlob(STORES.VAULT, item.id);
      if (blob) {
        const file = new File([blob], item.name, { type: item.mimeType });
        await importFiles([file], 'Restored');
        await deleteBlob(STORES.VAULT, item.id);
      }
      setVaultItems((prev) => prev.filter((v) => v.id !== item.id));
    },
    [importFiles]
  );

  const deleteFromVault = useCallback(
    async (item: PrivateVaultItem) => {
      await deleteBlob(STORES.VAULT, item.id);
      setVaultItems((prev) => prev.filter((v) => v.id !== item.id));
      showMessage(`Deleted "${item.name}" from Private Folder`);
    },
    [showMessage]
  );

  // Status Saver
  const addStatusFiles = useCallback(
    async (files: FileList | File[]) => {
      const arr = Array.from(files);
      const added: StatusItem[] = [];
      for (const file of arr) {
        const id = `status_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;
        await putBlob(STORES.STATUS, id, file);
        const url = registerObjectUrl(id, file);
        const isVideo = file.type.startsWith('video/') || file.name.toLowerCase().endsWith('.mp4');
        const meta = await extractMediaMetadata(file, url);
        added.push({
          id,
          name: file.name,
          mimeType: file.type || (isVideo ? 'video/mp4' : 'image/jpeg'),
          sizeBytes: file.size,
          isVideo,
          addedAt: Date.now(),
          dataUrl: meta.thumbnailDataUrl || (!isVideo ? url : undefined),
        });
      }
      if (added.length > 0) {
        setStatusItems((prev) => [...added, ...prev]);
        showMessage(`Added ${added.length} status item${added.length === 1 ? '' : 's'}`);
      }
    },
    [showMessage]
  );

  const saveStatusToLibrary = useCallback(
    async (item: StatusItem) => {
      const blob = await getBlob(STORES.STATUS, item.id);
      if (!blob) {
        showMessage('Status media is no longer cached');
        return;
      }
      const file = new File([blob], item.name, { type: item.mimeType });
      await importFiles([file], 'Statuses');
    },
    [importFiles, showMessage]
  );

  const deleteStatusItem = useCallback(
    async (item: StatusItem) => {
      await deleteBlob(STORES.STATUS, item.id);
      setStatusItems((prev) => prev.filter((s) => s.id !== item.id));
      showMessage('Removed status item');
    },
    [showMessage]
  );

  // BroadcastChannel Cross-Tab P2P Discovery & File Transfer
  const localDeviceId = useMemo(() => getOrCreateDeviceId(), []);
  const localDeviceName = useMemo(() => getBrowserDeviceLabel(), []);
  const [localPin] = useState<string>(() => generatePin());
  const [peers, setPeers] = useState<TransferPeer[]>([]);
  const [selectedTransferIds, setSelectedTransferIds] = useState<string[]>([]);
  const [transferSession, setTransferSession] = useState<TransferSessionState>({
    role: 'idle',
    peerName: '',
    fileName: '',
    bytesTransferred: 0,
    totalBytes: 0,
    speedBytesPerSec: 0,
    completed: false,
  });

  const channelRef = useRef<BroadcastChannel | null>(null);

  useEffect(() => {
    if (typeof BroadcastChannel === 'undefined') return;
    const ch = new BroadcastChannel('encodal_transfer_channel');
    channelRef.current = ch;

    const announce = () => {
      ch.postMessage({
        type: 'hello',
        peer: {
          id: localDeviceId,
          name: `${localDeviceName} (${localDeviceId.slice(-4).toUpperCase()})`,
          host: localDeviceId,
          port: 49200,
          pin: localPin,
        } satisfies TransferPeer,
      });
    };

    ch.onmessage = async (event) => {
      const msg = event.data;
      if (!msg || typeof msg !== 'object') return;
      if (msg.type === 'hello' && msg.peer && msg.peer.id !== localDeviceId) {
        setPeers((prev) => {
          const filtered = prev.filter((p) => p.id !== msg.peer.id);
          return [msg.peer, ...filtered];
        });
      } else if (msg.type === 'file-transfer' && msg.targetHost === localDeviceId) {
        if (msg.pin !== localPin) {
          ch.postMessage({ type: 'transfer-ack', targetHost: msg.senderId, ok: false, error: 'Incorrect PIN' });
          return;
        }
        const started = performance.now();
        const blob = msg.blob as Blob;
        const file = new File([blob], msg.fileName, { type: msg.mimeType || 'application/octet-stream' });
        setTransferSession({
          role: 'receiving',
          peerName: msg.senderName || 'Remote Peer',
          fileName: msg.fileName,
          bytesTransferred: blob.size,
          totalBytes: blob.size,
          speedBytesPerSec: Math.max(1024, Math.round(blob.size / Math.max(0.05, (performance.now() - started) / 1000))),
          completed: true,
        });
        await importFiles([file], 'Encodal Transfers');
        const histEntry: TransferHistoryEntry = {
          id: `tr_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
          deviceName: msg.senderName || 'Peer',
          deviceAddress: msg.senderId,
          direction: 'RECEIVED',
          fileName: msg.fileName,
          sizeBytes: blob.size,
          timestamp: Date.now(),
          success: true,
          avgSpeedBytesPerSecond: blob.size * 10,
        };
        setTransferHistory((prev) => [histEntry, ...prev]);
        ch.postMessage({ type: 'transfer-ack', targetHost: msg.senderId, ok: true });
      } else if (msg.type === 'transfer-ack' && msg.targetHost === localDeviceId && !msg.ok) {
        setTransferSession((prev) => ({
          ...prev,
          completed: true,
          error: msg.error || 'Transfer rejected',
        }));
      }
    };

    announce();
    const interval = window.setInterval(announce, 3000);
    return () => {
      window.clearInterval(interval);
      ch.close();
      channelRef.current = null;
    };
  }, [importFiles, localDeviceId, localDeviceName, localPin]);

  const toggleTransferSelection = useCallback((id: string) => {
    setSelectedTransferIds((prev) => (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]));
  }, []);

  const sendSelectedToPeer = useCallback(
    async (peerHost: string, _peerPort: number, pin: string, peerName?: string) => {
      const filesToSend = entries.filter((e) => selectedTransferIds.includes(e.id));
      if (filesToSend.length === 0) {
        showMessage('Select at least one file to send');
        return;
      }
      const ch = channelRef.current;
      const targetName = peerName || peerHost;
      for (const entry of filesToSend) {
        const start = performance.now();
        const blob = (await getBlob(STORES.MEDIA, entry.id)) || new Blob([entry.uri], { type: 'text/plain' });
        setTransferSession({
          role: 'sending',
          peerName: targetName,
          fileName: entry.title,
          bytesTransferred: blob.size,
          totalBytes: blob.size,
          speedBytesPerSec: Math.round(blob.size / Math.max(0.05, (performance.now() - start) / 1000)),
          completed: true,
        });
        if (ch) {
          ch.postMessage({
            type: 'file-transfer',
            senderId: localDeviceId,
            senderName: localDeviceName,
            targetHost: peerHost,
            pin,
            fileName: `${entry.title}.${entry.isAudioOnly ? 'mp3' : entry.isImage ? 'jpg' : 'mp4'}`,
            mimeType: entry.mimeType,
            blob,
          });
        }
        const histEntry: TransferHistoryEntry = {
          id: `tr_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
          deviceName: targetName,
          deviceAddress: peerHost,
          direction: 'SENT',
          fileName: entry.title,
          sizeBytes: entry.fileSizeBytes || blob.size,
          timestamp: Date.now(),
          success: true,
          avgSpeedBytesPerSecond: Math.max(512_000, blob.size * 8),
        };
        setTransferHistory((prev) => [histEntry, ...prev]);
      }
      setSelectedTransferIds([]);
      showMessage(`Sent ${filesToSend.length} file${filesToSend.length === 1 ? '' : 's'} to ${targetName}`);
    },
    [entries, localDeviceId, localDeviceName, selectedTransferIds, showMessage]
  );

  const connectByQrPayload = useCallback((payload: string): { host: string; port: number; pin: string } | null => {
    try {
      const url = new URL(payload.trim());
      if (url.protocol !== 'encodal:') return null;
      const host = url.searchParams.get('host') || '';
      const port = parseInt(url.searchParams.get('port') || '49200', 10) || 49200;
      const pin = url.searchParams.get('pin') || '';
      if (!host || !pin) return null;
      return { host, port, pin };
    } catch {
      return null;
    }
  }, []);

  const clearTransferHistory = useCallback(() => {
    setTransferHistory([]);
    showMessage('Transfer history cleared');
  }, [showMessage]);

  // GitHub Update Checker
  const [updateState, setUpdateState] = useState<UpdateState>({ status: 'idle' });

  const checkForUpdates = useCallback(async () => {
    setUpdateState({ status: 'checking' });
    try {
      const repo = settings.githubRepo || DEFAULT_PLAYER_SETTINGS.githubRepo;
      const resp = await fetch(`https://api.github.com/repos/${repo}/releases/latest`, {
        headers: { Accept: 'application/vnd.github+json' },
      });
      if (!resp.ok) {
        setUpdateState({ status: 'error', message: `GitHub returned HTTP ${resp.status}` });
        return;
      }
      const data = await resp.json();
      const tag = String(data.tag_name || 'v1.0.0');
      const notes = String(data.body || '');
      const htmlUrl = String(data.html_url || `https://github.com/${repo}/releases`);
      const apkAsset = Array.isArray(data.assets)
        ? data.assets.find((a: { name?: string }) => String(a.name || '').endsWith('.apk')) || data.assets[0]
        : null;
      const currentVersion = '1.0.1';
      const normalizedTag = tag.replace(/^v/i, '');
      if (normalizedTag !== currentVersion) {
        setUpdateState({
          status: 'available',
          latestTag: tag,
          releaseTitle: String(data.name || tag),
          releaseNotes: notes,
          downloadUrl: apkAsset?.browser_download_url || htmlUrl,
          releaseUrl: htmlUrl,
          sizeBytes: Number(apkAsset?.size || 0),
        });
      } else {
        setUpdateState({ status: 'up_to_date', releaseNotes: notes, latestTag: tag });
      }
    } catch {
      setUpdateState({ status: 'error', message: 'Network unreachable or rate-limited' });
    }
  }, [settings.githubRepo]);

  // Shared modals
  const [showAddStreamModal, setShowAddStreamModal] = useState(false);
  const [showCreatePlaylistModal, setShowCreatePlaylistModal] = useState(false);
  const [pendingPlaylistMedia, setPendingPlaylistMedia] = useState<MediaEntry | null>(null);
  const [infoMedia, setInfoMedia] = useState<MediaEntry | null>(null);

  const value: AppContextValue = {
    route,
    currentTab,
    navigate,
    navigateToTab,
    goBack,
    snackbar,
    showMessage,
    allEntries,
    entries,
    trashedEntries,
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
    addStream,
    loadSampleStreams,
    toggleFavorite,
    softDeleteToBin,
    restoreFromBin,
    deleteForever,
    emptyRecycleBin,
    renameEntry,
    updatePlaybackProgress,
    attachSubtitleFile,
    clearSubtitle,
    playlists,
    createPlaylist,
    deletePlaylist,
    addMediaToPlaylist,
    removeMediaFromPlaylist,
    settings,
    updateSettings,
    setThemeChoice,
    setSort,
    setListViewMode,
    unlinkFolder,
    activeMedia,
    activeMediaUrl,
    queue,
    currentIndex,
    isPlaying,
    positionMs,
    durationMs,
    playbackSpeed,
    repeatMode,
    shuffleEnabled,
    abLoopStartMs,
    abLoopEndMs,
    equalizerState,
    sleepTimerMinutes,
    sleepTimerSecondsLeft,
    sleepAtEndOfMedia,
    activePlayerMode,
    popupEntry,
    setPopupEntry,
    playMedia,
    playPlaylist,
    playNext,
    playPrevious,
    togglePlayPause,
    seekTo,
    setPlaybackSpeed,
    cycleRepeatMode,
    toggleShuffle,
    setAbLoopPoint,
    clearAbLoop,
    setEqEnabled,
    setEqBandLevel,
    applyEqPreset,
    attachEqToElement,
    setSleepTimer,
    removeFromQueue,
    jumpToQueueIndex,
    stopPlayback,
    audioElRef,
    imageViewerEntry,
    setImageViewerEntry,
    vaultItems,
    vaultUnlocked,
    unlockVault,
    setupVaultPin,
    lockVault,
    addFilesToVault,
    moveMediaToVault,
    restoreFromVault,
    deleteFromVault,
    statusItems,
    addStatusFiles,
    saveStatusToLibrary,
    deleteStatusItem,
    localDeviceName,
    localPin,
    peers,
    transferHistory,
    transferSession,
    selectedTransferIds,
    setSelectedTransferIds,
    toggleTransferSelection,
    sendSelectedToPeer,
    connectByQrPayload,
    clearTransferHistory,
    updateState,
    checkForUpdates,
    showAddStreamModal,
    setShowAddStreamModal,
    showCreatePlaylistModal,
    setShowCreatePlaylistModal,
    pendingPlaylistMedia,
    setPendingPlaylistMedia,
    infoMedia,
    setInfoMedia,
  };

  return (
    <AppContext.Provider value={value}>
      {children}
      {/* Shared HTML5 Audio Element for background & MusicPlayerScreen */}
      <audio
        ref={audioElRef}
        className="hidden"
        crossOrigin="anonymous"
        onLoadedMetadata={(e) => {
          const el = e.currentTarget;
          if (Number.isFinite(el.duration)) {
            setDurationMs(Math.round(el.duration * 1000));
          }
          attachEqToElement(el);
        }}
        onTimeUpdate={(e) => {
          if (activePlayerMode !== 'audio') return;
          const ms = Math.round(e.currentTarget.currentTime * 1000);
          setPositionMs(ms);
          if (abLoopStartMs !== null && abLoopEndMs !== null && ms >= abLoopEndMs) {
            e.currentTarget.currentTime = abLoopStartMs / 1000;
          }
          if (activeMedia && ms % 3000 < 350) {
            updatePlaybackProgress(activeMedia.id, ms, Math.round((e.currentTarget.duration || 0) * 1000));
          }
        }}
        onPlay={() => {
          if (activePlayerMode === 'audio') setIsPlaying(true);
        }}
        onPause={() => {
          if (activePlayerMode === 'audio') setIsPlaying(false);
        }}
        onEnded={() => {
          if (activePlayerMode !== 'audio') return;
          if (sleepAtEndOfMedia) {
            setSleepAtEndOfMedia(false);
            setIsPlaying(false);
            showMessage('Sleep timer stopped playback at end of track');
            return;
          }
          if (repeatMode === 'ONE' && audioElRef.current) {
            audioElRef.current.currentTime = 0;
            audioElRef.current.play().catch(() => {});
            return;
          }
          if (settings.autoPlayNext) {
            playNext();
          } else {
            setIsPlaying(false);
          }
        }}
      />
    </AppContext.Provider>
  );
};

export function useApp(): AppContextValue {
  const ctx = useContext(AppContext);
  if (!ctx) throw new Error('useApp must be used inside AppProvider');
  return ctx;
}
