import React from 'react';
import { Check, Moon, Monitor, Sun } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { FONT_CHOICES } from '../context/ThemeProvider';
import type { ThemeMode } from '../types/media';
import { ScreenTopBar } from '../components/MediaDialogs';

const SOLID_ACCENTS = [
  '#FB6350', '#FF9950', '#FFC431', '#A0654C', '#CFD818', '#A0DA4F',
  '#4FCE60', '#1BC48C', '#4DB0E5', '#5489E0', '#5368E8', '#9966EC',
  '#D955E5', '#FF4D8D', '#E84393',
];

const ART_THEMES: Array<{ name: string; accent: string; mode: ThemeMode; top: string; bottom: string }> = [
  { name: 'Aurora', accent: '#2DD4BF', mode: 'LIGHT', top: '#B8F3E6', bottom: '#8EC5FC' },
  { name: 'Sunset', accent: '#FF7A59', mode: 'LIGHT', top: '#FFD6A5', bottom: '#FF9AA2' },
  { name: 'Ocean', accent: '#38BDF8', mode: 'LIGHT', top: '#BDE6FF', bottom: '#5BC0EB' },
  { name: 'Forest', accent: '#4ADE80', mode: 'LIGHT', top: '#D4F5C4', bottom: '#8FD694' },
  { name: 'Violet', accent: '#A78BFA', mode: 'LIGHT', top: '#E4D9FF', bottom: '#B9A4F7' },
];

