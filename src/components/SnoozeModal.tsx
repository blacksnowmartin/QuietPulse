import { useState } from 'react';
import { Clock, X } from 'lucide-react';

interface SnoozeModalProps {
  title: string;
  onClose: () => void;
  onSelectWakeUp: (wakeUpAtMillis: number) => void;
}

export function SnoozeModal({ title, onClose, onSelectWakeUp }: SnoozeModalProps) {
  const [showCustom, setShowCustom] = useState(false);
  const [customDate, setCustomDate] = useState(() => {
    const d = new Date();
    return d.toISOString().slice(0, 10);
  });
  const [customTime, setCustomTime] = useState('09:00');

  const presets = [
    {
      label: '15 min',
      compute: () => Date.now() + 15 * 60_000,
    },
    {
      label: '1 hour',
      compute: () => Date.now() + 60 * 60_000,
    },
    {
      label: 'Tonight at 8:00 PM',
      compute: () => {
        const target = new Date();
        target.setHours(20, 0, 0, 0);
        if (target.getTime() <= Date.now() + 5 * 60_000) {
          target.setDate(target.getDate() + 1);
        }
        return target.getTime();
      },
    },
    {
      label: 'Tomorrow at 8:00 AM',
      compute: () => {
        const target = new Date();
        target.setDate(target.getDate() + 1);
        target.setHours(8, 0, 0, 0);
        return target.getTime();
      },
    },
  ];

  const handleCustomSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const candidate = new Date(`${customDate}T${customTime}:00`).getTime();
    if (!Number.isNaN(candidate) && candidate > Date.now()) {
      onSelectWakeUp(candidate);
      onClose();
    } else {
      onSelectWakeUp(Date.now() + 60 * 60_000);
      onClose();
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-end sm:items-center justify-center bg-black/70 backdrop-blur-sm p-4">
      <div className="w-full max-w-md bg-[#13151B] border border-white/[0.1] rounded-3xl p-6 space-y-4">
        <div className="flex items-start justify-between gap-4">
          <div>
            <h3 className="text-lg font-semibold text-[#F1F2F4]">Snooze Notification</h3>
            <p className="text-xs text-[#9CA3AF] mt-0.5 truncate max-w-[280px]">{title}</p>
          </div>
          <button
            onClick={onClose}
            className="min-h-[40px] min-w-[40px] flex items-center justify-center rounded-xl text-[#9CA3AF] hover:text-[#F1F2F4]"
            aria-label="Close snooze modal"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {!showCustom ? (
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
            {presets.map((preset) => (
              <button
                key={preset.label}
                onClick={() => {
                  onSelectWakeUp(preset.compute());
                  onClose();
                }}
                className="flex items-center gap-2.5 px-4 py-3 rounded-xl bg-[#1A1D26] hover:bg-[#232734] border border-white/[0.08] text-sm font-medium text-[#F1F2F4] transition-colors text-left"
              >
                <Clock className="w-4 h-4 text-amber-400 shrink-0" />
                <span>{preset.label}</span>
              </button>
            ))}
            <button
              onClick={() => setShowCustom(true)}
              className="sm:col-span-2 px-4 py-3 rounded-xl bg-amber-500/15 hover:bg-amber-500/25 border border-amber-500/30 text-sm font-medium text-amber-300 transition-colors"
            >
              Custom Date & Time
            </button>
          </div>
        ) : (
          <form onSubmit={handleCustomSubmit} className="space-y-3">
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-xs text-[#9CA3AF] mb-1">Date</label>
                <input
                  type="date"
                  value={customDate}
                  onChange={(e) => setCustomDate(e.target.value)}
                  className="w-full px-3 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm font-mono-tnum text-[#F1F2F4]"
                />
              </div>
              <div>
                <label className="block text-xs text-[#9CA3AF] mb-1">Time</label>
                <input
                  type="time"
                  value={customTime}
                  onChange={(e) => setCustomTime(e.target.value)}
                  className="w-full px-3 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm font-mono-tnum text-[#F1F2F4]"
                />
              </div>
            </div>
            <div className="flex gap-3 pt-1">
              <button
                type="button"
                onClick={() => setShowCustom(false)}
                className="flex-1 py-2.5 px-4 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm text-[#E5E7EB]"
              >
                Back
              </button>
              <button
                type="submit"
                className="flex-1 py-2.5 px-4 rounded-xl bg-amber-500 text-sm font-semibold text-[#291800]"
              >
                Schedule Snooze
              </button>
            </div>
          </form>
        )}
      </div>
    </div>
  );
}
