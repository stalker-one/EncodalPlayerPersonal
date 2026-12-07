import React, { useRef } from 'react';
import { Check, FileText, Moon, Play, Sliders, Trash2, Upload, X } from 'lucide-react';
import type { DecoderMode, EqualizerState, MediaEntry } from '../types/media';
import { DECODER_MODE_LABELS } from '../types/media';
import { formatDuration, formatFileSize, getFormatBadge, getResolutionLabel } from '../utils/format';

export const SpeedBottomSheet: React.FC<{
  open: boolean;
  speed: number;
  onChange: (speed: number) => void;
  onClose: () => void;
}> = ({ open, speed, onChange, onClose }) => {
  if (!open) return null;
  const presets = [0.5, 0.75, 1.0, 1.25, 1.5, 2.0, 3.0];

  return (
    <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-xs flex items-end sm:items-center justify-center p-0 sm:p-4" onClick={onClose}>
      <div
        className="w-full max-w-md rounded-t-3xl sm:rounded-3xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-5 space-y-4 shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between">
          <h3 className="font-display font-bold text-lg">Playback Speed ({speed.toFixed(2)}x)</h3>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg hover:bg-[var(--encodal-surface-elevated)]">
            <X className="w-5 h-5" />
          </button>
        </div>

        <input
          type="range"
          min={0.25}
          max={4}
          step={0.05}
          value={speed}
          onChange={(e) => onChange(parseFloat(e.target.value))}
          className="w-full accent-[var(--encodal-primary)]"
        />

        <div className="flex flex-wrap gap-2">
          {presets.map((p) => (
            <button
              key={p}
              type="button"
              onClick={() => onChange(p)}
              className={`px-3 py-1.5 rounded-xl text-xs font-bold border ${
                Math.abs(speed - p) < 0.03
                  ? 'bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] border-transparent'
                  : 'bg-[var(--encodal-bg)] border-[var(--encodal-outline)]'
              }`}
            >
              {p}x
            </button>
          ))}
        </div>
      </div>
    </div>
  );
};