export const ThemeScreen: React.FC = () => {
  const { settings, setThemeChoice, updateSettings, goBack } = useApp();
  const usingMode = settings.themeMode;
  const usingAccent = settings.accentColor;

  const lightSwatches = [...SOLID_ACCENTS, '#8A94A6'];
  const darkSwatches = SOLID_ACCENTS;

  const sliderPx = Math.min(24, Math.max(10, Math.round((settings.fontScale || 1) * 14)));

  return (
    <div className="h-full flex flex-col">
      <ScreenTopBar
        title="App Theme"
        subtitle="Modes, Classic Swatches & Gradient Art Themes"
        onBack={goBack}
      />

      <div className="flex-1 overflow-y-auto p-4 sm:p-6 pb-24 space-y-6">
        {/* Display Mode */}
        <section className="space-y-3">
          <h2 className="font-display font-bold text-lg">Display Mode</h2>
          <div className="grid grid-cols-3 gap-2.5">
            {(
              [
                ['ADAPTIVE', 'Adaptive', 'Follows system light/dark', Monitor],
                ['LIGHT', 'Light Theme', 'Crisp #F4F7FC surface', Sun],
                ['DARK', 'Dark Theme', 'Obsidian #090B0E studio', Moon],
              ] as Array<[ThemeMode, string, string, typeof Monitor]>
            ).map(([mode, label, subtitle, Icon]) => {
              const selected = usingMode === mode && !usingAccent;
              return (
                <button
                  key={mode}
                  type="button"
                  onClick={() => setThemeChoice(mode, '')}
                  className={`rounded-2xl p-3.5 text-left border transition space-y-2 ${
                    selected
                      ? 'bg-[var(--encodal-primary)]/15 border-[var(--encodal-primary)]'
                      : 'bg-[var(--encodal-surface)] border-[var(--encodal-outline-variant)]'
                  }`}
                >
                  <Icon className="w-6 h-6 text-[var(--encodal-primary)]" />
                  <div className="font-semibold text-sm">{label}</div>
                  <div className="text-[11px] text-[var(--encodal-text-muted)] leading-snug">{subtitle}</div>
                </button>
              );
            })}
          </div>
        </section>

        {/* Text Size */}
        <section className="space-y-2.5">
          <h2 className="font-display font-bold text-lg">Text Size</h2>
          <div className="flex gap-2 overflow-x-auto pb-1">
            {[
              ['Small', 0.85],
              ['Compact', 0.92],
              ['Normal', 1.0],
              ['Large', 1.12],
              ['Extra large', 1.25],
            ].map(([label, val]) => {
              const selected = Math.abs(settings.fontScale - Number(val)) < 0.02;
              return (
                <button
                  key={String(label)}
                  type="button"
                  onClick={() => updateSettings({ fontScale: Number(val) })}
                  className={`px-3 py-1.5 rounded-xl text-xs font-semibold shrink-0 border ${
                    selected
                      ? 'bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] border-transparent'
                      : 'bg-[var(--encodal-surface)] border-[var(--encodal-outline)]'
                  }`}
                >
                  {label}
                </button>
              );
            })}
          </div>
          <div className="text-xs text-[var(--encodal-text-muted)]">Custom size: {sliderPx} px</div>
          <input
            type="range"
            min={10}
            max={24}
            value={sliderPx}
            onChange={(e) => updateSettings({ fontScale: parseInt(e.target.value, 10) / 14 })}
            className="w-full accent-[var(--encodal-primary)]"
          />
        </section>

        {/* Interface Size */}
        <section className="space-y-2.5">
          <h2 className="font-display font-bold text-lg">Interface Size (lists & buttons)</h2>
          <div className="flex gap-2 overflow-x-auto pb-1">
            {[
              ['Tiny', 0.75],
              ['Compact', 0.85],
              ['Snug', 0.92],
              ['Normal', 1.0],
              ['Large', 1.1],
            ].map(([label, val]) => {
              const selected = Math.abs(settings.uiScale - Number(val)) < 0.02;
              return (
                <button
                  key={String(label)}
                  type="button"
                  onClick={() => updateSettings({ uiScale: Number(val) })}
                  className={`px-3 py-1.5 rounded-xl text-xs font-semibold shrink-0 border ${
                    selected
                      ? 'bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] border-transparent'
                      : 'bg-[var(--encodal-surface)] border-[var(--encodal-outline)]'
                  }`}
                >
                  {label}
                </button>
              );
            })}
          </div>
          <div className="text-xs text-[var(--encodal-text-muted)]">
            Custom: {Math.round(settings.uiScale * 100)}%
          </div>
          <input
            type="range"
            min={70}
            max={115}
            value={Math.round(settings.uiScale * 100)}
            onChange={(e) => updateSettings({ uiScale: parseInt(e.target.value, 10) / 100 })}
            className="w-full accent-[var(--encodal-primary)]"
          />
        </section>

        {/* Font Style */}
        <section className="space-y-2.5">
          <h2 className="font-display font-bold text-lg">Font Style</h2>
          <div className="grid grid-cols-3 gap-2.5">
            {FONT_CHOICES.map((choice) => {
              const chosen = settings.fontFamilyKey === choice.key;
              return (
                <button
                  key={choice.key}
                  type="button"
                  onClick={() => updateSettings({ fontFamilyKey: choice.key })}
                  className={`rounded-2xl py-3.5 px-2 border flex flex-col items-center gap-1 transition ${
                    chosen
                      ? 'bg-[var(--encodal-primary)]/15 border-[var(--encodal-primary)]'
                      : 'bg-[var(--encodal-surface)] border-[var(--encodal-outline-variant)]'
                  }`}
                >
                  <span className="text-2xl" style={{ fontFamily: choice.cssFamily }}>
                    Aa
                  </span>
                  <span className="text-xs font-medium">{choice.label}</span>
                </button>
              );
            })}
          </div>
        </section>

        {/* Classic Light Swatches */}
        <section className="space-y-2.5">
          <h2 className="font-display font-bold text-lg">Classic Light Swatches</h2>
          <div className="grid grid-cols-8 gap-2">
            {lightSwatches.map((hex) => {
              const selected = usingMode === 'LIGHT' && usingAccent.toUpperCase() === hex.toUpperCase();
              return (
                <button
                  key={`light_${hex}`}
                  type="button"
                  onClick={() => setThemeChoice('LIGHT', hex)}
                  className="aspect-square rounded-2xl border border-black/15 relative flex items-center justify-center overflow-hidden"
                  style={{
                    background: `linear-gradient(135deg, ${hex} 50%, #F1F3F8 50%)`,
                  }}
                >
                  {selected && (
                    <span className="w-6 h-6 rounded-full bg-white/95 flex items-center justify-center shadow">
                      <Check className="w-3.5 h-3.5 text-[#1B2A4A]" />
                    </span>
                  )}
                </button>
              );
            })}
          </div>
        </section>

        {/* Classic Dark Swatches */}
        <section className="space-y-2.5">
          <h2 className="font-display font-bold text-lg">Classic Dark Swatches</h2>
          <div className="grid grid-cols-8 gap-2">
            {darkSwatches.map((hex) => {
              const selected = usingMode === 'DARK' && usingAccent.toUpperCase() === hex.toUpperCase();
              return (
                <button
                  key={`dark_${hex}`}
                  type="button"
                  onClick={() => setThemeChoice('DARK', hex)}
                  className="aspect-square rounded-2xl border border-white/15 relative flex items-center justify-center overflow-hidden"
                  style={{
                    background: `linear-gradient(135deg, ${hex} 50%, #2C2F3B 50%)`,
                  }}
                >
                  {selected && (
                    <span className="w-6 h-6 rounded-full bg-white/95 flex items-center justify-center shadow">
                      <Check className="w-3.5 h-3.5 text-[#1B2A4A]" />
                    </span>
                  )}
                </button>
              );
            })}
          </div>
        </section>

        {/* Other Themes (Art Gradients) */}
        <section className="space-y-2.5">
          <h2 className="font-display font-bold text-lg">Other Themes (Art Gradients)</h2>
          <div className="grid grid-cols-2 gap-3">
            {ART_THEMES.map((theme) => {
              const selected = usingAccent.toUpperCase() === theme.accent.toUpperCase() && usingMode === theme.mode;
              return (
                <button
                  key={theme.name}
                  type="button"
                  onClick={() => setThemeChoice(theme.mode, theme.accent)}
                  className="h-22 rounded-3xl px-5 flex flex-col justify-center text-left transition"
                  style={{
                    background: `linear-gradient(135deg, ${theme.top}, ${theme.bottom})`,
                    border: selected ? `3px solid ${theme.accent}` : '1px solid rgba(0,0,0,0.08)',
                  }}
                >
                  <div className="font-display font-bold text-lg text-[#1B2A4A]">{theme.name}</div>
                  <div className="text-xs font-mono-tabular text-[#1B2A4A]/75">{theme.accent}</div>
                </button>
              );
            })}
          </div>
        </section>
      </div>
    </div>
  );
};
