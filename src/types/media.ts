export type AspectMode = 'FIT' | 'FILL' | 'STRETCH' | 'RATIO_16_9' | 'RATIO_4_3';

export const ASPECT_MODE_LABELS: Record<AspectMode, string> = {
  FIT: 'Fit',
  FILL: 'Crop / Fill',
  STRETCH: 'Stretch',
  RATIO_16_9: '16:9',
  RATIO_4_3: '4:3',
};

export type DecoderMode = 'HW' | 'HW_PLUS' | 'SW';

export const DECODER_MODE_LABELS: Record<DecoderMode, string> = {
  HW: 'HW Decoder',
  HW_PLUS: 'HW+ (Recommended)',
  SW: 'SW Decoder',
};

export type ThemeMode = 'ADAPTIVE' | 'LIGHT' | 'DARK';

export type ListViewMode = 'ALL_FOLDERS' | 'FILES' | 'FOLDERS';

export type LibraryFilter = 'ALL' | 'VIDEOS' | 'IMAGES' | 'AUDIO' | 'STREAMS' | 'FAVORITES';

export type LibrarySort =
  | 'RECENT'
  | 'NAME'
  | 'DURATION'
  | 'SIZE'
  | 'PLAYED_TIME'
  | 'STATUS'
  | 'RESOLUTION'
  | 'PATH'
  | 'FRAME_RATE'
  | 'TYPE';

export const LIBRARY_SORT_LABELS: Record<LibrarySort, string> = {
  RECENT: 'Date',
  NAME: 'Title',
  DURATION: 'Length',
  SIZE: 'Size',
  PLAYED_TIME: 'Played time',
  STATUS: 'Status',
  RESOLUTION: 'Resolution',
  PATH: 'Path',
  FRAME_RATE: 'Frame rate',
  TYPE: 'Type',
};

export interface PlayerSettings {
  doubleTapSeekSeconds: number;
  defaultPlaybackSpeed: number;
  defaultAspectMode: AspectMode;
  resumePlayback: boolean;
  brightnessGestureEnabled: boolean;
  volumeGestureEnabled: boolean;
  seekGestureEnabled: boolean;
  backgroundPlayEnabled: boolean;
  autoPlayNext: boolean;
  subtitleFontSizeSp: number;
  useDarkTheme: boolean;
  linkedFolderNames: string[];
  githubRepo: string;
  onboardingShown: boolean;
  decoderMode: DecoderMode;
  themeMode: ThemeMode;
  accentColor: string; // hex e.g. "#0084FF" or "" for default
  fontScale: number;
  uiScale: number;
  fontFamilyKey: string; // 'default' | 'grotesk' | 'sans' | 'serif' | 'mono' | 'cursive'
  listViewMode: ListViewMode;
  showLengthOnThumbnail: boolean;
  showHiddenFiles: boolean;
  recognizeNoMedia: boolean;
  fieldShowSize: boolean;
  fieldShowResolution: boolean;
  fieldShowNewTag: boolean;
  fieldShowThumbnails: boolean;
  fieldShowDate: boolean;
  fieldShowFormat: boolean;
  skipSilence: boolean;
  uiSort: LibrarySort;
  uiSortAscending: boolean;
  uiFilter: LibraryFilter;
  uiGridMode: boolean;
  uiFoldersView: boolean;
  telemetryOverlay: boolean;
  appLanguage: string;
  subtitleBackdropAlpha: number;
  subtitleTextColor: string;
  privatePinHash: string;
  autoPip: boolean;
}