export const EqualizerBottomSheet: React.FC<{
  open: boolean;
  eqState: EqualizerState;
  onToggleEnabled: (enabled: boolean) => void;
  onBandChange: (bandIndex: number, levelMb: number) => void;
  onSelectPreset: (idx: number) => void;
  onClose: () => void;
}> = ({ open, eqState, onToggleEnabled, onBandChange, onSelectPreset, onClose }) => {
  if (!open) return null;

  return (
    <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-xs flex items-end sm:items-center justify-center p-0 sm:p-4" onClick={onClose}>
      <div
        className="w-full max-w-lg rounded-t-3xl sm:rounded-3xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-5 space-y-4 shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <Sliders className="w-5 h-5 text-[var(--encodal-primary)]" />
            <h3 className="font-display font-bold text-lg">5-Band Equalizer</h3>
          </div>
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => onToggleEnabled(!eqState.isEnabled)}
              className={`px-3 py-1 rounded-xl text-xs font-bold ${
                eqState.isEnabled
                  ? 'bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)]'
                  : 'bg-[var(--encodal-surface-elevated)] text-[var(--encodal-text-muted)]'
              }`}
            >
              {eqState.isEnabled ? 'ON' : 'OFF'}
            </button>
            <button type="button" onClick={onClose} className="p-1.5 rounded-lg hover:bg-[var(--encodal-surface-elevated)]">
              <X className="w-5 h-5" />
            </button>
          </div>
        </div>

        {/* Presets */}
        <div className="flex gap-2 overflow-x-auto pb-1">
          {eqState.presets.map((name, idx) => (
            <button
              key={name}
              type="button"
              onClick={() => onSelectPreset(idx)}
              className={`px-3 py-1.5 rounded-xl text-xs font-semibold shrink-0 border ${
                eqState.isEnabled && eqState.activePresetIndex === idx
                  ? 'bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] border-transparent'
                  : 'bg-[var(--encodal-bg)] border-[var(--encodal-outline)]'
              }`}
            >
              {name}
            </button>
          ))}
        </div>

        {/* Bands */}
        <div className="space-y-3">
          {eqState.bands.map((band) => {
            const freqLabel = band.centerFreqHz >= 1000 ? `${(band.centerFreqHz / 1000).toFixed(1)}kHz` : `${band.centerFreqHz}Hz`;
            const db = (band.levelMb / 100).toFixed(1);
            return (
              <div key={band.bandIndex} className="flex items-center gap-3">
                <span className="w-14 text-xs font-mono-tabular font-semibold text-[var(--encodal-text-muted)]">
                  {freqLabel}
                </span>
                <input
                  type="range"
                  min={eqState.minLevelMb}
                  max={eqState.maxLevelMb}
                  step={50}
                  value={band.levelMb}
                  disabled={!eqState.isEnabled}
                  onChange={(e) => onBandChange(band.bandIndex, parseInt(e.target.value, 10))}
                  className="flex-1 accent-[var(--encodal-primary)] disabled:opacity-40"
                />
                <span className="w-14 text-right text-xs font-mono-tabular font-semibold">
                  {band.levelMb > 0 ? `+${db}` : db} dB
                </span>
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
};

export const SubtitlesBottomSheet: React.FC<{
  open: boolean;
  entry: MediaEntry;
  fontSize: number;
  onFontSizeChange: (px: number) => void;
  onLoadFile: (file: File) => void;
  onClear: () => void;
  onClose: () => void;
}> = ({ open, entry, fontSize, onFontSizeChange, onLoadFile, onClear, onClose }) => {
  const inputRef = useRef<HTMLInputElement | null>(null);
  if (!open) return null;

  return (
    <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-xs flex items-end sm:items-center justify-center p-0 sm:p-4" onClick={onClose}>
      <div
        className="w-full max-w-md rounded-t-3xl sm:rounded-3xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-5 space-y-4 shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        <input
          ref={inputRef}
          type="file"
          accept=".srt,.vtt,text/vtt,application/x-subrip"
          className="hidden"
          onChange={(e) => {
            const f = e.target.files?.[0];
            if (f) onLoadFile(f);
            e.target.value = '';
          }}
        />
        <div className="flex items-center justify-between">
          <h3 className="font-display font-bold text-lg">Subtitles & Captions</h3>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg hover:bg-[var(--encodal-surface-elevated)]">
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="rounded-2xl bg-[var(--encodal-bg)] border border-[var(--encodal-outline-variant)] p-3.5 flex items-center justify-between">
          <div className="flex items-center gap-2.5 min-w-0">
            <FileText className="w-4 h-4 text-[var(--encodal-primary)] shrink-0" />
            <div className="min-w-0">
              <div className="text-sm font-semibold truncate">
                {entry.subtitleLabel || 'No external track loaded'}
              </div>
              <div className="text-xs text-[var(--encodal-text-muted)]">
                {entry.subtitleCues ? `${entry.subtitleCues.length} cues active` : 'Load .SRT or .VTT file'}
              </div>
            </div>
          </div>
          {entry.subtitleLabel && (
            <button type="button" onClick={onClear} className="text-xs font-bold text-rose-500 px-2 py-1">
              Turn Off
            </button>
          )}
        </div>

        <button
          type="button"
          onClick={() => inputRef.current?.click()}
          className="w-full py-2.5 rounded-xl bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] font-bold text-sm flex items-center justify-center gap-2"
        >
          <Upload className="w-4 h-4" />
          Import .SRT / .VTT Subtitle File
        </button>

        <div className="space-y-1.5 pt-1">
          <div className="flex justify-between text-xs font-semibold">
            <span>Caption Text Size</span>
            <span className="font-mono-tabular">{Math.round(fontSize)} px</span>
          </div>
          <input
            type="range"
            min={12}
            max={34}
            value={fontSize}
            onChange={(e) => onFontSizeChange(parseInt(e.target.value, 10))}
            className="w-full accent-[var(--encodal-primary)]"
          />
        </div>
      </div>
    </div>
  );
};

export const SleepTimerBottomSheet: React.FC<{
  open: boolean;
  activeMinutes: number | null;
  secondsLeft: number;
  atEnd: boolean;
  onSelect: (minutes: number | null, atEnd?: boolean) => void;
  onClose: () => void;
}> = ({ open, activeMinutes, secondsLeft, atEnd, onSelect, onClose }) => {
  if (!open) return null;
  const options = [10, 15, 30, 45, 60];

  return (
    <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-xs flex items-end sm:items-center justify-center p-0 sm:p-4" onClick={onClose}>
      <div
        className="w-full max-w-sm rounded-t-3xl sm:rounded-3xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-5 space-y-3 shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <Moon className="w-5 h-5 text-[var(--encodal-primary)]" />
            <h3 className="font-display font-bold text-lg">Sleep Timer</h3>
          </div>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg hover:bg-[var(--encodal-surface-elevated)]">
            <X className="w-5 h-5" />
          </button>
        </div>

        {secondsLeft > 0 && (
          <div className="text-xs font-mono-tabular text-[var(--encodal-primary)] font-bold">
            Active countdown: {Math.floor(secondsLeft / 60)}m {secondsLeft % 60}s remaining
          </div>
        )}

        <div className="space-y-1.5">
          <button
            type="button"
            onClick={() => {
              onSelect(null, false);
              onClose();
            }}
            className="w-full flex items-center justify-between px-3.5 py-2.5 rounded-xl bg-[var(--encodal-bg)] border border-[var(--encodal-outline-variant)] text-sm font-medium"
          >
            <span>Off</span>
            {activeMinutes === null && !atEnd && <Check className="w-4 h-4 text-[var(--encodal-primary)]" />}
          </button>

          {options.map((mins) => (
            <button
              key={mins}
              type="button"
              onClick={() => {
                onSelect(mins, false);
                onClose();
              }}
              className="w-full flex items-center justify-between px-3.5 py-2.5 rounded-xl bg-[var(--encodal-bg)] border border-[var(--encodal-outline-variant)] text-sm font-medium"
            >
              <span>{mins} minutes</span>
              {activeMinutes === mins && <Check className="w-4 h-4 text-[var(--encodal-primary)]" />}
            </button>
          ))}

          <button
            type="button"
            onClick={() => {
              onSelect(null, true);
              onClose();
            }}
            className="w-full flex items-center justify-between px-3.5 py-2.5 rounded-xl bg-[var(--encodal-bg)] border border-[var(--encodal-outline-variant)] text-sm font-medium"
          >
            <span>End of current media</span>
            {atEnd && <Check className="w-4 h-4 text-[var(--encodal-primary)]" />}
          </button>
        </div>
      </div>
    </div>
  );
};

export const QueueBottomSheet: React.FC<{
  open: boolean;
  queue: MediaEntry[];
  currentIndex: number;
  onJump: (index: number) => void;
  onRemove: (index: number) => void;
  onClose: () => void;
}> = ({ open, queue, currentIndex, onJump, onRemove, onClose }) => {
  if (!open) return null;

  return (
    <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-xs flex items-end sm:items-center justify-center p-0 sm:p-4" onClick={onClose}>
      <div
        className="w-full max-w-md max-h-[80vh] flex flex-col rounded-t-3xl sm:rounded-3xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-5 space-y-3 shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between">
          <h3 className="font-display font-bold text-lg">Playing Queue ({queue.length})</h3>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg hover:bg-[var(--encodal-surface-elevated)]">
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="flex-1 overflow-y-auto space-y-1.5">
          {queue.map((item, idx) => {
            const active = idx === currentIndex;
            return (
              <div
                key={`${item.id}_${idx}`}
                className={`flex items-center gap-2.5 p-2.5 rounded-xl border ${
                  active
                    ? 'bg-[var(--encodal-primary)]/15 border-[var(--encodal-primary)]'
                    : 'bg-[var(--encodal-bg)] border-[var(--encodal-outline-variant)]'
                }`}
              >
                <button
                  type="button"
                  onClick={() => {
                    onJump(idx);
                    onClose();
                  }}
                  className="flex-1 flex items-center gap-2.5 min-w-0 text-left"
                >
                  {active ? (
                    <Play className="w-4 h-4 text-[var(--encodal-primary)] fill-current shrink-0" />
                  ) : (
                    <span className="text-xs font-mono-tabular text-[var(--encodal-text-muted)] w-4 text-center">
                      {idx + 1}
                    </span>
                  )}
                  <div className="min-w-0">
                    <div className="text-sm font-semibold truncate">{item.title}</div>
                    <div className="text-xs text-[var(--encodal-text-muted)]">
                      {item.durationMs > 0 ? formatDuration(item.durationMs) : getFormatBadge(item)}
                    </div>
                  </div>
                </button>
                {!active && (
                  <button
                    type="button"
                    onClick={() => onRemove(idx)}
                    className="p-1.5 rounded-lg text-[var(--encodal-text-muted)] hover:text-rose-500"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                )}
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
};

export const VideoSpecsBottomSheet: React.FC<{
  open: boolean;
  entry: MediaEntry;
  decoderMode: DecoderMode;
  onClose: () => void;
}> = ({ open, entry, decoderMode, onClose }) => {
  if (!open) return null;
  const res = getResolutionLabel(entry.width, entry.height);

  return (
    <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-xs flex items-end sm:items-center justify-center p-0 sm:p-4" onClick={onClose}>
      <div
        className="w-full max-w-md rounded-t-3xl sm:rounded-3xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-5 space-y-3 shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between">
          <h3 className="font-display font-bold text-lg">Media & Decoder Specs</h3>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg hover:bg-[var(--encodal-surface-elevated)]">
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="space-y-2 text-sm">
          {[
            ['Title', entry.title],
            ['Format', getFormatBadge(entry)],
            ['Resolution', res ? `${entry.width} × ${entry.height} (${res})` : 'Auto'],
            ['Decoder Engine', DECODER_MODE_LABELS[decoderMode]],
            ['Duration', entry.durationMs > 0 ? formatDuration(entry.durationMs) : 'Live / Stream'],
            ['Size', entry.fileSizeBytes > 0 ? formatFileSize(entry.fileSizeBytes) : 'Network'],
          ].map(([k, v]) => (
            <div key={k} className="flex justify-between gap-3 border-b border-[var(--encodal-outline-variant)]/50 pb-1.5">
              <span className="text-[var(--encodal-text-muted)]">{k}</span>
              <span className="font-semibold text-right">{v}</span>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
