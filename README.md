# Encodal Player (Web)

Encodal Player is a local-first media suite rewritten as a React, TypeScript, Vite, and Tailwind CSS web application.

## Features
- **Media Library**: Drag-and-drop or browse local videos, audio, and photos with IndexedDB persistence, folder/flat views, multi-select bulk actions, view/sort customization, and resume playback.
- **Video Player**: HTML5 & HLS (`hls.js`) playback with MX-style swipe/double-tap gestures (seek, brightness, volume), external `.srt`/`.vtt` subtitles, speed control, aspect ratios, rotation, A-B loop, screen lock, Picture-in-Picture / floating Pop-up Play, and sleep timer.
- **Music & Playlists**: Vinyl Deck audio player with swinging tonearm, 5-band Web Audio equalizer with 10 presets, queue management, shuffle/repeat, and playlists.
- **Encodal Tube (Streams)**: Network stream launcher supporting HLS, DASH, MP4, WebM, and sample streams.
- **Encodal Share (File Transfer)**: Cross-tab peer discovery via BroadcastChannel, QR code pairing, PIN verification, and transfer history.
- **Me Hub, Theme & Settings**: PIN-locked Private Folder, 30-day Recycle Bin, Status Saver, Cloud Drive URLs, custom color swatches, font/scale controls, and live subtitle styling.

## Development
```bash
npm install
npm run dev
npm run build
npm run lint
```
