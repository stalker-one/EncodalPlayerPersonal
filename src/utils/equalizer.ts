import type { EqBandState, EqualizerState } from '../types/media';

const CENTER_FREQUENCIES = [60, 230, 910, 3600, 14000];

export const EQ_PRESETS: Record<string, number[]> = {
  Normal: [0, 0, 0, 0, 0],
  Classical: [500, 300, -200, 400, 400],
  Dance: [600, 0, 200, 400, 100],
  Flat: [0, 0, 0, 0, 0],
  Folk: [300, 0, 0, 200, -100],
  'Heavy Metal': [400, 100, 900, 300, 0],
  'Hip Hop': [500, 300, 0, 100, 300],
  Jazz: [400, 200, -200, 200, 500],
  Pop: [-100, 200, 500, 100, -200],
  Rock: [500, 300, -100, 300, 500],
};

export const PRESET_NAMES = Object.keys(EQ_PRESETS);

export function createInitialEqualizerState(): EqualizerState {
  return {
    isSupported: true,
    isEnabled: false,
    minLevelMb: -1500,
    maxLevelMb: 1500,
    bands: CENTER_FREQUENCIES.map((freq, idx) => ({
      bandIndex: idx,
      centerFreqHz: freq,
      levelMb: 0,
    })),
    presets: PRESET_NAMES,
    activePresetIndex: 0,
  };
}

export class WebAudioEqualizer {
  private ctx: AudioContext | null = null;
  private source: MediaElementAudioSourceNode | null = null;
  private filters: BiquadFilterNode[] = [];
  private attachedElement: HTMLMediaElement | null = null;
  private enabled = false;
  private levelsMb = [0, 0, 0, 0, 0];

  attach(element: HTMLMediaElement | null): boolean {
    if (!element) return false;
    if (this.attachedElement === element && this.ctx) return true;
    try {
      const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
      if (!AudioCtx) return false;
      if (!this.ctx) {
        this.ctx = new AudioCtx();
      }
      if (this.ctx.state === 'suspended') {
        this.ctx.resume().catch(() => {});
      }
      this.source = this.ctx.createMediaElementSource(element);
      this.filters = CENTER_FREQUENCIES.map((freq, i) => {
        const filter = this.ctx!.createBiquadFilter();
        filter.type = i === 0 ? 'lowshelf' : i === CENTER_FREQUENCIES.length - 1 ? 'highshelf' : 'peaking';
        filter.frequency.value = freq;
        filter.Q.value = 1.0;
        filter.gain.value = this.enabled ? this.levelsMb[i] / 100 : 0;
        return filter;
      });
      let prev: AudioNode = this.source;
      for (const f of this.filters) {
        prev.connect(f);
        prev = f;
      }
      prev.connect(this.ctx.destination);
      this.attachedElement = element;
      return true;
    } catch {
      return false;
    }
  }

  resumeContext() {
    if (this.ctx && this.ctx.state === 'suspended') {
      this.ctx.resume().catch(() => {});
    }
  }

  applyState(enabled: boolean, bands: EqBandState[]) {
    this.enabled = enabled;
    bands.forEach((b, i) => {
      this.levelsMb[i] = b.levelMb;
      if (this.filters[i]) {
        this.filters[i].gain.value = enabled ? b.levelMb / 100 : 0;
      }
    });
  }
}
