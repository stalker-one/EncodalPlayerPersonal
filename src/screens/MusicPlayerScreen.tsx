import React, { useState } from 'react';
import {
  ArrowLeft,
  Disc3,
  FileText,
  Heart,
  ListMusic,
  Moon,
  Pause,
  Play,
  Repeat,
  Repeat1,
  Shuffle,
  SkipBack,
  SkipForward,
  Sliders,
  Video,
  X,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import { formatDuration, getFormatBadge } from '../utils/format';
import {
  EqualizerBottomSheet,
  QueueBottomSheet,
  SleepTimerBottomSheet,
  SpeedBottomSheet,
} from '../components/PlayerSheets';

export const MusicPlayerScreen: React.FC = () => {
  const {
    activeMedia,
    queue,
    currentIndex,
    isPlaying,
    positionMs,
    durationMs,
    playbackSpeed,
    repeatMode,
    shuffleEnabled,
    abLoopStartMs,
    abLoopEndMs,
    equalizerState,
    sleepTimerMinutes,
    sleepTimerSecondsLeft,
    sleepAtEndOfMedia,
    togglePlayPause,
    playNext,
    playPrevious,
    seekTo,
    setPlaybackSpeed,
    cycleRepeatMode,
    toggleShuffle,
    setAbLoopPoint,
    setEqEnabled,
    setEqBandLevel,
    applyEqPreset,
    setSleepTimer,
    jumpToQueueIndex,
    removeFromQueue,
    toggleFavorite,
    playMedia,
    goBack,
  } = useApp();

  const [showEq, setShowEq] = useState(false);
  const [showSpeed, setShowSpeed] = useState(false);
  const [showSleep, setShowSleep] = useState(false);
  const [showQueue, setShowQueue] = useState(false);
  const [showLyrics, setShowLyrics] = useState(false);

  if (!activeMedia) {
    return (
      <div className="h-full flex flex-col items-center justify-center gap-3 p-6">
        <p className="text-sm text-[var(--encodal-text-muted)]">No audio track active.</p>
        <button
          type="button"
          onClick={goBack}
          className="px-4 py-2 rounded-xl bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] font-bold text-sm"
        >
          Back
        </button>
      </div>
    );
  }

  return (
    <div className="fixed inset-0 z-40 bg-gradient-to-b from-[color-mix(in_srgb,var(--encodal-primary)_20%,var(--encodal-bg))] via-[var(--encodal-bg)] to-[var(--encodal-surface)] flex flex-col overflow-y-auto">
      {/* Top Bar */}
      <header className="flex items-center justify-between px-4 sm:px-6 py-4">
        <button type="button" onClick={goBack} className="p-2 rounded-xl hover:bg-[var(--encodal-surface-elevated)]">
          <ArrowLeft className="w-5 h-5" />
        </button>
        <div className="text-center">
          <div className="text-[11px] font-bold uppercase tracking-widest text-[var(--encodal-primary)]">Now Playing</div>
          <div className="text-xs text-[var(--encodal-text-muted)] truncate max-w-[200px]">{activeMedia.folderName}</div>
        </div>
        <button
          type="button"
          onClick={() => setShowQueue(true)}
          className="p-2 rounded-xl hover:bg-[var(--encodal-surface-elevated)]"
          title="Playing Queue"
        >
          <ListMusic className="w-5 h-5" />
        </button>
      </header>

      {/* Main Content */}
      <div className="flex-1 flex flex-col items-center justify-center px-6 py-4 max-w-lg mx-auto w-full gap-6">
        {/* Animated Vinyl Deck + Swinging Tonearm */}
        <div className="relative w-64 h-64 sm:w-72 sm:h-72 flex items-center justify-center">
          <div
            className={`w-60 h-60 sm:w-68 sm:h-68 rounded-full bg-[#090B0E] border-4 border-[var(--encodal-outline)] shadow-2xl flex items-center justify-center relative ${
              isPlaying ? 'animate-vinyl' : 'animate-vinyl-paused'
            }`}
          >
            {/* Vinyl grooves */}
            <div className="absolute inset-4 rounded-full border border-white/10" />
            <div className="absolute inset-9 rounded-full border border-white/10" />
            <div className="absolute inset-14 rounded-full border border-white/10" />
            {/* Center label */}
            <div className="w-24 h-24 rounded-full bg-gradient-to-br from-[var(--encodal-primary)] to-[#0051FF] flex items-center justify-center shadow-inner">
              <Disc3 className="w-10 h-10 text-white" />
            </div>
          </div>

          {/* Tonearm */}
          <div
            className={`absolute -top-2 right-4 origin-top-right transition-transform duration-500 pointer-events-none ${
              isPlaying ? 'rotate-[22deg]' : 'rotate-[4deg]'
            }`}
          >
            <div className="w-5 h-5 rounded-full bg-[var(--encodal-surface-elevated)] border-2 border-[var(--encodal-outline)] ml-auto" />
            <div className="w-1.5 h-28 bg-gradient-to-b from-slate-300 to-slate-500 rounded-full mx-auto -mt-1" />
          </div>
        </div>

        {/* Track Title & Metadata */}
        <div className="w-full text-center space-y-1">
          <h1 className="font-display text-2xl font-bold truncate">{activeMedia.title}</h1>
          <p className="text-sm text-[var(--encodal-text-muted)] truncate">
            {activeMedia.artist || 'Unknown Artist'} • {getFormatBadge(activeMedia)}
          </p>
        </div>

        {/* Utility Row: Favorite, A-B, EQ, Speed, Sleep, Lyrics */}
        <div className="flex items-center justify-between w-full px-1">
          <button
            type="button"
            onClick={() => toggleFavorite(activeMedia)}
            className="p-2.5 rounded-xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)]"
            title="Favorite"
          >
            <Heart
              className={`w-5 h-5 ${
                activeMedia.isFavorite ? 'fill-rose-500 text-rose-500' : 'text-[var(--encodal-text-muted)]'
              }`}
            />
          </button>
          <button
            type="button"
            onClick={setAbLoopPoint}
            className={`px-3 py-2 rounded-xl text-xs font-bold border ${
              abLoopStartMs !== null
                ? 'bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] border-transparent'
                : 'bg-[var(--encodal-surface)] border-[var(--encodal-outline-variant)]'
            }`}
          >
            {abLoopEndMs !== null ? 'A⇄B On' : abLoopStartMs !== null ? 'Set B' : 'A⇄B'}
          </button>
          <button
            type="button"
            onClick={() => setShowEq(true)}
            className={`p-2.5 rounded-xl border ${
              equalizerState.isEnabled
                ? 'bg-[var(--encodal-primary)]/15 border-[var(--encodal-primary)] text-[var(--encodal-primary)]'
                : 'bg-[var(--encodal-surface)] border-[var(--encodal-outline-variant)]'
            }`}
            title="Equalizer"
          >
            <Sliders className="w-5 h-5" />
          </button>
          <button
            type="button"
            onClick={() => setShowSpeed(true)}
            className="px-3 py-2 rounded-xl text-xs font-bold bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)]"
          >
            {playbackSpeed.toFixed(2).replace(/\.00$/, '.0')}x
          </button>
          <button
            type="button"
            onClick={() => setShowSleep(true)}
            className={`p-2.5 rounded-xl border ${
              sleepTimerSecondsLeft > 0 || sleepAtEndOfMedia
                ? 'bg-[var(--encodal-primary)]/15 border-[var(--encodal-primary)] text-[var(--encodal-primary)]'
                : 'bg-[var(--encodal-surface)] border-[var(--encodal-outline-variant)]'
            }`}
            title="Sleep Timer"
          >
            <Moon className="w-5 h-5" />
          </button>
          <button
            type="button"
            onClick={() => setShowLyrics(true)}
            className="p-2.5 rounded-xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)]"
            title="Lyrics / Notes"
          >
            <FileText className="w-5 h-5" />
          </button>
        </div>

        {/* Seekbar */}
        <div className="w-full space-y-1.5">
          <input
            type="range"
            min={0}
            max={Math.max(1000, durationMs)}
            value={Math.min(positionMs, durationMs || 1000)}
            onChange={(e) => seekTo(parseInt(e.target.value, 10))}
            className="w-full accent-[var(--encodal-primary)] cursor-pointer"
          />
          <div className="flex justify-between text-xs font-mono-tabular text-[var(--encodal-text-muted)]">
            <span>{formatDuration(positionMs)}</span>
            <span>{formatDuration(durationMs)}</span>
          </div>
        </div>

        {/* Main Transport */}
        <div className="flex items-center justify-between w-full px-2">
          <button
            type="button"
            onClick={toggleShuffle}
            className={`p-2.5 rounded-xl ${shuffleEnabled ? 'text-[var(--encodal-primary)]' : 'text-[var(--encodal-text-muted)]'}`}
          >
            <Shuffle className="w-5 h-5" />
          </button>
          <button type="button" onClick={playPrevious} className="p-3 rounded-2xl hover:bg-[var(--encodal-surface-elevated)]">
            <SkipBack className="w-7 h-7" />
          </button>
          <button
            type="button"
            onClick={togglePlayPause}
            className="w-16 h-16 rounded-full bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] flex items-center justify-center shadow-xl hover:scale-105 transition"
          >
            {isPlaying ? <Pause className="w-8 h-8 fill-current" /> : <Play className="w-8 h-8 fill-current ml-0.5" />}
          </button>
          <button type="button" onClick={playNext} className="p-3 rounded-2xl hover:bg-[var(--encodal-surface-elevated)]">
            <SkipForward className="w-7 h-7" />
          </button>
          <button
            type="button"
            onClick={cycleRepeatMode}
            className={`p-2.5 rounded-xl ${repeatMode !== 'OFF' ? 'text-[var(--encodal-primary)]' : 'text-[var(--encodal-text-muted)]'}`}
          >
            {repeatMode === 'ONE' ? <Repeat1 className="w-5 h-5" /> : <Repeat className="w-5 h-5" />}
          </button>
        </div>

        {!activeMedia.isAudioOnly && (
          <button
            type="button"
            onClick={() => playMedia(activeMedia, queue, false)}
            className="px-4 py-2 rounded-xl text-xs font-bold bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] flex items-center gap-2"
          >
            <Video className="w-4 h-4 text-[var(--encodal-primary)]" />
            Switch Back to Video View
          </button>
        )}
      </div>

      {/* Lyrics / Track Info Modal */}
      {showLyrics && (
        <div className="fixed inset-0 z-50 bg-black/70 backdrop-blur-xs flex items-center justify-center p-4" onClick={() => setShowLyrics(false)}>
          <div
            className="w-full max-w-md rounded-3xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-6 space-y-3"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between">
              <h3 className="font-display font-bold text-lg">Track Lyrics & Info</h3>
              <button type="button" onClick={() => setShowLyrics(false)} className="p-1.5 rounded-lg">
                <X className="w-5 h-5" />
              </button>
            </div>
            <div className="max-h-64 overflow-y-auto text-sm text-[var(--encodal-text-secondary)] whitespace-pre-line">
              {activeMedia.subtitleCues?.length
                ? activeMedia.subtitleCues.map((c) => c.text).join('\n')
                : `Title: ${activeMedia.title}\nArtist: ${activeMedia.artist || 'Unknown'}\nAlbum: ${activeMedia.album || activeMedia.folderName}\n\nNo synchronized lyrics (.srt/.vtt) attached for this track.`}
            </div>
          </div>
        </div>
      )}

      <EqualizerBottomSheet
        open={showEq}
        eqState={equalizerState}
        onToggleEnabled={setEqEnabled}
        onBandChange={setEqBandLevel}
        onSelectPreset={applyEqPreset}
        onClose={() => setShowEq(false)}
      />
      <SpeedBottomSheet
        open={showSpeed}
        speed={playbackSpeed}
        onChange={setPlaybackSpeed}
        onClose={() => setShowSpeed(false)}
      />
      <SleepTimerBottomSheet
        open={showSleep}
        activeMinutes={sleepTimerMinutes}
        secondsLeft={sleepTimerSecondsLeft}
        atEnd={sleepAtEndOfMedia}
        onSelect={setSleepTimer}
        onClose={() => setShowSleep(false)}
      />
      <QueueBottomSheet
        open={showQueue}
        queue={queue}
        currentIndex={currentIndex}
        onJump={jumpToQueueIndex}
        onRemove={removeFromQueue}
        onClose={() => setShowQueue(false)}
      />
    </div>
  );
};
