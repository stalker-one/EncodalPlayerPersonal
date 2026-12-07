import React from 'react';
import {
  Check,
  ChevronRight,
  CloudDownload,
  Code,
  Cpu,
  FolderPlus,
  Languages,
  List,
  PlayCircle,
  Sliders,
  Subtitles,
  Trash2,
  Volume2,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import type { AspectMode, DecoderMode, SettingsSectionKey } from '../types/media';
import { ASPECT_MODE_LABELS, DECODER_MODE_LABELS } from '../types/media';
import { ScreenTopBar } from '../components/MediaDialogs';
import { formatFileSize } from '../utils/format';

const SECTIONS: Array<{ key: SettingsSectionKey; title: string; subtitle: string; icon: typeof List }> = [
  { key: 'LIST', title: 'List', subtitle: 'Folders, thumbnails, badges & hidden files', icon: List },
  { key: 'PLAYER', title: 'Player', subtitle: 'Gestures, resume, speed & aspect ratio', icon: PlayCircle },
  { key: 'DECODER', title: 'Decoder', subtitle: 'HW / HW+ / SW acceleration preferences', icon: Cpu },
  { key: 'AUDIO', title: 'Audio', subtitle: 'Background playback & skip silence', icon: Volume2 },
  { key: 'SUBTITLE', title: 'Subtitle', subtitle: 'Live font preview, color & backdrop', icon: Subtitles },
  { key: 'GENERAL', title: 'General', subtitle: 'Version info & app updates', icon: Sliders },
  { key: 'DEVELOPMENT', title: 'Development', subtitle: 'Debug HUD & cache verification', icon: Code },
  { key: 'APP_LANGUAGE', title: 'App Language', subtitle: 'Interface language selection', icon: Languages },
];

export const SettingsHomeScreen: React.FC = () => {
  const { navigate, goBack } = useApp();

  return (
    <div className="h-full flex flex-col">
      <ScreenTopBar title="Settings" subtitle="Configure Encodal Player behavior" onBack={goBack} />
      <div className="flex-1 overflow-y-auto p-4 sm:p-6 pb-24">
        <div className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] divide-y divide-[var(--encodal-outline-variant)]/60 overflow-hidden">
          {SECTIONS.map((sec) => {
            const Icon = sec.icon;
            return (
              <button
                key={sec.key}
                type="button"
                onClick={() => navigate({ name: 'settings_section', section: sec.key })}
                className="w-full flex items-center gap-3.5 px-4 py-3.5 hover:bg-[var(--encodal-surface-elevated)]/60 transition text-left"
              >
                <div className="w-10 h-10 rounded-xl bg-[var(--encodal-primary)]/14 text-[var(--encodal-primary)] flex items-center justify-center shrink-0">
                  <Icon className="w-5 h-5" />
                </div>
                <div className="flex-1 min-w-0">
                  <div className="font-semibold text-base">{sec.title}</div>
                  <div className="text-xs text-[var(--encodal-text-muted)] truncate">{sec.subtitle}</div>
                </div>
                <ChevronRight className="w-4 h-4 text-[var(--encodal-text-muted)] shrink-0" />
              </button>
            );
          })}
        </div>
      </div>
    </div>
  );
};

const SwitchRow: React.FC<{
  title: string;
  subtitle?: string;
  checked: boolean;
  onChange: (next: boolean) => void;
}> = ({ title, subtitle, checked, onChange }) => (
  <button
    type="button"
    onClick={() => onChange(!checked)}
    className="w-full flex items-center justify-between gap-4 py-2.5 text-left"
  >
    <div className="flex-1 min-w-0">
      <div className="text-sm font-medium">{title}</div>
      {subtitle && <div className="text-xs text-[var(--encodal-text-muted)] mt-0.5">{subtitle}</div>}
    </div>
    <input
      type="checkbox"
      checked={checked}
      onChange={() => {}}
      className="w-5 h-5 accent-[var(--encodal-primary)] pointer-events-none shrink-0"
    />
  </button>
);

