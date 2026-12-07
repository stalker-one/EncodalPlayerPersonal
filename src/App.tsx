import React, { useEffect, useRef, useState } from 'react';
import { Disc3, FolderOpen, Maximize2, Radio, Share2, User, X } from 'lucide-react';
import { AppProvider, useApp } from './context/AppContext';
import { ThemeApplicator } from './context/ThemeProvider';
import type { AppTab } from './types/media';
import { StartupSplashOverlay } from './components/StartupSplashOverlay';
import {
  AddStreamDialog,
  AddToPlaylistDialog,
  CreatePlaylistDialog,
  ImageViewerDialog,
  MediaInfoDialog,
} from './components/MediaDialogs';
import { LibraryScreen } from './screens/LibraryScreen';
import { MusicScreen } from './screens/MusicScreen';
import { PlaylistsScreen } from './screens/PlaylistsScreen';
import { StreamsScreen } from './screens/StreamsScreen';
import { TransferScreen } from './screens/TransferScreen';
import { SelectFilesScreen } from './screens/SelectFilesScreen';
import { PlayerScreen } from './screens/PlayerScreen';
import { MusicPlayerScreen } from './screens/MusicPlayerScreen';
import { MeScreen } from './screens/MeScreen';
import {
  CloudDriveScreen,
  MediaManagerScreen,
  PopupPlayScreen,
  PrivateFolderScreen,
  RecycleBinScreen,
  StatusSaverScreen,
} from './screens/MeFeatureScreens';
import { ThemeScreen } from './screens/ThemeScreen';
import { SettingsHomeScreen, SettingsSectionScreen } from './screens/SettingsScreen';
import { resolveMediaPlayableUrl } from './utils/mediaStorage';

const NAV_TABS: Array<{ id: AppTab; label: string; icon: typeof FolderOpen }> = [
  { id: 'library', label: 'Library', icon: FolderOpen },
  { id: 'music', label: 'Music', icon: Disc3 },
  { id: 'streams', label: 'Streams', icon: Radio },
  { id: 'transfer', label: 'Transfer', icon: Share2 },
  { id: 'me', label: 'Me', icon: User },
];

const FloatingPopupPlayer: React.FC = () => {
  const { popupEntry, setPopupEntry, playMedia } = useApp();
  const [url, setUrl] = useState('');

  useEffect(() => {
    if (!popupEntry) {
      setUrl('');
      return;
    }
    void resolveMediaPlayableUrl(popupEntry).then(setUrl);
  }, [popupEntry]);

  if (!popupEntry || !url) return null;

  return (
    <div className="fixed bottom-20 md:bottom-6 left-4 z-40 w-64 sm:w-72 rounded-2xl overflow-hidden bg-black border border-[var(--encodal-outline)] shadow-2xl">
      <div className="flex items-center justify-between px-2.5 py-1.5 bg-black/80 text-white text-xs">
        <span className="truncate font-semibold">{popupEntry.title}</span>
        <div className="flex items-center gap-1 shrink-0">
          <button
            type="button"
            onClick={() => {
              const e = popupEntry;
              setPopupEntry(null);
              playMedia(e);
            }}
            className="p-1 rounded hover:bg-white/15"
            title="Expand to full player"
          >
            <Maximize2 className="w-3.5 h-3.5" />
          </button>
          <button
            type="button"
            onClick={() => setPopupEntry(null)}
            className="p-1 rounded hover:bg-white/15"
            title="Close Pop-up"
          >
            <X className="w-3.5 h-3.5" />
          </button>
        </div>
      </div>
      <video src={url} controls autoPlay playsInline className="w-full aspect-video bg-black" />
    </div>
  );
};

