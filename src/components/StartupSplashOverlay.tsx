import React, { useEffect, useRef, useState } from 'react';

interface StartupSplashOverlayProps {
  onDismiss: () => void;
}

export const StartupSplashOverlay: React.FC<StartupSplashOverlayProps> = ({ onDismiss }) => {
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const [fading, setFading] = useState(false);

  const finish = () => {
    setFading(true);
    window.setTimeout(onDismiss, 240);
  };

  useEffect(() => {
    const v = videoRef.current;
    if (v) {
      v.playbackRate = 2.0;
      v.play().catch(() => {
        // Fallback timeout still dismisses smoothly
      });
    }
    const timer = window.setTimeout(() => {
      setFading(true);
      window.setTimeout(onDismiss, 240);
    }, 3800);
    return () => window.clearTimeout(timer);
  }, [onDismiss]);

  return (
    <div
      onClick={finish}
      className={`fixed inset-0 z-50 bg-black flex items-center justify-center cursor-pointer transition-opacity duration-200 ${
        fading ? 'opacity-0 pointer-events-none' : 'opacity-100'
      }`}
    >
      <video
        ref={videoRef}
        src="/assets/encodal_intro.mp4"
        muted
        playsInline
        autoPlay
        onEnded={finish}
        className="w-full h-full object-contain max-w-2xl"
      />
      <button
        type="button"
        onClick={(e) => {
          e.stopPropagation();
          finish();
        }}
        className="absolute bottom-8 right-8 px-4 py-2 rounded-full bg-white/10 hover:bg-white/20 text-white/80 text-xs font-semibold backdrop-blur-md transition"
      >
        Skip Intro
      </button>
    </div>
  );
};