export const DEFAULT_PLAYER_SETTINGS: PlayerSettings = {
  doubleTapSeekSeconds: 10,
  defaultPlaybackSpeed: 1.0,
  defaultAspectMode: 'FIT',
  resumePlayback: true,
  brightnessGestureEnabled: true,
  volumeGestureEnabled: true,
  seekGestureEnabled: true,
  backgroundPlayEnabled: false,
  autoPlayNext: true,
  subtitleFontSizeSp: 18,
  useDarkTheme: true,
  linkedFolderNames: [],
  githubRepo: 'stalker-one/EncodalPlayer',
  onboardingShown: false,
  decoderMode: 'HW_PLUS',
  themeMode: 'DARK',
  accentColor: '',
  fontScale: 1.0,
  uiScale: 1.0,
  fontFamilyKey: 'default',
  listViewMode: 'ALL_FOLDERS',
  showLengthOnThumbnail: true,
  showHiddenFiles: false,
  recognizeNoMedia: false,
  fieldShowSize: true,
  fieldShowResolution: true,
  fieldShowNewTag: true,
  fieldShowThumbnails: true,
  fieldShowDate: false,
  fieldShowFormat: true,
  skipSilence: false,
  uiSort: 'RECENT',
  uiSortAscending: false,
  uiFilter: 'ALL',
  uiGridMode: false,
  uiFoldersView: true,
  telemetryOverlay: false,
  appLanguage: 'en',
  subtitleBackdropAlpha: 0.65,
  subtitleTextColor: '#FFFFFF',
  privatePinHash: '',
  autoPip: true,
};

export interface MediaEntry {
  id: string;
  uri: string;
  title: string;
  folderName: string;
  mimeType: string;
  durationMs: number;
  lastPositionMs: number;
  fileSizeBytes: number;
  width: number;
  height: number;
  isStream: boolean;
  isAudioOnly: boolean;
  isImage: boolean;
  isFavorite: boolean;
  artist?: string;
  album?: string;
  subtitleUri?: string;
  subtitleLabel?: string;
  subtitleCues?: SubtitleCue[];
  thumbnailDataUrl?: string;
  lastPlayedAt: number;
  addedAt: number;
  hasBlob?: boolean;
  trashedAt?: number;
}

export interface SubtitleCue {
  startMs: number;
  endMs: number;
  text: string;
}

export interface PlaylistItem {
  id: string;
  name: string;
  mediaIds: string[];
  createdAt: number;
}

export interface FolderSummary {
  name: string;
  fileCount: number;
  videoCount: number;
  imageCount: number;
  audioCount: number;
  totalSizeBytes: number;
  thumb?: MediaEntry;
}

export interface PrivateVaultItem {
  id: string;
  name: string;
  mimeType: string;
  sizeBytes: number;
  addedAt: number;
}

export interface StatusItem {
  id: string;
  name: string;
  mimeType: string;
  sizeBytes: number;
  isVideo: boolean;
  addedAt: number;
  dataUrl?: string;
}

export interface EqBandState {
  bandIndex: number;
  centerFreqHz: number;
  levelMb: number; // -1500..1500 (-15dB..+15dB)
}

export interface EqualizerState {
  isSupported: boolean;
  isEnabled: boolean;
  minLevelMb: number;
  maxLevelMb: number;
  bands: EqBandState[];
  presets: string[];
  activePresetIndex: number;
}

export interface TransferPeer {
  id: string;
  name: string;
  host: string;
  port: number;
  pin: string;
}

export interface TransferHistoryEntry {
  id: string;
  deviceName: string;
  deviceAddress: string;
  direction: 'SENT' | 'RECEIVED';
  fileName: string;
  sizeBytes: number;
  timestamp: number;
  success: boolean;
  avgSpeedBytesPerSecond: number;
}

export type AppTab = 'library' | 'music' | 'streams' | 'transfer' | 'me';

export type ActiveRoute =
  | { name: 'library' }
  | { name: 'music' }
  | { name: 'streams' }
  | { name: 'transfer' }
  | { name: 'transfer_pick' }
  | { name: 'me' }
  | { name: 'playlists' }
  | { name: 'private' }
  | { name: 'bin' }
  | { name: 'status' }
  | { name: 'cloud' }
  | { name: 'popup' }
  | { name: 'manager' }
  | { name: 'theme' }
  | { name: 'settings_home' }
  | { name: 'settings_section'; section: SettingsSectionKey }
  | {
      name: 'player';
      mediaId?: string;
      directUri?: string;
      title?: string;
      playlistId?: string;
      audio?: boolean;
    };

export type SettingsSectionKey =
  | 'LIST'
  | 'PLAYER'
  | 'DECODER'
  | 'AUDIO'
  | 'SUBTITLE'
  | 'GENERAL'
  | 'DEVELOPMENT'
  | 'APP_LANGUAGE';