const EncodalShell: React.FC = () => {
  const {
    route,
    currentTab,
    navigateToTab,
    settings,
    snackbar,
    importFiles,
    updateSettings,
    showAddStreamModal,
    setShowAddStreamModal,
    addStream,
    showCreatePlaylistModal,
    setShowCreatePlaylistModal,
    createPlaylist,
    pendingPlaylistMedia,
    setPendingPlaylistMedia,
    playlists,
    addMediaToPlaylist,
    infoMedia,
    setInfoMedia,
    imageViewerEntry,
    setImageViewerEntry,
  } = useApp();

  const [showSplash, setShowSplash] = useState(true);
  const folderInputRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    const handler = () => folderInputRef.current?.click();
    window.addEventListener('encodal:open-folder-picker', handler);
    return () => window.removeEventListener('encodal:open-folder-picker', handler);
  }, []);

  const isPlayerRoute = route.name === 'player';

  const renderScreen = () => {
    switch (route.name) {
      case 'library':
        return <LibraryScreen />;
      case 'music':
        return <MusicScreen />;
      case 'playlists':
        return <PlaylistsScreen />;
      case 'streams':
        return <StreamsScreen />;
      case 'transfer':
        return <TransferScreen />;
      case 'transfer_pick':
        return <SelectFilesScreen />;
      case 'me':
        return <MeScreen />;
      case 'private':
        return <PrivateFolderScreen />;
      case 'bin':
        return <RecycleBinScreen />;
      case 'status':
        return <StatusSaverScreen />;
      case 'cloud':
        return <CloudDriveScreen />;
      case 'popup':
        return <PopupPlayScreen />;
      case 'manager':
        return <MediaManagerScreen />;
      case 'theme':
        return <ThemeScreen />;
      case 'settings_home':
        return <SettingsHomeScreen />;
      case 'settings_section':
        return <SettingsSectionScreen section={route.section} />;
      case 'player':
        return route.audio ? <MusicPlayerScreen /> : <PlayerScreen />;
    }
  };

  return (
    <div className="h-screen w-screen overflow-hidden flex flex-col md:flex-row bg-[var(--encodal-bg)] text-[var(--encodal-text)]">
      <ThemeApplicator settings={settings} />

      {/* Fallback directory picker for browsers without showDirectoryPicker */}
      <input
        ref={folderInputRef}
        type="file"
        multiple
        webkitdirectory=""
        className="hidden"
        onChange={(e) => {
          if (e.target.files?.length) {
            const firstRel = (e.target.files[0] as File & { webkitRelativePath?: string }).webkitRelativePath || '';
            const folderName = firstRel.split('/')[0] || 'Imported Folder';
            if (!settings.linkedFolderNames.includes(folderName)) {
              updateSettings({ linkedFolderNames: [...settings.linkedFolderNames, folderName] });
            }
            void importFiles(e.target.files, folderName);
          }
          e.target.value = '';
        }}
      />

      {/* Desktop Navigation Rail */}
      {!isPlayerRoute && (
        <aside className="hidden md:flex flex-col items-center w-20 py-4 border-r border-[var(--encodal-outline-variant)] bg-[var(--encodal-surface)] shrink-0 gap-3 z-20">
          <div className="mb-2">
            <img
              src="/assets/encodal_play_icon.jpg"
              alt="Encodal"
              className="w-10 h-10 rounded-xl object-cover border border-[var(--encodal-outline)]"
            />
          </div>
          {NAV_TABS.map((tab) => {
            const Icon = tab.icon;
            const active = currentTab === tab.id;
            return (
              <button
                key={tab.id}
                type="button"
                onClick={() => navigateToTab(tab.id)}
                className="flex flex-col items-center gap-1 w-16 py-2 rounded-2xl transition group"
              >
                <div
                  className={`w-12 h-8 rounded-full flex items-center justify-center transition ${
                    active
                      ? 'bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)]'
                      : 'text-[var(--encodal-text-muted)] group-hover:bg-[var(--encodal-surface-elevated)]'
                  }`}
                >
                  <Icon className="w-5 h-5" />
                </div>
                <span
                  className={`text-[11px] font-semibold ${
                    active ? 'text-[var(--encodal-primary)]' : 'text-[var(--encodal-text-muted)]'
                  }`}
                >
                  {tab.label}
                </span>
              </button>
            );
          })}
        </aside>
      )}

      {/* Main Content Area (supports optional uiScale on content without distoring nav bar) */}
      <main className="flex-1 min-w-0 min-h-0 relative overflow-hidden">
        <div
          className="h-full w-full"
          style={
            settings.uiScale !== 1 && !isPlayerRoute
              ? {
                  zoom: settings.uiScale,
                }
              : undefined
          }
        >
          {renderScreen()}
        </div>
      </main>

      {/* Mobile Bottom Navigation Bar */}
      {!isPlayerRoute && (
        <nav className="md:hidden border-t border-[var(--encodal-outline-variant)] bg-[var(--encodal-surface)] px-2 py-1.5 flex items-center justify-around shrink-0 z-20">
          {NAV_TABS.map((tab) => {
            const Icon = tab.icon;
            const active = currentTab === tab.id;
            return (
              <button
                key={tab.id}
                type="button"
                onClick={() => navigateToTab(tab.id)}
                className="flex flex-col items-center gap-0.5 py-1 px-3 rounded-xl"
              >
                <div
                  className={`px-3.5 py-1 rounded-full transition ${
                    active
                      ? 'bg-[var(--encodal-primary)]/18 text-[var(--encodal-primary)]'
                      : 'text-[var(--encodal-text-muted)]'
                  }`}
                >
                  <Icon className="w-5 h-5" />
                </div>
                <span
                  className={`text-[10px] font-semibold ${
                    active ? 'text-[var(--encodal-primary)]' : 'text-[var(--encodal-text-muted)]'
                  }`}
                >
                  {tab.label}
                </span>
              </button>
            );
          })}
        </nav>
      )}

      {/* Floating Pop-up Video Window */}
      {!isPlayerRoute && <FloatingPopupPlayer />}

      {/* Global Dialogs */}
      <AddStreamDialog
        open={showAddStreamModal}
        onClose={() => setShowAddStreamModal(false)}
        onConfirm={(url, title) => addStream(url, title, true)}
      />
      <CreatePlaylistDialog
        open={showCreatePlaylistModal}
        onClose={() => setShowCreatePlaylistModal(false)}
        onCreate={(name) => createPlaylist(name)}
      />
      <AddToPlaylistDialog
        entry={pendingPlaylistMedia}
        playlists={playlists}
        onClose={() => setPendingPlaylistMedia(null)}
        onSelectPlaylist={(plId) => {
          if (pendingPlaylistMedia) addMediaToPlaylist(plId, pendingPlaylistMedia.id);
        }}
        onCreatePlaylist={createPlaylist}
      />
      <MediaInfoDialog entry={infoMedia} onClose={() => setInfoMedia(null)} />
      <ImageViewerDialog entry={imageViewerEntry} onClose={() => setImageViewerEntry(null)} />

      {/* Snackbar Toast */}
      {snackbar && (
        <div className="fixed bottom-20 md:bottom-6 left-1/2 -translate-x-1/2 z-50 px-4 py-2.5 rounded-2xl bg-[var(--encodal-surface-elevated)] border border-[var(--encodal-outline)] text-sm font-medium shadow-2xl pointer-events-none">
          {snackbar}
        </div>
      )}

      {showSplash && <StartupSplashOverlay onDismiss={() => setShowSplash(false)} />}
    </div>
  );
};

export const App: React.FC = () => (
  <AppProvider>
    <EncodalShell />
  </AppProvider>
);

export default App;