export const SettingsSectionScreen: React.FC<{ section: SettingsSectionKey }> = ({ section }) => {
  const {
    settings,
    updateSettings,
    importDirectory,
    unlinkFolder,
    updateState,
    checkForUpdates,
    showMessage,
    goBack,
  } = useApp();

  const meta = SECTIONS.find((s) => s.key === section)!;

  return (
    <div className="h-full flex flex-col">
      <ScreenTopBar title={meta.title} subtitle={meta.subtitle} onBack={goBack} />

      <div className="flex-1 overflow-y-auto p-4 sm:p-6 pb-24 space-y-4">
        {section === 'LIST' && (
          <>
            <div className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] p-4 space-y-3">
              <div className="text-sm text-[var(--encodal-text-muted)]">
                Link local device directories to scan and organize videos, audio, and photos inside your Encodal library.
              </div>
              <button
                type="button"
                onClick={() => void importDirectory()}
                className="px-4 py-2 rounded-xl bg-[#0084FF] text-[#090B0E] font-bold text-xs flex items-center gap-2"
              >
                <FolderPlus className="w-4 h-4" />
                Link Folder
              </button>
              {settings.linkedFolderNames.map((name) => (
                <div
                  key={name}
                  className="flex items-center justify-between px-3 py-2 rounded-xl bg-[var(--encodal-bg)] border border-[var(--encodal-outline-variant)]"
                >
                  <span className="text-xs font-medium truncate">{name}</span>
                  <button type="button" onClick={() => unlinkFolder(name)} className="text-rose-500 p-1">
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              ))}
            </div>

            <div className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] p-4 divide-y divide-[var(--encodal-outline-variant)]/50">
              <SwitchRow
                title="Generate & Display Thumbnails"
                checked={settings.fieldShowThumbnails}
                onChange={(v) => updateSettings({ fieldShowThumbnails: v })}
              />
              <SwitchRow
                title="Show Video Duration"
                checked={settings.showLengthOnThumbnail}
                onChange={(v) => updateSettings({ showLengthOnThumbnail: v })}
              />
              <SwitchRow
                title="Show Resolution Tag"
                checked={settings.fieldShowResolution}
                onChange={(v) => updateSettings({ fieldShowResolution: v })}
              />
              <SwitchRow
                title="Show File Size"
                checked={settings.fieldShowSize}
                onChange={(v) => updateSettings({ fieldShowSize: v })}
              />
              <SwitchRow
                title="Show Added Date"
                checked={settings.fieldShowDate}
                onChange={(v) => updateSettings({ fieldShowDate: v })}
              />
              <SwitchRow
                title="Show Format Badge"
                checked={settings.fieldShowFormat}
                onChange={(v) => updateSettings({ fieldShowFormat: v })}
              />
              <SwitchRow
                title="Show Hidden Folders (.dot)"
                checked={settings.showHiddenFiles}
                onChange={(v) => updateSettings({ showHiddenFiles: v })}
              />
            </div>
          </>
        )}

        {section === 'PLAYER' && (
          <div className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] p-4 space-y-3">
            <div className="divide-y divide-[var(--encodal-outline-variant)]/50">
              <SwitchRow
                title="Horizontal Swipe Seek"
                checked={settings.seekGestureEnabled}
                onChange={(v) => updateSettings({ seekGestureEnabled: v })}
              />
              <SwitchRow
                title="Left-Side Brightness Swipe"
                checked={settings.brightnessGestureEnabled}
                onChange={(v) => updateSettings({ brightnessGestureEnabled: v })}
              />
              <SwitchRow
                title="Right-Side Volume Swipe"
                checked={settings.volumeGestureEnabled}
                onChange={(v) => updateSettings({ volumeGestureEnabled: v })}
              />
              <SwitchRow
                title="Resume From Last Position"
                checked={settings.resumePlayback}
                onChange={(v) => updateSettings({ resumePlayback: v })}
              />
              <SwitchRow
                title="Auto-Play Next in Queue"
                checked={settings.autoPlayNext}
                onChange={(v) => updateSettings({ autoPlayNext: v })}
              />
              <SwitchRow
                title="Background Audio Playback"
                checked={settings.backgroundPlayEnabled}
                onChange={(v) => updateSettings({ backgroundPlayEnabled: v })}
              />
            </div>

            <div className="pt-2 space-y-1.5">
              <div className="flex justify-between text-sm font-medium">
                <span>Double-Tap Seek Step</span>
                <span className="font-mono-tabular font-bold">{settings.doubleTapSeekSeconds}s</span>
              </div>
              <input
                type="range"
                min={5}
                max={30}
                step={5}
                value={settings.doubleTapSeekSeconds}
                onChange={(e) => updateSettings({ doubleTapSeekSeconds: parseInt(e.target.value, 10) })}
                className="w-full accent-[var(--encodal-primary)]"
              />
            </div>

            <div className="space-y-2 pt-1">
              <div className="text-xs font-semibold text-[var(--encodal-text-muted)]">Default Aspect Ratio</div>
              <div className="flex flex-wrap gap-2">
                {(['FIT', 'FILL', 'STRETCH', 'RATIO_16_9', 'RATIO_4_3'] as AspectMode[]).map((m) => (
                  <button
                    key={m}
                    type="button"
                    onClick={() => updateSettings({ defaultAspectMode: m })}
                    className={`px-3 py-1.5 rounded-xl text-xs font-semibold border ${
                      settings.defaultAspectMode === m
                        ? 'bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] border-transparent'
                        : 'bg-[var(--encodal-bg)] border-[var(--encodal-outline)]'
                    }`}
                  >
                    {ASPECT_MODE_LABELS[m].toUpperCase()}
                  </button>
                ))}
              </div>
            </div>

            <div className="space-y-2 pt-1">
              <div className="text-xs font-semibold text-[var(--encodal-text-muted)]">Default Playback Speed</div>
              <div className="flex flex-wrap gap-2">
                {[0.75, 1.0, 1.25, 1.5, 2.0].map((spd) => (
                  <button
                    key={spd}
                    type="button"
                    onClick={() => updateSettings({ defaultPlaybackSpeed: spd })}
                    className={`px-3 py-1.5 rounded-xl text-xs font-semibold border ${
                      Math.abs(settings.defaultPlaybackSpeed - spd) < 0.04
                        ? 'bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] border-transparent'
                        : 'bg-[var(--encodal-bg)] border-[var(--encodal-outline)]'
                    }`}
                  >
                    {spd}x
                  </button>
                ))}
              </div>
            </div>
          </div>
        )}

        {section === 'DECODER' && (
          <div className="space-y-3">
            <div className="text-xs font-bold uppercase tracking-wider text-[var(--encodal-text-muted)]">
              Decoder Engine Mode
            </div>
            <div className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] p-2 grid grid-cols-3 gap-2">
              {(['HW', 'HW_PLUS', 'SW'] as DecoderMode[]).map((mode) => {
                const selected = settings.decoderMode === mode;
                return (
                  <button
                    key={mode}
                    type="button"
                    onClick={() => updateSettings({ decoderMode: mode })}
                    className={`py-3 px-2 rounded-xl text-xs font-bold transition ${
                      selected
                        ? 'bg-[#0084FF] text-[#090B0E]'
                        : 'hover:bg-[var(--encodal-surface-elevated)]'
                    }`}
                  >
                    {DECODER_MODE_LABELS[mode]}
                  </button>
                );
              })}
            </div>
            <p className="text-xs text-[var(--encodal-text-muted)]">Takes effect the next time playback starts.</p>
          </div>
        )}

        {section === 'AUDIO' && (
          <div className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] p-4 divide-y divide-[var(--encodal-outline-variant)]/50">
            <SwitchRow
              title="Background Audio Play"
              subtitle="Keep playing audio while navigating across tabs"
              checked={settings.backgroundPlayEnabled}
              onChange={(v) => updateSettings({ backgroundPlayEnabled: v })}
            />
            <SwitchRow
              title="Skip silence"
              subtitle="Trim silent gaps in audio where supported."
              checked={settings.skipSilence}
              onChange={(v) => updateSettings({ skipSilence: v })}
            />
          </div>
        )}

        {section === 'SUBTITLE' && (
          <div className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] p-4 space-y-4">
            <div className="h-28 rounded-2xl bg-[#05070B] flex items-end justify-center p-4">
              <span
                className="px-3 py-1.5 rounded-xl font-medium"
                style={{
                  fontSize: `${settings.subtitleFontSizeSp}px`,
                  color: settings.subtitleTextColor,
                  backgroundColor: `rgba(0,0,0,${settings.subtitleBackdropAlpha})`,
                }}
              >
                Sample Encodal Subtitle Preview
              </span>
            </div>

            <div className="space-y-1">
              <div className="flex justify-between text-sm font-medium">
                <span>Font Size</span>
                <span className="font-mono-tabular">{Math.round(settings.subtitleFontSizeSp)}px</span>
              </div>
              <input
                type="range"
                min={12}
                max={32}
                value={settings.subtitleFontSizeSp}
                onChange={(e) => updateSettings({ subtitleFontSizeSp: parseInt(e.target.value, 10) })}
                className="w-full accent-[var(--encodal-primary)]"
              />
            </div>

            <div className="space-y-1">
              <div className="flex justify-between text-sm font-medium">
                <span>Backdrop Opacity</span>
                <span className="font-mono-tabular">{Math.round(settings.subtitleBackdropAlpha * 100)}%</span>
              </div>
              <input
                type="range"
                min={0}
                max={100}
                value={Math.round(settings.subtitleBackdropAlpha * 100)}
                onChange={(e) => updateSettings({ subtitleBackdropAlpha: parseInt(e.target.value, 10) / 100 })}
                className="w-full accent-[var(--encodal-primary)]"
              />
            </div>

            <div className="space-y-2">
              <div className="text-xs font-semibold text-[var(--encodal-text-muted)]">Text Color</div>
              <div className="flex gap-3">
                {['#FFFFFF', '#FBBF24', '#60A5FA', '#34D399', '#FB7185'].map((color) => {
                  const selected = settings.subtitleTextColor.toUpperCase() === color;
                  return (
                    <button
                      key={color}
                      type="button"
                      onClick={() => updateSettings({ subtitleTextColor: color })}
                      className="w-10 h-10 rounded-full border-2"
                      style={{
                        backgroundColor: color,
                        borderColor: selected ? 'var(--encodal-primary)' : 'var(--encodal-outline)',
                      }}
                    />
                  );
                })}
              </div>
            </div>
          </div>
        )}

        {section === 'GENERAL' && (
          <div className="rounded-3xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] p-6 text-center space-y-3">
            <div className="w-16 h-16 rounded-2xl bg-[var(--encodal-primary)] text-white mx-auto flex items-center justify-center">
              <CloudDownload className="w-8 h-8" />
            </div>
            <h2 className="font-display font-bold text-xl">
              {updateState.status === 'available'
                ? 'Update available'
                : updateState.status === 'up_to_date'
                  ? "You're up to date"
                  : updateState.status === 'checking'
                    ? 'Checking…'
                    : updateState.status === 'error'
                      ? "Couldn't check for updates"
                      : 'App Update'}
            </h2>
            <p className="text-xs text-[var(--encodal-text-muted)]">Installed: Encodal Player Web v1.0.1</p>

            {updateState.status === 'error' && (
              <p className="text-xs text-rose-500">{updateState.message}</p>
            )}

            {updateState.status === 'available' && (
              <div className="space-y-2 pt-1">
                <div className="text-sm font-semibold text-[var(--encodal-primary)]">
                  {updateState.releaseTitle}
                  {updateState.sizeBytes > 0 ? ` • ${formatFileSize(updateState.sizeBytes)}` : ''}
                </div>
                {updateState.releaseNotes && (
                  <p className="text-xs text-[var(--encodal-text-muted)] text-left whitespace-pre-line bg-[var(--encodal-bg)] p-3 rounded-xl">
                    {updateState.releaseNotes}
                  </p>
                )}
              </div>
            )}

            <button
              type="button"
              disabled={updateState.status === 'checking'}
              onClick={() => void checkForUpdates()}
              className="w-full py-2.5 rounded-xl bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] font-bold text-sm disabled:opacity-50"
            >
              {updateState.status === 'checking' ? 'Checking...' : 'Check for Updates'}
            </button>
          </div>
        )}

        {section === 'DEVELOPMENT' && (
          <div className="space-y-4">
            <div className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] p-4 space-y-3">
              <SwitchRow
                title="Show Verbose Player Telemetry Overlay"
                checked={settings.telemetryOverlay}
                onChange={(v) => updateSettings({ telemetryOverlay: v })}
              />
              <button
                type="button"
                onClick={() => showMessage('IndexedDB & playback metadata cache verified')}
                className="px-4 py-2 rounded-xl border border-[var(--encodal-outline)] text-xs font-bold"
              >
                Verify Local Cache Integrity
              </button>
            </div>

            <div className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] p-4 space-y-2 text-sm">
              <h3 className="font-display font-bold text-base mb-1">Playback Engine</h3>
              {[
                ['Active Engine', 'HTML5 Media + hls.js + WebAudio EQ'],
                ['Decoder Mode', DECODER_MODE_LABELS[settings.decoderMode]],
                ['Platform', navigator.platform || 'Web Browser'],
                ['Build', 'v1.0.1 (Web)'],
              ].map(([k, v]) => (
                <div key={k} className="flex justify-between gap-2 py-1 border-b border-[var(--encodal-outline-variant)]/40 last:border-0">
                  <span className="text-[var(--encodal-text-muted)]">{k}</span>
                  <span className="font-semibold">{v}</span>
                </div>
              ))}
            </div>
          </div>
        )}

        {section === 'APP_LANGUAGE' && (
          <div className="space-y-3">
            <div className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)] divide-y divide-[var(--encodal-outline-variant)]/60 overflow-hidden">
              {[
                ['en', 'English'],
                ['es', 'Spanish'],
                ['fr', 'French'],
                ['de', 'German'],
                ['ja', 'Japanese'],
                ['ko', 'Korean'],
                ['hi', 'Hindi'],
                ['ar', 'Arabic'],
              ].map(([tag, name]) => (
                <button
                  key={tag}
                  type="button"
                  onClick={() => updateSettings({ appLanguage: tag })}
                  className="w-full flex items-center justify-between px-5 py-4 text-left hover:bg-[var(--encodal-surface-elevated)]/50"
                >
                  <span className="font-medium text-sm sm:text-base">{name}</span>
                  {settings.appLanguage === tag && <Check className="w-5 h-5 text-[var(--encodal-primary)]" />}
                </button>
              ))}
            </div>
            <p className="text-xs text-[var(--encodal-text-muted)] px-1">
              Text is currently provided in English; other languages apply as translations are added.
            </p>
          </div>
        )}
      </div>
    </div>
  );
};
