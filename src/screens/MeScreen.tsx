import React, { useEffect, useState } from 'react';
import {
  ChevronRight,
  Cloud,
  FileText,
  FolderCog,
  Gavel,
  HardDrive,
  HelpCircle,
  Image as ImageIcon,
  ListPlus,
  Lock,
  Music,
  Network,
  Palette,
  PictureInPicture2,
  Play,
  RefreshCw,
  Settings,
  Trash2,
  X,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import { formatFileSize } from '../utils/format';

export const MeScreen: React.FC = () => {
  const { entries, trashedEntries, vaultItems, navigate, navigateToTab } = useApp();
  const [storageEstimate, setStorageEstimate] = useState<{ usage: number; quota: number } | null>(null);
  const [showLegal, setShowLegal] = useState(false);
  const [showHelp, setShowHelp] = useState(false);

  useEffect(() => {
    if (navigator.storage?.estimate) {
      navigator.storage
        .estimate()
        .then((est) => setStorageEstimate({ usage: est.usage || 0, quota: est.quota || 0 }))
        .catch(() => {});
    }
  }, [entries.length, vaultItems.length]);

  const libraryBytes = entries.reduce((sum, e) => sum + (e.fileSizeBytes || 0), 0);
  const usedBytes = Math.max(libraryBytes, storageEstimate?.usage || 0);
  const quotaBytes = storageEstimate?.quota || Math.max(usedBytes * 4, 1024 * 1024 * 1024);
  const pct = Math.min(100, Math.max(2, Math.round((usedBytes / quotaBytes) * 100)));

  const gridItems = [
    { label: 'File Transfer', icon: RefreshCw, tint: '#16A34A', onClick: () => navigateToTab('transfer') },
    { label: 'Private Folder', icon: Lock, tint: '#7C3AED', onClick: () => navigate({ name: 'private' }) },
    { label: 'Video Playlists', icon: ListPlus, tint: '#EA580C', onClick: () => navigate({ name: 'playlists' }) },
    { label: 'Media Manager', icon: FolderCog, tint: '#0284C7', onClick: () => navigate({ name: 'manager' }) },
    { label: 'Local Network', icon: Network, tint: '#0D9488', isNew: true, onClick: () => navigateToTab('streams') },
    { label: 'Music Player', icon: Music, tint: '#DB2777', onClick: () => navigateToTab('music') },
    { label: 'Cloud Drive', icon: Cloud, tint: '#2563EB', onClick: () => navigate({ name: 'cloud' }) },
    {
      label: `Recycle Bin${trashedEntries.length ? ` (${trashedEntries.length})` : ''}`,
      icon: Trash2,
      tint: '#DC2626',
      onClick: () => navigate({ name: 'bin' }),
    },
  ];

  return (
    <div className="h-full overflow-y-auto pb-24">
      {/* Gradient Hero */}
      <div className="px-4 sm:px-6 py-5 bg-gradient-to-b from-[color-mix(in_srgb,var(--encodal-primary)_22%,transparent)] to-[var(--encodal-bg)] border-b border-[var(--encodal-outline-variant)] space-y-4">
        <div className="flex items-center gap-4">
          <div className="w-16 h-16 rounded-2xl bg-[#0B1220] border border-[var(--encodal-outline)] flex items-center justify-center shrink-0">
            <Play className="w-9 h-9 text-[#3B82F6] fill-current" />
          </div>
          <div>
            <h1 className="font-display text-2xl font-bold">Encodal Player Hub</h1>
            <p className="text-xs sm:text-sm text-[var(--encodal-text-muted)]">
              Local-First Vault & Hardware Suite
            </p>
          </div>
        </div>

        {/* Storage Card */}
        <div className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] p-4 space-y-2.5">
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-2.5">
              <HardDrive className="w-5 h-5 text-[var(--encodal-primary)]" />
              <span className="font-semibold text-sm">Device Media Storage</span>
            </div>
            <span className="text-xs font-mono-tabular text-[var(--encodal-text-muted)]">
              {formatFileSize(usedBytes) || '0 B'} / {formatFileSize(quotaBytes)}
            </span>
          </div>
          <div className="h-2 rounded-full bg-[var(--encodal-surface-elevated)] overflow-hidden">
            <div className="h-full rounded-full bg-[var(--encodal-primary)]" style={{ width: `${pct}%` }} />
          </div>
        </div>
      </div>

      {/* Main Hub Controls */}
      <div className="p-4 sm:p-6 space-y-4">
        {/* 8-Tile Grid */}
        <div className="grid grid-cols-4 gap-2.5">
          {gridItems.map((item) => {
            const Icon = item.icon;
            return (
              <button
                key={item.label}
                type="button"
                onClick={item.onClick}
                className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] hover:border-[var(--encodal-outline)] py-3.5 px-1.5 flex flex-col items-center justify-center gap-2 transition relative"
              >
                <div className="relative">
                  <div
                    className="w-11 h-11 rounded-2xl flex items-center justify-center"
                    style={{ backgroundColor: `${item.tint}22`, color: item.tint }}
                  >
                    <Icon className="w-5 h-5" />
                  </div>
                  {item.isNew && (
                    <span className="absolute -top-1 -right-2 px-1 py-0.5 rounded bg-[#5B6CE0] text-white text-[8px] font-bold">
                      NEW
                    </span>
                  )}
                </div>
                <span className="text-[11px] sm:text-xs font-medium text-center leading-tight line-clamp-2">
                  {item.label}
                </span>
              </button>
            );
          })}
        </div>

        {/* Status Saver Highlight Card */}
        <button
          type="button"
          onClick={() => navigate({ name: 'status' })}
          className="w-full rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] hover:border-[var(--encodal-outline)] p-4 flex items-center gap-3.5 text-left transition"
        >
          <div className="w-12 h-12 rounded-2xl bg-[#22C55E]/15 text-[#16A34A] flex items-center justify-center shrink-0">
            <ImageIcon className="w-6 h-6" />
          </div>
          <div className="flex-1 min-w-0">
            <div className="font-semibold text-base">Status Saver</div>
            <div className="text-xs text-[var(--encodal-text-muted)]">
              Save & archive status photos and short clips locally
            </div>
          </div>
          <ChevronRight className="w-5 h-5 text-[var(--encodal-text-muted)] shrink-0" />
        </button>

        {/* Settings / Theme / Popup / Legal / Help List Card */}
        <div className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] divide-y divide-[var(--encodal-outline-variant)]/60 overflow-hidden">
          {[
            { label: 'App Theme', icon: Palette, tint: '#5B6CE0', onClick: () => navigate({ name: 'theme' }) },
            { label: 'Settings', icon: Settings, tint: '#0EA5E9', onClick: () => navigate({ name: 'settings_home' }) },
            {
              label: 'Custom Pop-up Play',
              icon: PictureInPicture2,
              tint: '#F59E0B',
              onClick: () => navigate({ name: 'popup' }),
            },
            {
              label: 'Legal & Licenses',
              icon: Gavel,
              tint: '#10B981',
              trailing: FileText,
              onClick: () => setShowLegal(true),
            },
            {
              label: 'Help & Feedback',
              icon: HelpCircle,
              tint: '#A855F7',
              onClick: () => setShowHelp(true),
            },
          ].map((row) => {
            const Icon = row.icon;
            const Trailing = row.trailing || ChevronRight;
            return (
              <button
                key={row.label}
                type="button"
                onClick={row.onClick}
                className="w-full flex items-center gap-3.5 px-4 py-3.5 hover:bg-[var(--encodal-surface-elevated)]/60 transition text-left"
              >
                <Icon className="w-5 h-5 shrink-0" style={{ color: row.tint }} />
                <span className="flex-1 font-medium text-sm sm:text-base">{row.label}</span>
                <Trailing className="w-4 h-4 text-[var(--encodal-text-muted)] shrink-0" />
              </button>
            );
          })}
        </div>
      </div>

      {/* Legal Modal */}
      {showLegal && (
        <div className="fixed inset-0 z-50 bg-black/70 backdrop-blur-xs flex items-center justify-center p-4" onClick={() => setShowLegal(false)}>
          <div
            className="w-full max-w-md rounded-3xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-6 space-y-3"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between">
              <h3 className="font-display font-bold text-lg">Legal & Open-Source Licenses</h3>
              <button type="button" onClick={() => setShowLegal(false)} className="p-1.5 rounded-lg">
                <X className="w-5 h-5" />
              </button>
            </div>
            <p className="text-xs sm:text-sm text-[var(--encodal-text-secondary)] leading-relaxed">
              Encodal Player operates locally on your device using IndexedDB, HTML5 Media, Web Audio Equalizer, and hls.js.
              All imported files remain private in your browser storage. Open-source components include React, Lucide Icons, hls.js (Apache-2.0), and qrcode.react (ISC).
            </p>
          </div>
        </div>
      )}

      {/* Help Modal */}
      {showHelp && (
        <div className="fixed inset-0 z-50 bg-black/70 backdrop-blur-xs flex items-center justify-center p-4" onClick={() => setShowHelp(false)}>
          <div
            className="w-full max-w-md rounded-3xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-6 space-y-3"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between">
              <h3 className="font-display font-bold text-lg">Help & Gestures Guide</h3>
              <button type="button" onClick={() => setShowHelp(false)} className="p-1.5 rounded-lg">
                <X className="w-5 h-5" />
              </button>
            </div>
            <ul className="text-xs sm:text-sm text-[var(--encodal-text-secondary)] space-y-2 list-disc pl-4">
              <li>Drag & drop videos, audio, or photos onto the Library screen to import immediately.</li>
              <li>In the Video Player: swipe horizontally to seek, swipe left vertically for brightness, swipe right vertically for volume.</li>
              <li>Double-tap left/right edges to skip by your configured step, or double-tap center to play/pause.</li>
              <li>Open Encodal Player in two browser tabs to send files live via Encodal Share & QR codes.</li>
            </ul>
          </div>
        </div>
      )}
    </div>
  );
};
