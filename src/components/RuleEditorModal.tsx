import { useState } from 'react';
import { X } from 'lucide-react';
import { BatchSchedule, LogicalOperator, NotificationRule, RuleAction } from '../types';
import { formatActionLabel } from '../ruleEngine';

interface RuleEditorModalProps {
  initialRule: NotificationRule;
  schedules: BatchSchedule[];
  onClose: () => void;
  onSave: (rule: NotificationRule) => void;
}

const DAY_LABELS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
const ALL_ACTIONS: RuleAction[] = [
  'ALLOW_IMMEDIATELY',
  'BATCH_INTO_DIGEST',
  'AUTO_SNOOZE',
  'MUTE_SILENTLY',
  'DISMISS',
];

export function RuleEditorModal({
  initialRule,
  schedules,
  onClose,
  onSave,
}: RuleEditorModalProps) {
  const [name, setName] = useState(initialRule.name);
  const [operator, setOperator] = useState<LogicalOperator>(initialRule.operator);
  const [packageNamesCsv, setPackageNamesCsv] = useState(initialRule.packageNamesCsv);
  const [titleKeywordsCsv, setTitleKeywordsCsv] = useState(initialRule.titleKeywordsCsv);
  const [bodyKeywordsCsv, setBodyKeywordsCsv] = useState(initialRule.bodyKeywordsCsv);
  const [isRegex, setIsRegex] = useState(initialRule.isRegex);
  const [channelsCsv, setChannelsCsv] = useState(initialRule.channelsCsv);
  const [categoriesCsv, setCategoriesCsv] = useState(initialRule.categoriesCsv);
  const [useTimeWindow, setUseTimeWindow] = useState(initialRule.startTimeMinutes !== null);
  const [startHour, setStartHour] = useState(
    initialRule.startTimeMinutes !== null ? Math.floor(initialRule.startTimeMinutes / 60) : 22
  );
  const [endHour, setEndHour] = useState(
    initialRule.endTimeMinutes !== null ? Math.floor(initialRule.endTimeMinutes / 60) : 7
  );
  const [daysOfWeek, setDaysOfWeek] = useState<number[]>(
    initialRule.daysOfWeek.length > 0 ? initialRule.daysOfWeek : [1, 2, 3, 4, 5, 6, 7]
  );
  const [action, setAction] = useState<RuleAction>(initialRule.action);
  const [targetDigestId, setTargetDigestId] = useState<string | null>(
    initialRule.targetDigestId ?? schedules[0]?.id ?? null
  );
  const [snoozeDurationMinutes, setSnoozeDurationMinutes] = useState(
    initialRule.snoozeDurationMinutes || 60
  );

  const toggleDay = (dayNum: number) => {
    setDaysOfWeek((prev) =>
      prev.includes(dayNum) ? prev.filter((d) => d !== dayNum) : [...prev, dayNum].sort()
    );
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    onSave({
      ...initialRule,
      name: name.trim() || 'Untitled Rule',
      operator,
      packageNamesCsv,
      titleKeywordsCsv,
      bodyKeywordsCsv,
      isRegex,
      channelsCsv,
      categoriesCsv,
      startTimeMinutes: useTimeWindow ? startHour * 60 : null,
      endTimeMinutes: useTimeWindow ? endHour * 60 : null,
      daysOfWeek: daysOfWeek.length > 0 ? daysOfWeek : [1, 2, 3, 4, 5, 6, 7],
      action,
      targetDigestId: action === 'BATCH_INTO_DIGEST' ? targetDigestId : null,
      snoozeDurationMinutes,
    });
    onClose();
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 backdrop-blur-sm p-4">
      <div className="w-full max-w-xl bg-[#13151B] border border-white/[0.1] rounded-3xl shadow-2xl overflow-hidden flex flex-col max-h-[90vh]">
        <div className="px-6 py-4 border-b border-white/[0.08] flex items-center justify-between">
          <h2 className="text-lg font-semibold text-[#F1F2F4]">
            {initialRule.id.startsWith('new-') ? 'Create Notification Rule' : 'Edit Rule'}
          </h2>
          <button
            onClick={onClose}
            className="min-h-[40px] min-w-[40px] flex items-center justify-center rounded-xl text-[#9CA3AF] hover:text-[#F1F2F4] hover:bg-white/[0.05] transition-colors"
            aria-label="Close modal"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="p-6 space-y-4 overflow-y-auto">
          <div>
            <label className="block text-xs font-medium text-[#9CA3AF] mb-1.5">Rule name</label>
            <input
              type="text"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="e.g. Batch Work Chat"
              className="w-full px-3.5 py-2.5 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm text-[#F1F2F4] focus:outline-none focus:border-amber-500/60"
            />
          </div>

          <div className="flex items-center justify-between gap-4">
            <span className="text-sm font-medium text-[#E5E7EB]">Condition logic</span>
            <div className="inline-flex p-1 rounded-xl bg-[#1A1D26] border border-white/[0.08]">
              {(['AND', 'OR'] as LogicalOperator[]).map((op) => (
                <button
                  key={op}
                  type="button"
                  onClick={() => setOperator(op)}
                  className={`px-4 py-1.5 rounded-lg text-xs font-semibold transition-colors ${
                    operator === op
                      ? 'bg-amber-500 text-[#291800]'
                      : 'text-[#9CA3AF] hover:text-[#F1F2F4]'
                  }`}
                >
                  {op}
                </button>
              ))}
            </div>
          </div>

          <div>
            <label className="block text-xs font-medium text-[#9CA3AF] mb-1.5">
              Source app packages (comma-separated)
            </label>
            <input
              type="text"
              value={packageNamesCsv}
              onChange={(e) => setPackageNamesCsv(e.target.value)}
              placeholder="com.Slack, com.whatsapp"
              className="w-full px-3.5 py-2.5 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm font-mono-tnum text-[#F1F2F4] focus:outline-none focus:border-amber-500/60"
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium text-[#9CA3AF] mb-1.5">
                Title / sender keywords
              </label>
              <input
                type="text"
                value={titleKeywordsCsv}
                onChange={(e) => setTitleKeywordsCsv(e.target.value)}
                placeholder="flash sale, alert"
                className="w-full px-3.5 py-2.5 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm text-[#F1F2F4] focus:outline-none focus:border-amber-500/60"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-[#9CA3AF] mb-1.5">
                Body keywords or regex
              </label>
              <input
                type="text"
                value={bodyKeywordsCsv}
                onChange={(e) => setBodyKeywordsCsv(e.target.value)}
                placeholder="\b\d{6}\b, verification"
                className="w-full px-3.5 py-2.5 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm text-[#F1F2F4] focus:outline-none focus:border-amber-500/60"
              />
            </div>
          </div>

          <div className="flex items-center justify-between py-1">
            <div>
              <p className="text-sm font-medium text-[#E5E7EB]">Enable regex matching</p>
              <p className="text-xs text-[#9CA3AF]">
                Evaluate title and body patterns as regular expressions
              </p>
            </div>
            <button
              type="button"
              onClick={() => setIsRegex((v) => !v)}
              className={`w-12 h-7 rounded-full transition-colors p-1 ${
                isRegex ? 'bg-amber-500' : 'bg-[#232734]'
              }`}
              aria-pressed={isRegex}
            >
              <span
                className={`block w-5 h-5 rounded-full bg-white transition-transform ${
                  isRegex ? 'translate-x-5' : 'translate-x-0'
                }`}
              />
            </button>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium text-[#9CA3AF] mb-1.5">
                Channel IDs
              </label>
              <input
                type="text"
                value={channelsCsv}
                onChange={(e) => setChannelsCsv(e.target.value)}
                placeholder="mentions, promotions"
                className="w-full px-3.5 py-2.5 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm text-[#F1F2F4] focus:outline-none focus:border-amber-500/60"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-[#9CA3AF] mb-1.5">
                Categories
              </label>
              <input
                type="text"
                value={categoriesCsv}
                onChange={(e) => setCategoriesCsv(e.target.value)}
                placeholder="msg, email, promo"
                className="w-full px-3.5 py-2.5 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm text-[#F1F2F4] focus:outline-none focus:border-amber-500/60"
              />
            </div>
          </div>

          <div className="space-y-3 pt-1">
            <div className="flex items-center justify-between">
              <span className="text-sm font-medium text-[#E5E7EB]">Restrict to time window</span>
              <button
                type="button"
                onClick={() => setUseTimeWindow((v) => !v)}
                className={`w-12 h-7 rounded-full transition-colors p-1 ${
                  useTimeWindow ? 'bg-amber-500' : 'bg-[#232734]'
                }`}
                aria-pressed={useTimeWindow}
              >
                <span
                  className={`block w-5 h-5 rounded-full bg-white transition-transform ${
                    useTimeWindow ? 'translate-x-5' : 'translate-x-0'
                  }`}
                />
              </button>
            </div>
            {useTimeWindow && (
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs text-[#9CA3AF] mb-1">Start hour (0-23)</label>
                  <input
                    type="number"
                    min={0}
                    max={23}
                    value={startHour}
                    onChange={(e) => setStartHour(Math.max(0, Math.min(23, Number(e.target.value) || 0)))}
                    className="w-full px-3 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm font-mono-tnum text-[#F1F2F4]"
                  />
                </div>
                <div>
                  <label className="block text-xs text-[#9CA3AF] mb-1">End hour (0-23)</label>
                  <input
                    type="number"
                    min={0}
                    max={23}
                    value={endHour}
                    onChange={(e) => setEndHour(Math.max(0, Math.min(23, Number(e.target.value) || 0)))}
                    className="w-full px-3 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm font-mono-tnum text-[#F1F2F4]"
                  />
                </div>
              </div>
            )}
          </div>

          <div>
            <span className="block text-xs font-medium text-[#9CA3AF] mb-2">Active days</span>
            <div className="flex flex-wrap gap-1.5">
              {DAY_LABELS.map((label, idx) => {
                const dayNum = idx + 1;
                const active = daysOfWeek.includes(dayNum);
                return (
                  <button
                    key={label}
                    type="button"
                    onClick={() => toggleDay(dayNum)}
                    className={`px-3 py-1.5 rounded-lg text-xs font-medium transition-colors ${
                      active
                        ? 'bg-amber-500/20 text-amber-300 border border-amber-500/40'
                        : 'bg-[#1A1D26] text-[#9CA3AF] border border-white/[0.08]'
                    }`}
                  >
                    {label}
                  </button>
                );
              })}
            </div>
          </div>

          <div>
            <span className="block text-xs font-medium text-[#9CA3AF] mb-2">Action when matched</span>
            <div className="flex flex-wrap gap-2">
              {ALL_ACTIONS.map((cand) => (
                <button
                  key={cand}
                  type="button"
                  onClick={() => setAction(cand)}
                  className={`px-3 py-2 rounded-xl text-xs font-medium transition-colors ${
                    action === cand
                      ? 'bg-amber-500 text-[#291800]'
                      : 'bg-[#1A1D26] text-[#D1D5DB] border border-white/[0.08] hover:border-white/[0.16]'
                  }`}
                >
                  {formatActionLabel(cand)}
                </button>
              ))}
            </div>
          </div>

          {action === 'BATCH_INTO_DIGEST' && schedules.length > 0 && (
            <div>
              <span className="block text-xs font-medium text-[#9CA3AF] mb-2">
                Target digest schedule
              </span>
              <div className="flex flex-wrap gap-2">
                {schedules.map((sched) => (
                  <button
                    key={sched.id}
                    type="button"
                    onClick={() => setTargetDigestId(sched.id)}
                    className={`px-3 py-2 rounded-xl text-xs font-medium transition-colors ${
                      targetDigestId === sched.id
                        ? 'bg-amber-500/20 text-amber-300 border border-amber-500/40'
                        : 'bg-[#1A1D26] text-[#D1D5DB] border border-white/[0.08]'
                    }`}
                  >
                    {sched.name}
                  </button>
                ))}
              </div>
            </div>
          )}

          {action === 'AUTO_SNOOZE' && (
            <div>
              <span className="block text-xs font-medium text-[#9CA3AF] mb-2">
                Auto-snooze duration
              </span>
              <div className="flex flex-wrap gap-2">
                {[15, 60, 240, 720].map((mins) => (
                  <button
                    key={mins}
                    type="button"
                    onClick={() => setSnoozeDurationMinutes(mins)}
                    className={`px-3 py-2 rounded-xl text-xs font-medium font-mono-tnum transition-colors ${
                      snoozeDurationMinutes === mins
                        ? 'bg-amber-500/20 text-amber-300 border border-amber-500/40'
                        : 'bg-[#1A1D26] text-[#D1D5DB] border border-white/[0.08]'
                    }`}
                  >
                    {mins >= 60 ? `${mins / 60}h` : `${mins}m`}
                  </button>
                ))}
              </div>
            </div>
          )}

          <div className="pt-2 flex items-center gap-3">
            <button
              type="button"
              onClick={onClose}
              className="flex-1 py-2.5 px-4 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm font-medium text-[#E5E7EB] hover:bg-[#232734] transition-colors"
            >
              Cancel
            </button>
            <button
              type="submit"
              className="flex-1 py-2.5 px-4 rounded-xl bg-amber-500 hover:bg-amber-400 text-sm font-semibold text-[#291800] transition-colors"
            >
              Save Rule
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
