import React, { useEffect } from 'react';
import type { PlayerSettings } from '../types/media';

export const FONT_CHOICES: Array<{ key: string; label: string; cssFamily: string }> = [
  { key: 'default', label: 'Jakarta', cssFamily: '"Plus Jakarta Sans", system-ui, -apple-system, sans-serif' },
  { key: 'grotesk', label: 'Grotesk', cssFamily: '"Space Grotesk", system-ui, sans-serif' },
  { key: 'sans', label: 'Sans', cssFamily: 'system-ui, -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif' },
  { key: 'serif', label: 'Serif', cssFamily: 'Georgia, Cambria, "Times New Roman", serif' },
  { key: 'mono', label: 'Mono', cssFamily: '"JetBrains Mono", ui-monospace, SFMono-Regular, monospace' },
  { key: 'cursive', label: 'Cursive', cssFamily: '"Brush Script MT", "Segoe Script", cursive' },
];

function hexToRgb(hex: string): [number, number, number] | null {
  const clean = hex.replace('#', '').trim();
  if (clean.length !== 6) return null;
  const n = parseInt(clean, 16);
  if (Number.isNaN(n)) return null;
  return [(n >> 16) & 255, (n >> 8) & 255, n & 255];
}

function mixHex(a: string, b: string, weightB: number): string {
  const ra = hexToRgb(a);
  const rb = hexToRgb(b);
  if (!ra || !rb) return a;
  const r = Math.round(ra[0] * (1 - weightB) + rb[0] * weightB);
  const g = Math.round(ra[1] * (1 - weightB) + rb[1] * weightB);
  const bl = Math.round(ra[2] * (1 - weightB) + rb[2] * weightB);
  return `#${[r, g, bl].map((v) => v.toString(16).padStart(2, '0')).join('')}`;
}

export const ThemeApplicator: React.FC<{ settings: PlayerSettings }> = ({ settings }) => {
  useEffect(() => {
    const root = document.documentElement;
    const mediaQuery = window.matchMedia('(prefers-color-scheme: dark)');

    const applyTheme = () => {
      const isDark =
        settings.themeMode === 'DARK'
          ? true
          : settings.themeMode === 'LIGHT'
            ? false
            : mediaQuery.matches;

      root.classList.toggle('dark', isDark);

      const defaultPrimary = isDark ? '#0084FF' : '#0051FF';
      const accent = settings.accentColor && hexToRgb(settings.accentColor) ? settings.accentColor : defaultPrimary;

      root.style.setProperty('--encodal-primary', accent);
      if (isDark) {
        root.style.setProperty('--encodal-on-primary', '#090B0E');
        root.style.setProperty('--encodal-primary-container', mixHex('#101318', accent, 0.28));
        root.style.setProperty('--encodal-on-primary-container', accent);
      } else {
        root.style.setProperty('--encodal-on-primary', '#FFFFFF');
        root.style.setProperty('--encodal-primary-container', mixHex('#FFFFFF', accent, 0.18));
        root.style.setProperty('--encodal-on-primary-container', mixHex(accent, '#000000', 0.45));
      }

      const fontEntry = FONT_CHOICES.find((f) => f.key === settings.fontFamilyKey) ?? FONT_CHOICES[0];
      root.style.setProperty('--encodal-font-family', fontEntry.cssFamily);
      if (settings.fontFamilyKey !== 'default') {
        root.style.setProperty('--encodal-display-font', fontEntry.cssFamily);
      } else {
        root.style.setProperty('--encodal-display-font', '"Space Grotesk", "Plus Jakarta Sans", system-ui, sans-serif');
      }

      // Apply font scale cleanly on root font-size (16px baseline)
      const clampedScale = Math.min(1.35, Math.max(0.75, settings.fontScale || 1));
      root.style.fontSize = `${(16 * clampedScale).toFixed(2)}px`;
    };

    applyTheme();
    mediaQuery.addEventListener('change', applyTheme);
    return () => mediaQuery.removeEventListener('change', applyTheme);
  }, [settings.themeMode, settings.accentColor, settings.fontFamilyKey, settings.fontScale, settings.uiScale]);

  return null;
};
