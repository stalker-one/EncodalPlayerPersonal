import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import Hls from 'hls.js';
import {
  ArrowLeft,
  FastForward,
  Headphones,
  Info,
  ListVideo,
  Lock,
  Maximize,
  Minimize,
  Moon,
  Pause,
  PictureInPicture2,
  Play,
  Repeat,
  Rewind,
  RotateCw,
  SkipBack,
  SkipForward,
  Sliders,
  Subtitles,
  Sun,
  Unlock,
  Volume2,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import type { AspectMode, DecoderMode } from '../types/media';
import { ASPECT_MODE_LABELS } from '../types/media';
import { formatDuration, formatSignedDelta } from '../utils/format';
import { getActiveCueTexts } from '../utils/subtitles';
import {
  EqualizerBottomSheet,
  QueueBottomSheet,
  SleepTimerBottomSheet,
  SpeedBottomSheet,
  SubtitlesBottomSheet,
  VideoSpecsBottomSheet,
} from '../components/PlayerSheets';

const ASPECT_CYCLE: AspectMode[] = ['FIT', 'FILL', 'STRETCH', 'RATIO_16_9', 'RATIO_4_3'];

export const PlayerScreen: React.FC = () => {
  const {
    activeMedia,
    activeMediaUrl,
    queue,
    currentIndex,
    playbackSpeed,
    setPlaybackSpeed,
    repeatMode,
    cycleRepeatMode,
    abLoopStartMs,
    abLoopEndMs,
    setAbLoopPoint,
    equalizerState,
    setEqEnabled,
    setEqBandLevel,
    applyEqPreset,
    attachEqToElement,
    sleepTimerMinutes,
    sleepTimerSecondsLeft,
    sleepAtEndOfMedia,
    setSleepTimer,
    settings,
    updateSettings,
    updatePlaybackProgress,
    attachSubtitleFile,
    clearSubtitle,
    playMedia,
    playNext,
    playPrevious,
    jumpToQueueIndex,
    removeFromQueue,
    setPopupEntry,
    goBack,
    showMessage,
  } = useApp();

  const containerRef = useRef<HTMLDivElement | null>(null);
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const hlsRef = useRef<Hls | null>(null);
  const hideTimerRef = useRef<number | null>(null);

  const [playing, setPlaying] = useState(true);
  const [posMs, setPosMs] = useState(0);
  const [durMs, setDurMs] = useState(0);
  const [hudVisible, setHudVisible] = useState(true);
  const [locked, setLocked] = useState(false);
  const [aspectMode, setAspectMode] = useState<AspectMode>(settings.defaultAspectMode);
  const [showRemaining, setShowRemaining] = useState(false);
  const [brightness, setBrightness] = useState(1);
  const [volume, setVolume] = useState(1);
  const [isFullscreen, setIsFullscreen] = useState(false);
  const [rotationDeg, setRotationDeg] = useState(0);

  // Gesture HUD indicators
  const [gestureFeedback, setGestureFeedback] = useState<string | null>(null);
  const gestureStartRef = useRef<{
    x: number;
    y: number;
    mode: 'none' | 'seek' | 'brightness' | 'volume';
    startPosMs: number;
    startBrightness: number;
    startVolume: number;
    targetSeekMs: number;
  }>({
    x: 0,
    y: 0,
    mode: 'none',
    startPosMs: 0,
    startBrightness: 1,
    startVolume: 1,
    targetSeekMs: 0,
  });
  const lastTapRef = useRef<{ time: number; x: number }>({ time: 0, x: 0 });

  // Sheets
  const [showSpeedSheet, setShowSpeedSheet] = useState(false);
  const [showSubSheet, setShowSubSheet] = useState(false);
  const [showEqSheet, setShowEqSheet] = useState(false);
  const [showSleepSheet, setShowSleepSheet] = useState(false);
  const [showQueueSheet, setShowQueueSheet] = useState(false);
  const [showSpecsSheet, setShowSpecsSheet] = useState(false);

  const scheduleHudHide = useCallback(() => {
    if (hideTimerRef.current) window.clearTimeout(hideTimerRef.current);
    hideTimerRef.current = window.setTimeout(() => {
      setHudVisible(false);
    }, 3500);
  }, []);

  useEffect(() => {
    if (hudVisible && playing) {
      scheduleHudHide();
    }
    return () => {
      if (hideTimerRef.current) window.clearTimeout(hideTimerRef.current);
    };
  }, [hudVisible, playing, scheduleHudHide]);

  // Attach HLS or standard video source
  useEffect(() => {
    const video = videoRef.current;
    if (!video || !activeMediaUrl || !activeMedia) return;

    if (hlsRef.current) {
      hlsRef.current.destroy();
      hlsRef.current = null;
    }

    const isHls = activeMediaUrl.toLowerCase().includes('.m3u8') || activeMedia.mimeType.toLowerCase().includes('mpegurl');
    if (isHls && Hls.isSupported()) {
      const hls = new Hls({ enableWorker: true });
      hls.loadSource(activeMediaUrl);
      hls.attachMedia(video);
      hlsRef.current = hls;
      hls.on(Hls.Events.MANIFEST_PARSED, () => {
        video.play().catch(() => {});
      });
    } else {
      video.src = activeMediaUrl;
      video.play().catch(() => {});
    }

    return () => {
      if (hlsRef.current) {
        hlsRef.current.destroy();
        hlsRef.current = null;
      }
    };
  }, [activeMedia, activeMediaUrl]);

  // Sync speed & external seek/pause events
  useEffect(() => {
    if (videoRef.current) {
      videoRef.current.playbackRate = playbackSpeed;
    }
  }, [playbackSpeed]);

  useEffect(() => {
    const onSeek = (ev: Event) => {
      const ms = (ev as CustomEvent<number>).detail;
      if (videoRef.current && Number.isFinite(ms)) {
        videoRef.current.currentTime = ms / 1000;
      }
    };
    const onForcePause = () => {
      videoRef.current?.pause();
    };
    const onTogglePlay = () => {
      const v = videoRef.current;
      if (!v) return;
      if (v.paused) v.play().catch(() => {});
      else v.pause();
    };
    window.addEventListener('encodal:seek-to', onSeek);
    window.addEventListener('encodal:force-pause', onForcePause);
    window.addEventListener('encodal:toggle-play', onTogglePlay);
    return () => {
      window.removeEventListener('encodal:seek-to', onSeek);
      window.removeEventListener('encodal:force-pause', onForcePause);
      window.removeEventListener('encodal:toggle-play', onTogglePlay);
    };
  }, []);

  useEffect(() => {
    const onFsChange = () => setIsFullscreen(Boolean(document.fullscreenElement));
    document.addEventListener('fullscreenchange', onFsChange);
    return () => document.removeEventListener('fullscreenchange', onFsChange);
  }, []);

  const togglePlay = useCallback(() => {
    const v = videoRef.current;
    if (!v) return;
    if (v.paused) {
      v.play().catch(() => {});
      setPlaying(true);
    } else {
      v.pause();
      setPlaying(false);
    }
    setHudVisible(true);
  }, []);

  const seekBy = useCallback(
    (deltaMs: number) => {
      const v = videoRef.current;
      if (!v) return;
      const targetSec = Math.max(0, Math.min(v.duration || 999999, v.currentTime + deltaMs / 1000));
      v.currentTime = targetSec;
      setPosMs(Math.round(targetSec * 1000));
      setGestureFeedback(`${formatSignedDelta(deltaMs)}`);
      window.setTimeout(() => setGestureFeedback(null), 900);
    },
    []
  );

  const handleBack = () => {
    if (activeMedia && posMs > 1000) {
      updatePlaybackProgress(activeMedia.id, posMs, durMs);
    }
    if (settings.autoPip && activeMedia && !activeMedia.isAudioOnly && playing) {
      setPopupEntry(activeMedia);
    }
    goBack();
  };

  const handlePip = async () => {
    const v = videoRef.current;
    if (v && document.pictureInPictureEnabled) {
      try {
        if (document.pictureInPictureElement) await document.exitPictureInPicture();
        else await v.requestPictureInPicture();
        return;
      } catch {
        // Fallback to in-app floating popup player
      }
    }
    if (activeMedia) {
      setPopupEntry(activeMedia);
      goBack();
    }
  };

  const toggleFullscreen = async () => {
    const el = containerRef.current;
    if (!el) return;
    try {
      if (document.fullscreenElement) await document.exitFullscreen();
      else await el.requestFullscreen();
    } catch {
      showMessage('Fullscreen unavailable in this frame');
    }
  };

  const activeCues = useMemo(
    () => getActiveCueTexts(activeMedia?.subtitleCues, posMs),
    [activeMedia?.subtitleCues, posMs]
  );

  const videoAspectClass = useMemo(() => {
    switch (aspectMode) {
      case 'FILL':
        return 'w-full h-full object-cover';
      case 'STRETCH':
        return 'w-full h-full object-fill';
      case 'RATIO_16_9':
        return 'aspect-video max-h-full max-w-full object-cover';
      case 'RATIO_4_3':
        return 'aspect-[4/3] max-h-full max-w-full object-cover';
      default:
        return 'w-full h-full object-contain';
    }
  }, [aspectMode]);

  if (!activeMedia) {
    return (
      <div className="h-full bg-black text-white flex flex-col items-center justify-center gap-3">
        <p className="text-sm text-white/70">No active media loaded.</p>
        <button type="button" onClick={goBack} className="px-4 py-2 rounded-xl bg-[#0084FF] text-black font-bold text-sm">
          Back to Library
        </button>
      </div>
    );
  }

  return (
    <div ref={containerRef} className="fixed inset-0 z-40 bg-black text-white select-none overflow-hidden flex flex-col">
      {/* Video Surface */}
      <div
        className="relative flex-1 flex items-center justify-center overflow-hidden"
        style={{ filter: `brightness(${brightness})` }}
        onPointerDown={(e) => {
          if (locked) return;
          gestureStartRef.current = {
            x: e.clientX,
            y: e.clientY,
            mode: 'none',
            startPosMs: posMs,
            startBrightness: brightness,
            startVolume: volume,
            targetSeekMs: posMs,
          };
        }}
        onPointerMove={(e) => {
          if (locked || e.buttons !== 1) return;
          const st = gestureStartRef.current;
          const dx = e.clientX - st.x;
          const dy = e.clientY - st.y;
          if (st.mode === 'none') {
            if (Math.abs(dx) > 18 && Math.abs(dx) > Math.abs(dy) && settings.seekGestureEnabled) {
              st.mode = 'seek';
            } else if (Math.abs(dy) > 18 && Math.abs(dy) > Math.abs(dx)) {
              const isLeft = st.x < window.innerWidth / 2;
              if (isLeft && settings.brightnessGestureEnabled) st.mode = 'brightness';
              else if (!isLeft && settings.volumeGestureEnabled) st.mode = 'volume';
            }
          }

          if (st.mode === 'seek') {
            const deltaMs = Math.round((dx / Math.max(300, window.innerWidth)) * 90_000);
            const target = Math.max(0, Math.min(durMs || 9999999, st.startPosMs + deltaMs));
            st.targetSeekMs = target;
            setGestureFeedback(`${formatDuration(target)} (${formatSignedDelta(deltaMs)})`);
          } else if (st.mode === 'brightness') {
            const nextB = Math.max(0.25, Math.min(1, st.startBrightness - dy / 260));
            setBrightness(nextB);
            setGestureFeedback(`Brightness ${Math.round(nextB * 100)}%`);
          } else if (st.mode === 'volume') {
            const nextV = Math.max(0, Math.min(1, st.startVolume - dy / 260));
            setVolume(nextV);
            if (videoRef.current) videoRef.current.volume = nextV;
            setGestureFeedback(`Volume ${Math.round(nextV * 100)}%`);
          }
        }}
        onPointerUp={(e) => {
          const st = gestureStartRef.current;
          if (st.mode === 'seek' && videoRef.current) {
            videoRef.current.currentTime = st.targetSeekMs / 1000;
            setPosMs(st.targetSeekMs);
          }
          if (st.mode !== 'none') {
            st.mode = 'none';
            window.setTimeout(() => setGestureFeedback(null), 650);
            return;
          }

          if (locked) {
            setHudVisible((v) => !v);
            return;
          }

          const now = Date.now();
          const dt = now - lastTapRef.current.time;
          if (dt < 280) {
            const relX = e.clientX / window.innerWidth;
            if (relX < 0.35) seekBy(-settings.doubleTapSeekSeconds * 1000);
            else if (relX > 0.65) seekBy(settings.doubleTapSeekSeconds * 1000);
            else togglePlay();
            lastTapRef.current = { time: 0, x: 0 };
          } else {
            lastTapRef.current = { time: now, x: e.clientX };
            setHudVisible((v) => !v);
          }
        }}
      >
        <video
          ref={videoRef}
          playsInline
          crossOrigin="anonymous"
          className={`${videoAspectClass} transition-transform duration-200`}
          style={{ transform: `rotate(${rotationDeg}deg)` }}
          onLoadedMetadata={(e) => {
            const v = e.currentTarget;
            const d = Number.isFinite(v.duration) ? Math.round(v.duration * 1000) : 0;
            setDurMs(d);
            if (
              settings.resumePlayback &&
              activeMedia.lastPositionMs > 2000 &&
              d > 0 &&
              activeMedia.lastPositionMs < d - 3000
            ) {
              v.currentTime = activeMedia.lastPositionMs / 1000;
            }
            v.playbackRate = playbackSpeed;
            attachEqToElement(v);
          }}
          onTimeUpdate={(e) => {
            const ms = Math.round(e.currentTarget.currentTime * 1000);
            setPosMs(ms);
            if (abLoopStartMs !== null && abLoopEndMs !== null && ms >= abLoopEndMs) {
              e.currentTarget.currentTime = abLoopStartMs / 1000;
            }
            if (ms % 3000 < 350) {
              updatePlaybackProgress(activeMedia.id, ms, Math.round((e.currentTarget.duration || 0) * 1000));
            }
          }}
          onPlay={() => setPlaying(true)}
          onPause={() => setPlaying(false)}
          onEnded={() => {
            if (sleepAtEndOfMedia) {
              setSleepTimer(null, false);
              setPlaying(false);
              return;
            }
            if (repeatMode === 'ONE' && videoRef.current) {
              videoRef.current.currentTime = 0;
              videoRef.current.play().catch(() => {});
              return;
            }
            if (settings.autoPlayNext) playNext();
          }}
        />

        {/* Subtitle Cue Overlay */}
        {activeCues.length > 0 && (
          <div className="absolute bottom-24 inset-x-6 flex justify-center pointer-events-none z-20">
            <div
              className="px-3.5 py-1.5 rounded-xl text-center font-medium max-w-2xl whitespace-pre-line shadow-lg"
              style={{
                fontSize: `${settings.subtitleFontSizeSp}px`,
                color: settings.subtitleTextColor || '#FFFFFF',
                backgroundColor: `rgba(0,0,0,${settings.subtitleBackdropAlpha})`,
              }}
            >
              {activeCues.join('\n')}
            </div>
          </div>
        )}

        {/* Gesture Center Pill */}
        {gestureFeedback && (
          <div className="absolute inset-0 flex items-center justify-center pointer-events-none z-30">
            <div className="px-5 py-2.5 rounded-2xl bg-black/80 border border-white/20 backdrop-blur-md text-lg font-display font-bold font-mono-tabular">
              {gestureFeedback}
            </div>
          </div>
        )}

        {/* Verbose Telemetry Overlay */}
        {settings.telemetryOverlay && (
          <div className="absolute top-16 left-4 z-20 px-3 py-2 rounded-xl bg-black/75 border border-white/15 text-[11px] font-mono-tabular space-y-0.5 pointer-events-none">
            <div>Decoder: {settings.decoderMode} • Speed: {playbackSpeed}x</div>
            <div>Aspect: {ASPECT_MODE_LABELS[aspectMode]} • Res: {activeMedia.width}×{activeMedia.height}</div>
            <div>Pos: {formatDuration(posMs)} / {formatDuration(durMs)}</div>
          </div>
        )}

        {/* Screen Lock Floating Unlock Button */}
        {locked && (
          <button
            type="button"
            onClick={(e) => {
              e.stopPropagation();
              setLocked(false);
              setHudVisible(true);
            }}
            className="absolute left-5 top-1/2 -translate-y-1/2 z-30 p-3.5 rounded-2xl bg-black/75 border border-white/25 text-white flex items-center gap-2"
          >
            <Unlock className="w-5 h-5 text-[#0084FF]" />
            <span className="text-xs font-bold">Unlock</span>
          </button>
        )}
      </div>

      {/* Top & Bottom MX-Style HUD */}
      {hudVisible && !locked && (
        <>
          {/* Top Bar */}
          <div
            onClick={(e) => e.stopPropagation()}
            className="absolute top-0 inset-x-0 z-20 bg-gradient-to-b from-black/85 via-black/50 to-transparent px-3 sm:px-5 pt-3 pb-8 flex items-center justify-between gap-2"
          >
            <div className="flex items-center gap-2 min-w-0">
              <button type="button" onClick={handleBack} className="p-2 rounded-xl hover:bg-white/10">
                <ArrowLeft className="w-5 h-5" />
              </button>
              <div className="min-w-0">
                <h2 className="font-display font-bold text-sm sm:text-base truncate">{activeMedia.title}</h2>
                <p className="text-[11px] text-white/65 truncate">
                  {activeMedia.folderName} • {ASPECT_MODE_LABELS[aspectMode]}
                </p>
              </div>
            </div>

            <div className="flex items-center gap-1 sm:gap-1.5 shrink-0">
              <select
                value={settings.decoderMode}
                onChange={(e) => updateSettings({ decoderMode: e.target.value as DecoderMode })}
                className="bg-white/10 border border-white/15 rounded-xl px-2.5 py-1.5 text-xs font-bold outline-none"
              >
                <option value="HW" className="text-black">HW</option>
                <option value="HW_PLUS" className="text-black">HW+</option>
                <option value="SW" className="text-black">SW</option>
              </select>
              <button
                type="button"
                onClick={() => setShowSubSheet(true)}
                className="p-2 rounded-xl hover:bg-white/10"
                title="Subtitles"
              >
                <Subtitles className="w-5 h-5" />
              </button>
              <button
                type="button"
                onClick={() => setShowEqSheet(true)}
                className="p-2 rounded-xl hover:bg-white/10"
                title="Equalizer"
              >
                <Sliders className="w-5 h-5" />
              </button>
              <button
                type="button"
                onClick={() => setShowQueueSheet(true)}
                className="p-2 rounded-xl hover:bg-white/10"
                title="Queue"
              >
                <ListVideo className="w-5 h-5" />
              </button>
              <button
                type="button"
                onClick={() => setShowSpecsSheet(true)}
                className="p-2 rounded-xl hover:bg-white/10"
                title="Specs"
              >
                <Info className="w-5 h-5" />
              </button>
            </div>
          </div>

          {/* Center Transport Controls */}
          <div
            onClick={(e) => e.stopPropagation()}
            className="absolute inset-0 pointer-events-none flex items-center justify-center z-10"
          >
            <div className="pointer-events-auto flex items-center gap-4 sm:gap-7 px-6 py-3 rounded-full bg-black/50 backdrop-blur-md border border-white/10">
              <button type="button" onClick={playPrevious} className="p-2 hover:scale-110 transition">
                <SkipBack className="w-6 h-6" />
              </button>
              <button
                type="button"
                onClick={() => seekBy(-settings.doubleTapSeekSeconds * 1000)}
                className="p-2 hover:scale-110 transition"
              >
                <Rewind className="w-6 h-6" />
              </button>
              <button
                type="button"
                onClick={togglePlay}
                className="w-14 h-14 rounded-full bg-[#0084FF] text-black flex items-center justify-center hover:scale-105 transition shadow-lg"
              >
                {playing ? <Pause className="w-7 h-7 fill-current" /> : <Play className="w-7 h-7 fill-current ml-0.5" />}
              </button>
              <button
                type="button"
                onClick={() => seekBy(settings.doubleTapSeekSeconds * 1000)}
                className="p-2 hover:scale-110 transition"
              >
                <FastForward className="w-6 h-6" />
              </button>
              <button type="button" onClick={playNext} className="p-2 hover:scale-110 transition">
                <SkipForward className="w-6 h-6" />
              </button>
            </div>
          </div>

          {/* Bottom Seekbar & Quick Strip */}
          <div
            onClick={(e) => e.stopPropagation()}
            className="absolute bottom-0 inset-x-0 z-20 bg-gradient-to-t from-black/90 via-black/65 to-transparent px-4 sm:px-6 pt-8 pb-4 space-y-3"
          >
            {/* Seekbar Row */}
            <div className="flex items-center gap-3">
              <span className="text-xs font-mono-tabular w-14">{formatDuration(posMs)}</span>
              <input
                type="range"
                min={0}
                max={Math.max(1000, durMs)}
                value={Math.min(posMs, durMs || 1000)}
                onChange={(e) => {
                  const nextMs = parseInt(e.target.value, 10);
                  setPosMs(nextMs);
                  if (videoRef.current) videoRef.current.currentTime = nextMs / 1000;
                }}
                className="flex-1 accent-[#0084FF] h-1.5 cursor-pointer"
              />
              <button
                type="button"
                onClick={() => setShowRemaining((v) => !v)}
                className="text-xs font-mono-tabular w-16 text-right text-white/85"
              >
                {showRemaining && durMs > 0 ? `-${formatDuration(Math.max(0, durMs - posMs))}` : formatDuration(durMs)}
              </button>
            </div>

            {/* Quick Action Strip */}
            <div className="flex items-center justify-between gap-2 overflow-x-auto pb-1 text-xs font-semibold">
              <div className="flex items-center gap-1.5 sm:gap-2">
                <button
                  type="button"
                  onClick={() => {
                    setLocked(true);
                    setHudVisible(false);
                  }}
                  className="px-3 py-1.5 rounded-xl bg-white/10 hover:bg-white/20 flex items-center gap-1.5 shrink-0"
                >
                  <Lock className="w-3.5 h-3.5" />
                  Lock
                </button>
                <button
                  type="button"
                  onClick={() => setShowSpeedSheet(true)}
                  className="px-3 py-1.5 rounded-xl bg-white/10 hover:bg-white/20 shrink-0"
                >
                  {playbackSpeed.toFixed(2).replace(/\.00$/, '.0')}x
                </button>
                <button
                  type="button"
                  onClick={() => {
                    const nextIdx = (ASPECT_CYCLE.indexOf(aspectMode) + 1) % ASPECT_CYCLE.length;
                    setAspectMode(ASPECT_CYCLE[nextIdx]);
                  }}
                  className="px-3 py-1.5 rounded-xl bg-white/10 hover:bg-white/20 shrink-0"
                >
                  {ASPECT_MODE_LABELS[aspectMode]}
                </button>
                <button
                  type="button"
                  onClick={() => setRotationDeg((d) => (d + 90) % 360)}
                  className="px-3 py-1.5 rounded-xl bg-white/10 hover:bg-white/20 flex items-center gap-1 shrink-0"
                >
                  <RotateCw className="w-3.5 h-3.5" />
                  Rotate
                </button>
                <button
                  type="button"
                  onClick={setAbLoopPoint}
                  className={`px-3 py-1.5 rounded-xl shrink-0 ${
                    abLoopStartMs !== null ? 'bg-[#0084FF] text-black font-bold' : 'bg-white/10 hover:bg-white/20'
                  }`}
                >
                  {abLoopEndMs !== null ? 'A⇄B On' : abLoopStartMs !== null ? 'Set B' : 'A⇄B'}
                </button>
                <button
                  type="button"
                  onClick={cycleRepeatMode}
                  className={`px-3 py-1.5 rounded-xl flex items-center gap-1 shrink-0 ${
                    repeatMode !== 'OFF' ? 'bg-[#0084FF] text-black font-bold' : 'bg-white/10 hover:bg-white/20'
                  }`}
                >
                  <Repeat className="w-3.5 h-3.5" />
                  {repeatMode}
                </button>
              </div>

              <div className="flex items-center gap-1.5 shrink-0">
                <button
                  type="button"
                  onClick={() => setShowSleepSheet(true)}
                  className="p-2 rounded-xl bg-white/10 hover:bg-white/20"
                  title="Sleep Timer"
                >
                  <Moon className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  onClick={() => playMedia(activeMedia, queue, true)}
                  className="px-3 py-1.5 rounded-xl bg-white/10 hover:bg-white/20 flex items-center gap-1.5"
                  title="Switch to Audio Player"
                >
                  <Headphones className="w-3.5 h-3.5" />
                  BG Audio
                </button>
                <button
                  type="button"
                  onClick={() => void handlePip()}
                  className="p-2 rounded-xl bg-white/10 hover:bg-white/20"
                  title="Picture-in-Picture"
                >
                  <PictureInPicture2 className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  onClick={() => void toggleFullscreen()}
                  className="p-2 rounded-xl bg-white/10 hover:bg-white/20"
                  title="Fullscreen"
                >
                  {isFullscreen ? <Minimize className="w-4 h-4" /> : <Maximize className="w-4 h-4" />}
                </button>
              </div>
            </div>

            {/* Subtle Brightness / Volume Indicators */}
            <div className="flex justify-between text-[10px] text-white/50 px-1">
              <span className="flex items-center gap-1">
                <Sun className="w-3 h-3" /> {Math.round(brightness * 100)}% (Swipe Left)
              </span>
              <span className="flex items-center gap-1">
                <Volume2 className="w-3 h-3" /> {Math.round(volume * 100)}% (Swipe Right)
              </span>
            </div>
          </div>
        </>
      )}

      <SpeedBottomSheet
        open={showSpeedSheet}
        speed={playbackSpeed}
        onChange={setPlaybackSpeed}
        onClose={() => setShowSpeedSheet(false)}
      />
      <SubtitlesBottomSheet
        open={showSubSheet}
        entry={activeMedia}
        fontSize={settings.subtitleFontSizeSp}
        onFontSizeChange={(px) => updateSettings({ subtitleFontSizeSp: px })}
        onLoadFile={(file) => void attachSubtitleFile(activeMedia, file)}
        onClear={() => clearSubtitle(activeMedia)}
        onClose={() => setShowSubSheet(false)}
      />
      <EqualizerBottomSheet
        open={showEqSheet}
        eqState={equalizerState}
        onToggleEnabled={setEqEnabled}
        onBandChange={setEqBandLevel}
        onSelectPreset={applyEqPreset}
        onClose={() => setShowEqSheet(false)}
      />
      <SleepTimerBottomSheet
        open={showSleepSheet}
        activeMinutes={sleepTimerMinutes}
        secondsLeft={sleepTimerSecondsLeft}
        atEnd={sleepAtEndOfMedia}
        onSelect={setSleepTimer}
        onClose={() => setShowSleepSheet(false)}
      />
      <QueueBottomSheet
        open={showQueueSheet}
        queue={queue}
        currentIndex={currentIndex}
        onJump={jumpToQueueIndex}
        onRemove={removeFromQueue}
        onClose={() => setShowQueueSheet(false)}
      />
      <VideoSpecsBottomSheet
        open={showSpecsSheet}
        entry={activeMedia}
        decoderMode={settings.decoderMode}
        onClose={() => setShowSpecsSheet(false)}
      />
    </div>
  );
};
