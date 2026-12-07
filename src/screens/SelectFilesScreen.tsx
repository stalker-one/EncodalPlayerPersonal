import React, { useMemo, useState } from 'react';
import { Check } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { ScreenTopBar } from '../components/MediaDialogs';
import { MediaThumb } from '../components/MediaThumb';
import { formatFileSize } from '../utils/format';

type PickerTab = 'recent' | 'files' | 'videos' | 'photos' | 'music';

export const SelectFilesScreen: React.FC = () => {
  const { entries, selectedTransferIds, toggleTransferSelection, setSelectedTransferIds, goBack } = useApp();
  const [tab, setTab] = useState<PickerTab>('recent');

  const items = useMemo(() => {
    const local = entries.filter((e) => !e.isStream);
    if (tab === 'videos') return local.filter((e) => !e.isAudioOnly && !e.isImage);
    if (tab === 'photos') return local.filter((e) => e.isImage);
    if (tab === 'music') return local.filter((e) => e.isAudioOnly);
    if (tab === 'files') return [...local].sort((a, b) => a.title.localeCompare(b.title));
    return [...local].sort((a, b) => b.addedAt - a.addedAt);
  }, [entries, tab]);

  return (
    <div className="h-full flex flex-col">
      <ScreenTopBar
        title="Select Media to Send"
        subtitle={`${selectedTransferIds.length} selected`}
        onBack={goBack}
        actions={
          <button
            type="button"
            onClick={goBack}
            className="px-4 py-1.5 rounded-xl text-xs font-bold bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)]"
          >
            Done ({selectedTransferIds.length})
          </button>
        }
      />

      <div className="px-4 py-3 border-b border-[var(--encodal-outline-variant)] flex items-center justify-between gap-2 overflow-x-auto">
        <div className="flex gap-1.5">
          {(
            [
              ['recent', 'Recent'],
              ['files', 'Files'],
              ['videos', 'Videos'],
              ['photos', 'Photos'],
              ['music', 'Music'],
            ] as Array<[PickerTab, string]>
          ).map(([key, label]) => (
            <button
              key={key}
              type="button"
              onClick={() => setTab(key)}
              className={`px-3 py-1.5 rounded-xl text-xs font-semibold ${
                tab === key
                  ? 'bg-[var(--encodal-primary)] text-[var(--encodal-on-primary)]'
                  : 'bg-[var(--encodal-surface)] border border-[var(--encodal-outline-variant)]'
              }`}
            >
              {label}
            </button>
          ))}
        </div>

        <button
          type="button"
          onClick={() => {
            const allSelected = items.length > 0 && items.every((i) => selectedTransferIds.includes(i.id));
            if (allSelected) {
              setSelectedTransferIds([]);
            } else {
              setSelectedTransferIds(items.map((i) => i.id));
            }
          }}
          className="text-xs font-bold text-[var(--encodal-primary)] shrink-0 px-2"
        >
          Toggle All
        </button>
      </div>

      <div className="flex-1 overflow-y-auto p-4 space-y-2">
        {items.length === 0 ? (
          <div className="py-16 text-center text-sm text-[var(--encodal-text-muted)]">
            No local files in this category.
          </div>
        ) : (
          items.map((entry) => {
            const selected = selectedTransferIds.includes(entry.id);
            return (
              <div
                key={entry.id}
                onClick={() => toggleTransferSelection(entry.id)}
                className={`flex items-center gap-3 p-2.5 rounded-2xl border cursor-pointer transition ${
                  selected
                    ? 'bg-[var(--encodal-primary)]/12 border-[var(--encodal-primary)]'
                    : 'bg-[var(--encodal-surface)] border-[var(--encodal-outline-variant)]'
                }`}
              >
                <div
                  className={`w-5 h-5 rounded-md border flex items-center justify-center shrink-0 ${
                    selected
                      ? 'bg-[var(--encodal-primary)] border-transparent text-[var(--encodal-on-primary)]'
                      : 'border-[var(--encodal-outline)]'
                  }`}
                >
                  {selected && <Check className="w-3.5 h-3.5" />}
                </div>
                <MediaThumb entry={entry} className="w-16 h-12" />
                <div className="flex-1 min-w-0">
                  <div className="text-sm font-semibold truncate">{entry.title}</div>
                  <div className="text-xs text-[var(--encodal-text-muted)]">
                    {entry.folderName}
                    {entry.fileSizeBytes > 0 ? ` • ${formatFileSize(entry.fileSizeBytes)}` : ''}
                  </div>
                </div>
              </div>
            );
          })
        )}
      </div>
    </div>
  );
};
