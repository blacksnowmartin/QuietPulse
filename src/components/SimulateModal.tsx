import { useState } from 'react';
import { Send, X } from 'lucide-react';
import { SAMPLE_SIMULATIONS } from '../seedData';
import { NotificationPayload } from '../types';

interface SimulateModalProps {
  onClose: () => void;
  onDispatch: (payload: NotificationPayload) => void;
}

export function SimulateModal({ onClose, onDispatch }: SimulateModalProps) {
  const [packageName, setPackageName] = useState(SAMPLE_SIMULATIONS[0].packageName);
  const [appName, setAppName] = useState(SAMPLE_SIMULATIONS[0].appName);
  const [title, setTitle] = useState(SAMPLE_SIMULATIONS[0].title);
  const [body, setBody] = useState(SAMPLE_SIMULATIONS[0].body);
  const [category, setCategory] = useState(SAMPLE_SIMULATIONS[0].category);
  const [channelId, setChannelId] = useState(SAMPLE_SIMULATIONS[0].channelId);

  const applyPreset = (preset: (typeof SAMPLE_SIMULATIONS)[number]) => {
    setPackageName(preset.packageName);
    setAppName(preset.appName);
    setTitle(preset.title);
    setBody(preset.body);
    setCategory(preset.category);
    setChannelId(preset.channelId);
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    onDispatch({
      packageName: packageName.trim() || 'com.example.app',
      appName: appName.trim() || 'App',
      title: title.trim() || 'Notification',
      body: body.trim(),
      category: category.trim(),
      channelId: channelId.trim(),
      timestampMillis: Date.now(),
    });
    onClose();
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 backdrop-blur-sm p-4">
      <div className="w-full max-w-lg bg-[#13151B] border border-white/[0.1] rounded-3xl shadow-2xl overflow-hidden">
        <div className="px-6 py-4 border-b border-white/[0.08] flex items-center justify-between">
          <div>
            <h2 className="text-lg font-semibold text-[#F1F2F4]">Simulate Incoming Notification</h2>
            <p className="text-xs text-[#9CA3AF]">
              Dispatches through QuietPulseNotificationListenerService and active rules
            </p>
          </div>
          <button
            onClick={onClose}
            className="min-h-[40px] min-w-[40px] flex items-center justify-center rounded-xl text-[#9CA3AF] hover:text-[#F1F2F4]"
            aria-label="Close simulator"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="p-6 space-y-4">
          <div className="flex flex-wrap gap-2">
            {SAMPLE_SIMULATIONS.map((preset) => (
              <button
                key={preset.label}
                type="button"
                onClick={() => applyPreset(preset)}
                className="px-3 py-1.5 rounded-lg bg-[#1A1D26] hover:bg-[#232734] border border-white/[0.08] text-xs font-medium text-[#E5E7EB]"
              >
                {preset.label}
              </button>
            ))}
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs text-[#9CA3AF] mb-1">App Name</label>
              <input
                type="text"
                value={appName}
                onChange={(e) => setAppName(e.target.value)}
                className="w-full px-3 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm text-[#F1F2F4]"
              />
            </div>
            <div>
              <label className="block text-xs text-[#9CA3AF] mb-1">Package Name</label>
              <input
                type="text"
                value={packageName}
                onChange={(e) => setPackageName(e.target.value)}
                className="w-full px-3 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm font-mono-tnum text-[#F1F2F4]"
              />
            </div>
          </div>

          <div>
            <label className="block text-xs text-[#9CA3AF] mb-1">EXTRA_TITLE</label>
            <input
              type="text"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              className="w-full px-3 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm text-[#F1F2F4]"
            />
          </div>

          <div>
            <label className="block text-xs text-[#9CA3AF] mb-1">EXTRA_BIG_TEXT / EXTRA_TEXT</label>
            <textarea
              rows={2}
              value={body}
              onChange={(e) => setBody(e.target.value)}
              className="w-full px-3 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm text-[#F1F2F4]"
            />
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs text-[#9CA3AF] mb-1">Category</label>
              <input
                type="text"
                value={category}
                onChange={(e) => setCategory(e.target.value)}
                className="w-full px-3 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm text-[#F1F2F4]"
              />
            </div>
            <div>
              <label className="block text-xs text-[#9CA3AF] mb-1">Channel ID</label>
              <input
                type="text"
                value={channelId}
                onChange={(e) => setChannelId(e.target.value)}
                className="w-full px-3 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm text-[#F1F2F4]"
              />
            </div>
          </div>

          <button
            type="submit"
            className="w-full py-2.5 px-4 rounded-xl bg-amber-500 hover:bg-amber-400 text-sm font-semibold text-[#291800] flex items-center justify-center gap-2 transition-colors"
          >
            <Send className="w-4 h-4" />
            Post StatusBarNotification
          </button>
        </form>
      </div>
    </div>
  );
}
