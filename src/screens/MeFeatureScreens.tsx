import React, { useRef, useState } from 'react';
import {
  Cloud,
  Folder,
  FolderOpen,
  Image as ImageIcon,
  Lock,
  PictureInPicture2,
  Play,
  Plus,
  RotateCcw,
  Save,
  ShieldCheck,
  Trash2,
  Unlock,
  Upload,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import { ScreenTopBar } from '../components/MediaDialogs';
import { formatFileSize } from '../utils/format';

export const PrivateFolderScreen: React.FC = () => {
  const {
    settings,
    vaultItems,
    vaultUnlocked,
    setupVaultPin,
    unlockVault,
    lockVault,
    addFilesToVault,
    restoreFromVault,
    deleteFromVault,
    goBack,
    showMessage,
  } = useApp();

  const [pinInput, setPinInput] = useState('');
  const [confirmPin, setConfirmPin] = useState('');
  const [pinError, setPinError] = useState('');
  const inputRef = useRef<HTMLInputElement | null>(null);

  const hasPin = Boolean(settings.privatePinHash);

  const handleUnlock = async (e: React.FormEvent) => {
    e.preventDefault();
    setPinError('');
    if (!hasPin) {
      if (pinInput.length < 4) {
        setPinError('Enter at least 4 digits');
        return;
      }
      if (pinInput !== confirmPin) {
        setPinError('PINs do not match');
        return;
      }
      await setupVaultPin(pinInput);
      setPinInput('');
      setConfirmPin('');
    } else {
      const ok = await unlockVault(pinInput);
      if (!ok) setPinError('Incorrect PIN');
      else setPinInput('');
    }
  };

  return (
    <div className="h-full flex flex-col">
      <input
        ref={inputRef}
        type="file"
        multiple
        className="hidden"
        onChange={(e) => {
          if (e.target.files?.length) void addFilesToVault(e.target.files);
          e.target.value = '';
        }}
      />

      <ScreenTopBar
        title="Private Folder"
        subtitle={vaultUnlocked ? `${vaultItems.length} locked file${vaultItems.length === 1 ? '' : 's'}` : 'PIN Protected Vault'}
        onBack={() => {
          lockVault();
          goBack();
        }}
        actions={
          vaultUnlocked ? (
            <div className="flex items-center gap-1.5">
              <button
                type="button"
                onClick={() => inputRef.current?.click()}
                className="px-3 py-1.5 rounded-xl text-xs font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] flex items-center gap-1"
              >
                <Plus className="w-3.5 h-3.5" />
                Add
              </button>
              <button
                type="button"
                onClick={() => {
                  lockVault();
                  showMessage('Vault locked');
                }}
                className="p-2 rounded-xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)]"
                title="Lock Vault"
              >
                <Lock className="w-4 h-4" />
              </button>
            </div>
          ) : null
        }
      />

      <div className="flex-1 overflow-y-auto p-4 sm:p-6">
        {!vaultUnlocked ? (
          <form
            onSubmit={handleUnlock}
            className="max-w-sm mx-auto mt-8 rounded-3xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-6 space-y-4 text-center"
          >
            <div className="w-14 h-14 rounded-2xl bg-[#7C3AED]/15 text-[#7C3AED] mx-auto flex items-center justify-center">
              <ShieldCheck className="w-7 h-7" />
            </div>
            <div>
              <h2 className="font-display text-xl font-bold">{hasPin ? 'Unlock Private Folder' : 'Create Vault PIN'}</h2>
              <p className="text-xs text-[var(--encodal-text-muted)] mt-1">
                {hasPin
                  ? 'Enter your 4+ digit PIN to view hidden media files.'
                  : 'Set a PIN to protect private videos, photos, and documents locally.'}
              </p>
            </div>

            <input
              type="password"
              inputMode="numeric"
              value={pinInput}
              onChange={(e) => setPinInput(e.target.value)}
              placeholder={hasPin ? 'Enter PIN' : 'New PIN (4+ digits)'}
              className="w-full text-center tracking-widest rounded-xl border border-[var(--encodal-outline)] bg-[var(--encodal-bg)] px-4 py-3 text-base font-mono-tabular outline-none"
              autoFocus
            />

            {!hasPin && (
              <input
                type="password"
                inputMode="numeric"
                value={confirmPin}
                onChange={(e) => setConfirmPin(e.target.value)}
                placeholder="Confirm PIN"
                className="w-full text-center tracking-widest rounded-xl border border-[var(--encodal-outline)] bg-[var(--encodal-bg)] px-4 py-3 text-base font-mono-tabular outline-none"
              />
            )}

            {pinError && <p className="text-xs text-rose-500 font-semibold">{pinError}</p>}

            <button
              type="submit"
              className="w-full py-3 rounded-xl bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] font-bold text-sm flex items-center justify-center gap-2"
            >
              <Unlock className="w-4 h-4" />
              {hasPin ? 'Unlock Vault' : 'Save PIN & Enter'}
            </button>
          </form>
        ) : vaultItems.length === 0 ? (
          <div className="py-20 text-center space-y-3">
            <Lock className="w-12 h-12 mx-auto text-[var(--encodal-text-muted)] opacity-50" />
            <p className="text-sm text-[var(--encodal-text-muted)]">
              Private Folder is empty. Add files directly or move items here from any media menu.
            </p>
          </div>
        ) : (
          <div className="space-y-2.5">
            {vaultItems.map((item) => (
              <div
                key={item.id}
                className="flex items-center gap-3 p-3.5 rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)]"
              >
                <div className="w-10 h-10 rounded-xl bg-[#7C3AED]/15 text-[#7C3AED] flex items-center justify-center shrink-0">
                  <Lock className="w-5 h-5" />
                </div>
                <div className="flex-1 min-w-0">
                  <h4 className="font-semibold text-sm truncate">{item.name}</h4>
                  <p className="text-xs text-[var(--encodal-text-muted)]">
                    {formatFileSize(item.sizeBytes)} • {new Date(item.addedAt).toLocaleDateString()}
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => void restoreFromVault(item)}
                  className="px-3 py-1.5 rounded-xl text-xs font-semibold bg-[var(--encodal-surface-elevated)] flex items-center gap-1"
                >
                  <RotateCcw className="w-3.5 h-3.5" />
                  Restore
                </button>
                <button
                  type="button"
                  onClick={() => void deleteFromVault(item)}
                  className="p-2 rounded-xl text-rose-500 hover:bg-rose-500/10"
                >
                  <Trash2 className="w-4 h-4" />
                </button>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};

export const RecycleBinScreen: React.FC = () => {
  const { trashedEntries, restoreFromBin, deleteForever, emptyRecycleBin, goBack } = useApp();

  return (
    <div className="h-full flex flex-col">
      <ScreenTopBar
        title="Recycle Bin"
        subtitle="Items auto-delete after 30 days"
        onBack={goBack}
        actions={
          trashedEntries.length > 0 ? (
            <button
              type="button"
              onClick={emptyRecycleBin}
              className="px-3 py-1.5 rounded-xl text-xs font-bold bg-rose-500/15 text-rose-500"
            >
              Empty Bin
            </button>
          ) : null
        }
      />

      <div className="flex-1 overflow-y-auto p-4 sm:p-6 space-y-2.5">
        {trashedEntries.length === 0 ? (
          <div className="py-20 text-center space-y-2">
            <Trash2 className="w-12 h-12 mx-auto text-[var(--encodal-text-muted)] opacity-50" />
            <p className="text-sm text-[var(--encodal-text-muted)]">Recycle Bin is empty.</p>
          </div>
        ) : (
          trashedEntries.map((entry) => {
            const daysLeft = Math.max(
              0,
              30 - Math.floor((Date.now() - (entry.trashedAt || Date.now())) / (24 * 60 * 60 * 1000))
            );
            return (
              <div
                key={entry.id}
                className="flex items-center gap-3 p-3.5 rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)]"
              >
                <div className="flex-1 min-w-0">
                  <h4 className="font-semibold text-sm truncate">{entry.title}</h4>
                  <p className="text-xs text-[var(--encodal-text-muted)]">
                    {entry.folderName} • {daysLeft} day{daysLeft === 1 ? '' : 's'} remaining
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => restoreFromBin(entry)}
                  className="px-3 py-1.5 rounded-xl text-xs font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] flex items-center gap-1"
                >
                  <RotateCcw className="w-3.5 h-3.5" />
                  Restore
                </button>
                <button
                  type="button"
                  onClick={() => deleteForever(entry)}
                  className="p-2 rounded-xl text-rose-500 hover:bg-rose-500/10"
                  title="Delete permanently"
                >
                  <Trash2 className="w-4 h-4" />
                </button>
              </div>
            );
          })
        )}
      </div>
    </div>
  );
};

export const StatusSaverScreen: React.FC = () => {
  const { statusItems, addStatusFiles, saveStatusToLibrary, deleteStatusItem, goBack } = useApp();
  const pickerRef = useRef<HTMLInputElement | null>(null);

  return (
    <div className="h-full flex flex-col">
      <input
        ref={pickerRef}
        type="file"
        multiple
        accept="image/*,video/*"
        className="hidden"
        onChange={(e) => {
          if (e.target.files?.length) void addStatusFiles(e.target.files);
          e.target.value = '';
        }}
      />

      <ScreenTopBar
        title="Status Saver"
        subtitle="Archive status photos & short clips locally"
        onBack={goBack}
        actions={
          <button
            type="button"
            onClick={() => pickerRef.current?.click()}
            className="px-3 py-1.5 rounded-xl text-xs font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] flex items-center gap-1"
          >
            <Upload className="w-3.5 h-3.5" />
            Import
          </button>
        }
      />

      <div className="flex-1 overflow-y-auto p-4 sm:p-6">
        {statusItems.length === 0 ? (
          <div className="py-20 text-center space-y-3">
            <ImageIcon className="w-12 h-12 mx-auto text-[#16A34A] opacity-60" />
            <p className="text-sm text-[var(--encodal-text-muted)]">
              Import status images or short videos to archive them and save copies into your Encodal library.
            </p>
          </div>
        ) : (
          <div className="grid grid-cols-2 sm:grid-cols-3 gap-3">
            {statusItems.map((item) => (
              <div
                key={item.id}
                className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] overflow-hidden flex flex-col"
              >
                <div className="aspect-square bg-[var(--encodal-surface-elevated)] flex items-center justify-center overflow-hidden">
                  {item.dataUrl ? (
                    <img src={item.dataUrl} alt={item.name} className="w-full h-full object-cover" />
                  ) : (
                    <ImageIcon className="w-8 h-8 text-[var(--encodal-text-muted)]" />
                  )}
                </div>
                <div className="p-2.5 space-y-2">
                  <div className="text-xs font-semibold truncate">{item.name}</div>
                  <div className="flex gap-1.5">
                    <button
                      type="button"
                      onClick={() => void saveStatusToLibrary(item)}
                      className="flex-1 py-1.5 rounded-xl text-[11px] font-bold bg-[#16A34A] text-white flex items-center justify-center gap-1"
                    >
                      <Save className="w-3 h-3" />
                      Save
                    </button>
                    <button
                      type="button"
                      onClick={() => void deleteStatusItem(item)}
                      className="p-1.5 rounded-xl text-rose-500 bg-rose-500/10"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  </div>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};

export const CloudDriveScreen: React.FC = () => {
  const { addStream, entries, playMedia, goBack } = useApp();
  const [url, setUrl] = useState('');
  const [label, setLabel] = useState('');
  const cloudStreams = entries.filter((e) => e.isStream);

  return (
    <div className="h-full flex flex-col">
      <ScreenTopBar title="Cloud Drive" subtitle="Direct HTTPS, WebDAV & CDN media links" onBack={goBack} />
      <div className="flex-1 overflow-y-auto p-4 sm:p-6 space-y-4">
        <div className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-5 space-y-3">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-[#2563EB]/15 text-[#2563EB] flex items-center justify-center">
              <Cloud className="w-5 h-5" />
            </div>
            <div>
              <h2 className="font-display font-bold text-base">Mount Direct Cloud URL</h2>
              <p className="text-xs text-[var(--encodal-text-muted)]">Stream videos or audio directly from cloud shares</p>
            </div>
          </div>
          <input
            type="url"
            value={url}
            onChange={(e) => setUrl(e.target.value)}
            placeholder="https://cdn.example.com/movie.mp4"
            className="w-full rounded-xl border border-[var(--encodal-outline)] bg-[var(--encodal-bg)] px-3 py-2.5 text-sm outline-none"
          />
          <input
            type="text"
            value={label}
            onChange={(e) => setLabel(e.target.value)}
            placeholder="Label (optional)"
            className="w-full rounded-xl border border-[var(--encodal-outline)] bg-[var(--encodal-bg)] px-3 py-2.5 text-sm outline-none"
          />
          <button
            type="button"
            disabled={!url.trim().startsWith('http')}
            onClick={() => {
              addStream(url.trim(), label.trim() || null, true);
              setUrl('');
              setLabel('');
            }}
            className="w-full py-2.5 rounded-xl bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] font-bold text-sm disabled:opacity-40"
          >
            Open & Play Cloud Media
          </button>
        </div>

        <div className="space-y-2">
          <h3 className="font-display font-bold text-sm text-[var(--encodal-text-muted)]">
            Mounted Cloud & Stream Links ({cloudStreams.length})
          </h3>
          {cloudStreams.map((item) => (
            <button
              key={item.id}
              type="button"
              onClick={() => playMedia(item, cloudStreams)}
              className="w-full flex items-center gap-3 p-3 rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] text-left"
            >
              <Cloud className="w-5 h-5 text-[#2563EB] shrink-0" />
              <div className="flex-1 min-w-0">
                <div className="font-semibold text-sm truncate">{item.title}</div>
                <div className="text-xs text-[var(--encodal-text-muted)] truncate">{item.uri}</div>
              </div>
              <Play className="w-4 h-4 text-[var(--encodal-primary)]" />
            </button>
          ))}
        </div>
      </div>
    </div>
  );
};

export const PopupPlayScreen: React.FC = () => {
  const { settings, updateSettings, entries, setPopupEntry, goBack, showMessage } = useApp();
  const videos = entries.filter((e) => !e.isAudioOnly && !e.isImage);

  return (
    <div className="h-full flex flex-col">
      <ScreenTopBar title="Custom Pop-up Play" subtitle="Floating PiP mini-player preferences" onBack={goBack} />
      <div className="flex-1 overflow-y-auto p-4 sm:p-6 space-y-4">
        <div className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-5 flex items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="w-11 h-11 rounded-2xl bg-[#F59E0B]/15 text-[#F59E0B] flex items-center justify-center shrink-0">
              <PictureInPicture2 className="w-6 h-6" />
            </div>
            <div>
              <h2 className="font-display font-bold text-base">Auto Pop-up on Back</h2>
              <p className="text-xs text-[var(--encodal-text-muted)]">
                Continue watching in a floating window when leaving the video player
              </p>
            </div>
          </div>
          <input
            type="checkbox"
            checked={settings.autoPip}
            onChange={(e) => updateSettings({ autoPip: e.target.checked })}
            className="w-5 h-5 accent-[var(--encodal-primary)] cursor-pointer"
          />
        </div>

        <div className="space-y-2">
          <h3 className="font-display font-bold text-sm text-[var(--encodal-text-muted)]">
            Launch Video in Floating Pop-up Window
          </h3>
          {videos.length === 0 ? (
            <p className="text-sm text-[var(--encodal-text-muted)]">Import a video or load sample streams first.</p>
          ) : (
            videos.map((v) => (
              <button
                key={v.id}
                type="button"
                onClick={() => {
                  setPopupEntry(v);
                  showMessage(`Launched "${v.title}" in Pop-up window`);
                }}
                className="w-full flex items-center justify-between p-3.5 rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] text-left"
              >
                <span className="font-semibold text-sm truncate pr-3">{v.title}</span>
                <span className="px-3 py-1 rounded-xl bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] text-xs font-bold shrink-0">
                  Pop-up
                </span>
              </button>
            ))
          )}
        </div>
      </div>
    </div>
  );
};

export const MediaManagerScreen: React.FC = () => {
  const { folders, entries, setSelectedFolder, navigateToTab, importDirectory, softDeleteToBin, goBack } = useApp();

  return (
    <div className="h-full flex flex-col">
      <ScreenTopBar
        title="Media Manager"
        subtitle={`${folders.length} folders • ${entries.length} total items`}
        onBack={goBack}
        actions={
          <button
            type="button"
            onClick={() => void importDirectory()}
            className="px-3 py-1.5 rounded-xl text-xs font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] flex items-center gap-1"
          >
            <FolderOpen className="w-3.5 h-3.5" />
            Import Folder
          </button>
        }
      />

      <div className="flex-1 overflow-y-auto p-4 sm:p-6 space-y-3">
        {folders.length === 0 ? (
          <div className="py-20 text-center text-sm text-[var(--encodal-text-muted)]">No managed folders yet.</div>
        ) : (
          folders.map((folder) => (
            <div
              key={folder.name}
              className="flex items-center justify-between p-4 rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)]"
            >
              <button
                type="button"
                onClick={() => {
                  setSelectedFolder(folder.name);
                  navigateToTab('library');
                }}
                className="flex items-center gap-3 flex-1 min-w-0 text-left"
              >
                <Folder className="w-6 h-6 text-[#0284C7] shrink-0" />
                <div className="min-w-0">
                  <div className="font-semibold text-sm truncate">{folder.name}</div>
                  <div className="text-xs text-[var(--encodal-text-muted)]">
                    {folder.fileCount} files • {formatFileSize(folder.totalSizeBytes) || '0 B'}
                  </div>
                </div>
              </button>
              <button
                type="button"
                onClick={() => {
                  entries
                    .filter((e) => e.folderName === folder.name)
                    .forEach((e) => softDeleteToBin(e));
                }}
                className="p-2 rounded-xl text-rose-500 hover:bg-rose-500/10"
                title="Move folder items to Recycle Bin"
              >
                <Trash2 className="w-4 h-4" />
              </button>
            </div>
          ))
        )}
      </div>
    </div>
  );
};
