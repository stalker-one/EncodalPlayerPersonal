import React, { useState } from 'react';
import { QRCodeSVG } from 'qrcode.react';
import {
  ArrowDownLeft,
  ArrowUpRight,
  CheckCircle2,
  FolderOpen,
  History,
  QrCode,
  Radio,
  Send,
  Smartphone,
  Trash2,
  Wifi,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import { formatFileSize } from '../utils/format';

type TransferTab = 'send' | 'receive' | 'history';

export const TransferScreen: React.FC = () => {
  const {
    entries,
    localDeviceName,
    localPin,
    peers,
    transferHistory,
    transferSession,
    selectedTransferIds,
    sendSelectedToPeer,
    connectByQrPayload,
    clearTransferHistory,
    navigate,
    showMessage,
  } = useApp();

  const [tab, setTab] = useState<TransferTab>('send');
  const [manualHost, setManualHost] = useState('');
  const [manualPin, setManualPin] = useState('');
  const [qrInput, setQrInput] = useState('');

  const localPeerId = sessionStorage.getItem('encodal_device_id') || 'local-web';
  const qrPayload = `encodal://transfer?host=${encodeURIComponent(localPeerId)}&port=49200&pin=${encodeURIComponent(localPin)}`;
  const selectedFiles = entries.filter((e) => selectedTransferIds.includes(e.id));

  return (
    <div className="h-full flex flex-col">
      <header className="px-4 sm:px-6 pt-4 pb-3 border-b border-[var(--encodal-outline-variant)] space-y-3">
        <div className="flex items-center justify-between">
          <div>
            <h1 className="font-display text-xl font-bold">Encodal Share</h1>
            <p className="text-xs text-[var(--encodal-text-muted)]">
              Direct multi-tab & QR file transfer • {localDeviceName}
            </p>
          </div>
          <div className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-emerald-500/15 text-emerald-500 text-xs font-bold">
            <Wifi className="w-3.5 h-3.5" />
            Ready
          </div>
        </div>

        <div className="grid grid-cols-3 gap-2">
          {(
            [
              ['send', 'Send', ArrowUpRight],
              ['receive', 'Receive', ArrowDownLeft],
              ['history', 'History', History],
            ] as const
          ).map(([key, label, Icon]) => (
            <button
              key={key}
              type="button"
              onClick={() => setTab(key)}
              className={`py-2 px-3 rounded-xl text-xs font-bold flex items-center justify-center gap-1.5 border transition ${
                tab === key
                  ? 'bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] border-transparent'
                  : 'bg-[var(--encodal-surface)] border-[var(--encodal-outline-variant)]'
              }`}
            >
              <Icon className="w-4 h-4" />
              {label}
            </button>
          ))}
        </div>
      </header>

      <div className="flex-1 overflow-y-auto p-4 sm:p-6 pb-24 space-y-4">
        {/* Active Transfer Telemetry Card */}
        {transferSession.role !== 'idle' && (
          <div className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-primary)]/40 p-4 space-y-2">
            <div className="flex items-center justify-between text-sm font-semibold">
              <span>
                {transferSession.role === 'sending' ? 'Sent' : 'Received'}: {transferSession.fileName}
              </span>
              <span className="text-emerald-500 flex items-center gap-1 text-xs">
                <CheckCircle2 className="w-4 h-4" />
                {transferSession.error ? transferSession.error : 'Done'}
              </span>
            </div>
            <div className="h-2 rounded-full bg-[var(--encodal-surface-elevated)] overflow-hidden">
              <div
                className="h-full bg-[var(--encodal-primary)] transition-all"
                style={{
                  width: `${
                    transferSession.totalBytes > 0
                      ? Math.min(100, Math.round((transferSession.bytesTransferred / transferSession.totalBytes) * 100))
                      : 100
                  }%`,
                }}
              />
            </div>
            <div className="flex justify-between text-xs text-[var(--encodal-text-muted)] font-mono-tabular">
              <span>Peer: {transferSession.peerName}</span>
              <span>{formatFileSize(transferSession.totalBytes)}</span>
            </div>
          </div>
        )}

        {tab === 'send' && (
          <div className="space-y-4">
            {/* Step 1: Selected Files */}
            <div className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-4 space-y-3">
              <div className="flex items-center justify-between">
                <div>
                  <h2 className="font-display font-bold text-base">1. Select Media Files</h2>
                  <p className="text-xs text-[var(--encodal-text-muted)]">
                    {selectedFiles.length} file{selectedFiles.length === 1 ? '' : 's'} queued
                    {selectedFiles.length > 0
                      ? ` (${formatFileSize(selectedFiles.reduce((a, b) => a + b.fileSizeBytes, 0))})`
                      : ''}
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => navigate({ name: 'transfer_pick' })}
                  className="px-4 py-2 rounded-xl text-xs font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] flex items-center gap-1.5"
                >
                  <FolderOpen className="w-4 h-4" />
                  Select Files
                </button>
              </div>
              {selectedFiles.length > 0 && (
                <div className="flex flex-wrap gap-1.5 pt-1">
                  {selectedFiles.map((f) => (
                    <span
                      key={f.id}
                      className="px-2.5 py-1 rounded-lg bg-[var(--encodal-surface-elevated)] text-xs font-medium truncate max-w-[180px]"
                    >
                      {f.title}
                    </span>
                  ))}
                </div>
              )}
            </div>

            {/* Step 2: Radar & Nearby Broadcast Peers */}
            <div className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-4 space-y-3">
              <div className="flex items-center gap-3">
                <div className="relative w-11 h-11 flex items-center justify-center shrink-0">
                  <span className="absolute inset-0 rounded-full border-2 border-[var(--encodal-primary)] animate-radar" />
                  <Radio className="w-5 h-5 text-[var(--encodal-primary)]" />
                </div>
                <div>
                  <h2 className="font-display font-bold text-base">2. Nearby Encodal Peers</h2>
                  <p className="text-xs text-[var(--encodal-text-muted)]">
                    Open Encodal Player in another browser tab on Receive mode to discover peers live.
                  </p>
                </div>
              </div>

              {peers.length === 0 ? (
                <div className="p-4 rounded-xl bg-[var(--encodal-bg)] border border-[var(--encodal-outline-variant)] text-xs text-[var(--encodal-text-muted)] text-center">
                  Scanning for active Encodal sessions...
                </div>
              ) : (
                <div className="space-y-2">
                  {peers.map((peer) => (
                    <div
                      key={peer.id}
                      className="flex items-center justify-between p-3 rounded-xl bg-[var(--encodal-bg)] border border-[var(--encodal-outline-variant)]"
                    >
                      <div className="flex items-center gap-3 min-w-0">
                        <div className="w-9 h-9 rounded-xl bg-[var(--encodal-primary)]/15 text-[var(--encodal-primary)] flex items-center justify-center shrink-0">
                          <Smartphone className="w-4 h-4" />
                        </div>
                        <div className="min-w-0">
                          <div className="font-semibold text-sm truncate">{peer.name}</div>
                          <div className="text-[11px] font-mono-tabular text-[var(--encodal-text-muted)]">
                            PIN: {peer.pin} • Port {peer.port}
                          </div>
                        </div>
                      </div>
                      <button
                        type="button"
                        onClick={() => void sendSelectedToPeer(peer.host, peer.port, peer.pin, peer.name)}
                        className="px-3.5 py-2 rounded-xl text-xs font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] flex items-center gap-1.5 shrink-0"
                      >
                        <Send className="w-3.5 h-3.5" />
                        Send
                      </button>
                    </div>
                  ))}
                </div>
              )}
            </div>

            {/* Step 3: Connect via QR Payload or Manual Peer ID + PIN */}
            <div className="rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-4 space-y-3">
              <h2 className="font-display font-bold text-base flex items-center gap-2">
                <QrCode className="w-4 h-4 text-[var(--encodal-primary)]" />
                Connect via QR Link or PIN
              </h2>
              <div className="flex gap-2">
                <input
                  type="text"
                  value={qrInput}
                  onChange={(e) => setQrInput(e.target.value)}
                  placeholder="Paste encodal://transfer?host=...&pin=..."
                  className="flex-1 rounded-xl border border-[var(--encodal-outline)] bg-[var(--encodal-bg)] px-3 py-2 text-xs font-mono-tabular outline-none"
                />
                <button
                  type="button"
                  onClick={() => {
                    const parsed = connectByQrPayload(qrInput);
                    if (!parsed) {
                      showMessage('Invalid Encodal QR payload');
                      return;
                    }
                    setManualHost(parsed.host);
                    setManualPin(parsed.pin);
                    void sendSelectedToPeer(parsed.host, parsed.port, parsed.pin, 'QR Receiver');
                  }}
                  className="px-3.5 py-2 rounded-xl text-xs font-bold bg-[var(--encodal-surface-elevated)] border border-[var(--encodal-outline)]"
                >
                  Parse & Send
                </button>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-3 gap-2">
                <input
                  type="text"
                  value={manualHost}
                  onChange={(e) => setManualHost(e.target.value)}
                  placeholder="Receiver Peer ID"
                  className="rounded-xl border border-[var(--encodal-outline)] bg-[var(--encodal-bg)] px-3 py-2 text-xs font-mono-tabular outline-none"
                />
                <input
                  type="text"
                  value={manualPin}
                  onChange={(e) => setManualPin(e.target.value)}
                  placeholder="4-digit PIN"
                  className="rounded-xl border border-[var(--encodal-outline)] bg-[var(--encodal-bg)] px-3 py-2 text-xs font-mono-tabular outline-none"
                />
                <button
                  type="button"
                  disabled={!manualHost.trim() || !manualPin.trim()}
                  onClick={() => void sendSelectedToPeer(manualHost.trim(), 49200, manualPin.trim(), manualHost.trim())}
                  className="py-2 px-4 rounded-xl text-xs font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)] disabled:opacity-40"
                >
                  Send to Peer
                </button>
              </div>
            </div>
          </div>
        )}

        {tab === 'receive' && (
          <div className="max-w-md mx-auto rounded-3xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline)] p-6 text-center space-y-4">
            <h2 className="font-display text-lg font-bold">Ready to Receive Files</h2>
            <p className="text-xs text-[var(--encodal-text-muted)]">
              Scan or copy this Encodal Share code from the sender tab to beam files directly into your library.
            </p>
            <div className="inline-block p-4 rounded-2xl bg-white shadow-md">
              <QRCodeSVG value={qrPayload} size={184} level="M" />
            </div>
            <div className="grid grid-cols-2 gap-3 text-left">
              <div className="p-3 rounded-xl bg-[var(--encodal-bg)] border border-[var(--encodal-outline-variant)]">
                <div className="text-[10px] uppercase font-bold text-[var(--encodal-text-muted)]">Peer ID</div>
                <div className="text-sm font-mono-tabular font-bold truncate">{localPeerId}</div>
              </div>
              <div className="p-3 rounded-xl bg-[var(--encodal-bg)] border border-[var(--encodal-outline-variant)]">
                <div className="text-[10px] uppercase font-bold text-[var(--encodal-text-muted)]">Transfer PIN</div>
                <div className="text-sm font-mono-tabular font-bold text-[var(--encodal-primary)]">{localPin}</div>
              </div>
            </div>
            <button
              type="button"
              onClick={() => {
                void navigator.clipboard?.writeText(qrPayload);
                showMessage('Copied Encodal QR link to clipboard');
              }}
              className="w-full py-2.5 rounded-xl text-xs font-bold bg-[var(--encodal-surface-elevated)] border border-[var(--encodal-outline)]"
            >
              Copy Share URI
            </button>
          </div>
        )}

        {tab === 'history' && (
          <div className="space-y-3">
            <div className="flex items-center justify-between">
              <span className="text-xs font-bold uppercase tracking-wider text-[var(--encodal-text-muted)]">
                Transfer Log ({transferHistory.length})
              </span>
              {transferHistory.length > 0 && (
                <button
                  type="button"
                  onClick={clearTransferHistory}
                  className="text-xs font-semibold text-rose-500 flex items-center gap-1"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                  Clear
                </button>
              )}
            </div>

            {transferHistory.length === 0 ? (
              <div className="py-14 text-center text-sm text-[var(--encodal-text-muted)]">No transfers recorded yet.</div>
            ) : (
              transferHistory.map((item) => (
                <div
                  key={item.id}
                  className="flex items-center gap-3 p-3.5 rounded-2xl bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)]"
                >
                  <div
                    className={`w-10 h-10 rounded-xl flex items-center justify-center shrink-0 ${
                      item.direction === 'SENT'
                        ? 'bg-[#0084FF]/15 text-[#0084FF]'
                        : 'bg-emerald-500/15 text-emerald-500'
                    }`}
                  >
                    {item.direction === 'SENT' ? (
                      <ArrowUpRight className="w-5 h-5" />
                    ) : (
                      <ArrowDownLeft className="w-5 h-5" />
                    )}
                  </div>
                  <div className="flex-1 min-w-0">
                    <h4 className="font-semibold text-sm truncate">{item.fileName}</h4>
                    <p className="text-xs text-[var(--encodal-text-muted)]">
                      {item.direction === 'SENT' ? 'To' : 'From'} {item.deviceName} • {formatFileSize(item.sizeBytes)}
                    </p>
                  </div>
                  <span className="text-[11px] font-mono-tabular text-[var(--encodal-text-muted)]">
                    {new Date(item.timestamp).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                  </span>
                </div>
              ))
            )}
          </div>
        )}
      </div>
    </div>
  );
};
