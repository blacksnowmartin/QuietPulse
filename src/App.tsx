import { useEffect, useMemo, useState } from 'react';
import {
  Archive,
  ArrowDown,
  ArrowUp,
  BellOff,
  Clock,
  FlaskConical,
  Inbox,
  Plus,
  RotateCcw,
  Shield,
  SlidersHorizontal,
  Sparkles,
  Trash2,
} from 'lucide-react';
import { AndroidSourceView } from './components/AndroidSourceView';
import { PermissionsPanel } from './components/PermissionsPanel';
import { RuleEditorModal } from './components/RuleEditorModal';
import { SimulateModal } from './components/SimulateModal';
import { SnoozeModal } from './components/SnoozeModal';
import {
  computeNextDigestTrigger,
  evaluateRules,
  formatActionLabel,
  formatCountdown,
  formatDaysLabel,
  formatTimeOfDay,
} from './ruleEngine';
import {
  createSeedBatched,
  createSeedLogs,
  createSeedSnoozes,
  DEFAULT_RULES,
  DEFAULT_SCHEDULES,
} from './seedData';
import {
  AppTab,
  BatchSchedule,
  BatchedNotification,
  NotificationLogItem,
  NotificationPayload,
  NotificationRule,
  PermissionChecklistState,
  SnoozedItem,
  StudioView,
} from './types';

function formatClockTime(millis: number): string {
  return new Date(millis).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
}

export default function App() {
  const [studioView, setStudioView] = useState<StudioView>('emulator');
  const [activeTab, setActiveTab] = useState<AppTab>('today');
  const [filteringActive, setFilteringActive] = useState(true);
  const [debugSeedEnabled, setDebugSeedEnabled] = useState(true);

  const [rules, setRules] = useState<NotificationRule[]>(DEFAULT_RULES);
  const [schedules, setSchedules] = useState<BatchSchedule[]>(DEFAULT_SCHEDULES);
  const [logs, setLogs] = useState<NotificationLogItem[]>(() => createSeedLogs());
  const [snoozed, setSnoozed] = useState<SnoozedItem[]>(() => createSeedSnoozes());
  const [batched, setBatched] = useState<BatchedNotification[]>(() => createSeedBatched());

  const [permissions, setPermissions] = useState<PermissionChecklistState>({
    notificationListenerGranted: true,
    postNotificationsGranted: true,
    exactAlarmGranted: true,
    batteryOptimizationExempt: false,
  });

  const [nowMillis, setNowMillis] = useState(() => Date.now());
  const [editingRule, setEditingRule] = useState<NotificationRule | null>(null);
  const [snoozeTarget, setSnoozeTarget] = useState<NotificationLogItem | null>(null);
  const [showSimulateModal, setShowSimulateModal] = useState(false);
  const [lastSimulationNotice, setLastSimulationNotice] = useState<string | null>(null);

  // Live Rule Tester Sandbox state
  const [sandboxPkg, setSandboxPkg] = useState('com.Slack');
  const [sandboxTitle, setSandboxTitle] = useState('#engineering');
  const [sandboxBody, setSandboxBody] = useState('Deployment #412 succeeded on staging');
  const [sandboxChannel, setSandboxChannel] = useState('mentions');
  const [sandboxCategory, setSandboxCategory] = useState('msg');

  useEffect(() => {
    const interval = setInterval(() => setNowMillis(Date.now()), 1000);
    return () => clearInterval(interval);
  }, []);

  const nextDigest = useMemo(() => {
    const candidates = schedules
      .filter((s) => s.enabled)
      .map((s) => ({ schedule: s, triggerAt: computeNextDigestTrigger(s, nowMillis) }))
      .filter((c): c is { schedule: BatchSchedule; triggerAt: number } => c.triggerAt !== null)
      .sort((a, b) => a.triggerAt - b.triggerAt);
    return candidates[0] ?? null;
  }, [schedules, nowMillis]);

  const sandboxOutcome = useMemo(() => {
    return evaluateRules(
      {
        packageName: sandboxPkg,
        appName: sandboxPkg.split('.').pop() ?? sandboxPkg,
        title: sandboxTitle,
        body: sandboxBody,
        category: sandboxCategory,
        channelId: sandboxChannel,
        timestampMillis: nowMillis,
      },
      rules
    );
  }, [sandboxPkg, sandboxTitle, sandboxBody, sandboxCategory, sandboxChannel, rules, nowMillis]);

  const groupedBatched = useMemo(() => {
    const groups = new Map<string, BatchedNotification[]>();
    batched.forEach((item) => {
      const list = groups.get(item.appName) ?? [];
      list.push(item);
      groups.set(item.appName, list);
    });
    return Array.from(groups.entries());
  }, [batched]);

  const handleToggleSeedData = (enabled: boolean) => {
    setDebugSeedEnabled(enabled);
    if (enabled) {
      setLogs((prev) => [...createSeedLogs(), ...prev.filter((l) => !l.isSeedData)]);
      setSnoozed((prev) => [...createSeedSnoozes(), ...prev.filter((s) => !s.isSeedData)]);
      setBatched((prev) => [...createSeedBatched(), ...prev.filter((b) => !b.isSeedData)]);
    } else {
      setLogs((prev) => prev.filter((l) => !l.isSeedData));
      setSnoozed((prev) => prev.filter((s) => !s.isSeedData));
      setBatched((prev) => prev.filter((b) => !b.isSeedData));
    }
  };

  const handleSimulateNotification = (payload: NotificationPayload) => {
    if (!filteringActive) {
      setLogs((prev) => [
        {
          id: `log-${Date.now()}`,
          packageName: payload.packageName,
          appName: payload.appName,
          title: payload.title,
          body: payload.body,
          category: payload.category,
          channelId: payload.channelId,
          receivedAtMillis: payload.timestampMillis,
          matchedRuleId: null,
          matchedRuleName: 'Filtering Paused',
          actionTaken: 'ALLOW_IMMEDIATELY',
        },
        ...prev,
      ]);
      setLastSimulationNotice(`${payload.appName} allowed immediately (filtering paused)`);
      return;
    }

    const outcome = evaluateRules(payload, rules);
    const newLog: NotificationLogItem = {
      id: `log-${Date.now()}`,
      packageName: payload.packageName,
      appName: payload.appName,
      title: payload.title,
      body: payload.body,
      category: payload.category,
      channelId: payload.channelId,
      receivedAtMillis: payload.timestampMillis,
      matchedRuleId: outcome.matchedRuleId,
      matchedRuleName: outcome.matchedRuleName,
      actionTaken: outcome.action,
    };
    setLogs((prev) => [newLog, ...prev]);

    if (outcome.action === 'BATCH_INTO_DIGEST') {
      const targetId =
        outcome.targetDigestId && schedules.some((s) => s.id === outcome.targetDigestId && s.enabled)
          ? outcome.targetDigestId
          : schedules.find((s) => s.enabled)?.id ?? schedules[0]?.id ?? 'sched-midday';
      setBatched((prev) => [
        {
          id: `batch-${Date.now()}`,
          scheduleId: targetId,
          packageName: payload.packageName,
          appName: payload.appName,
          title: payload.title,
          body: payload.body,
          category: payload.category,
          channelId: payload.channelId,
          receivedAtMillis: payload.timestampMillis,
        },
        ...prev,
      ]);
    } else if (outcome.action === 'AUTO_SNOOZE') {
      const wakeUp = payload.timestampMillis + Math.max(5, outcome.snoozeDurationMinutes) * 60_000;
      setSnoozed((prev) =>
        [
          ...prev,
          {
            id: `snz-${Date.now()}`,
            packageName: payload.packageName,
            appName: payload.appName,
            title: payload.title,
            body: payload.body,
            category: payload.category,
            channelId: payload.channelId,
            originalTimestampMillis: payload.timestampMillis,
            wakeUpAtMillis: wakeUp,
          },
        ].sort((a, b) => a.wakeUpAtMillis - b.wakeUpAtMillis)
      );
    }

    setLastSimulationNotice(
      `${payload.appName}: ${formatActionLabel(outcome.action)}${
        outcome.matchedRuleName ? ` via "${outcome.matchedRuleName}"` : ''
      }`
    );
  };

  const handleSaveRule = (saved: NotificationRule) => {
    setRules((prev) => {
      const exists = prev.some((r) => r.id === saved.id);
      if (exists) {
        return prev.map((r) => (r.id === saved.id ? saved : r));
      }
      return [...prev, { ...saved, id: `rule-${Date.now()}`, priority: prev.length }];
    });
  };

  const handleMoveRule = (index: number, delta: number) => {
    const target = index + delta;
    if (target < 0 || target >= rules.length) return;
    const copy = [...rules];
    const [moved] = copy.splice(index, 1);
    copy.splice(target, 0, moved);
    setRules(copy.map((r, i) => ({ ...r, priority: i })));
  };

  const openNewRuleModal = (prefill?: Partial<NotificationRule>) => {
    setEditingRule({
      id: `new-${Date.now()}`,
      name: prefill?.name ?? '',
      enabled: true,
      priority: rules.length,
      operator: 'AND',
      packageNamesCsv: prefill?.packageNamesCsv ?? '',
      titleKeywordsCsv: prefill?.titleKeywordsCsv ?? '',
      bodyKeywordsCsv: prefill?.bodyKeywordsCsv ?? '',
      isRegex: false,
      channelsCsv: '',
      categoriesCsv: '',
      startTimeMinutes: null,
      endTimeMinutes: null,
      daysOfWeek: [1, 2, 3, 4, 5, 6, 7],
      action: 'BATCH_INTO_DIGEST',
      targetDigestId: schedules[0]?.id ?? null,
      snoozeDurationMinutes: 60,
    });
  };

  return (
    <div className="min-h-screen bg-[#0B0C10] text-[#F1F2F4] flex flex-col">
      {/* 3-Zone Top Bar */}
      <header className="border-b border-white/[0.08] bg-[#0B0C10]/95 backdrop-blur-md sticky top-0 z-30">
        <div className="max-w-7xl mx-auto px-6 h-16 flex items-center justify-between gap-8">
          <a
            href="#top"
            onClick={(e) => {
              e.preventDefault();
              setStudioView('emulator');
            }}
            className="font-display text-lg font-bold tracking-tight text-[#F1F2F4] whitespace-nowrap shrink-0"
          >
            QuietPulse
          </a>

          <nav className="hidden md:flex items-center gap-6 text-sm font-medium">
            {(
              [
                ['emulator', 'Interactive App'],
                ['sandbox', 'Rule Sandbox'],
                ['permissions', 'Permissions'],
                ['source', 'Android Source'],
              ] as Array<[StudioView, string]>
            ).map(([viewKey, label]) => (
              <button
                key={viewKey}
                onClick={() => setStudioView(viewKey)}
                className={`whitespace-nowrap shrink-0 py-1 border-b-2 transition-colors ${
                  studioView === viewKey
                    ? 'border-amber-500 text-[#F1F2F4]'
                    : 'border-transparent text-[#9CA3AF] hover:text-[#F1F2F4]'
                }`}
              >
                {label}
              </button>
            ))}
          </nav>

          <button
            onClick={() => setShowSimulateModal(true)}
            className="px-4 py-2 rounded-xl bg-amber-500 hover:bg-amber-400 text-[#291800] text-xs font-semibold transition-colors whitespace-nowrap shrink-0"
          >
            Simulate Notification
          </button>
        </div>

        {/* Mobile sub-nav */}
        <div className="flex md:hidden border-t border-white/[0.06] px-4 py-2 gap-2 overflow-x-auto">
          {(
            [
              ['emulator', 'App'],
              ['sandbox', 'Sandbox'],
              ['permissions', 'Permissions'],
              ['source', 'Kotlin Code'],
            ] as Array<[StudioView, string]>
          ).map(([viewKey, label]) => (
            <button
              key={viewKey}
              onClick={() => setStudioView(viewKey)}
              className={`px-3 py-1.5 rounded-lg text-xs font-medium whitespace-nowrap shrink-0 ${
                studioView === viewKey
                  ? 'bg-amber-500/20 text-amber-300'
                  : 'text-[#9CA3AF]'
              }`}
            >
              {label}
            </button>
          ))}
        </div>
      </header>

      <main className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 py-6">
        {lastSimulationNotice && (
          <div className="mb-5 px-4 py-2.5 rounded-xl bg-[#13151B] border border-amber-500/30 flex items-center justify-between gap-4">
            <span className="text-xs text-amber-200">{lastSimulationNotice}</span>
            <button
              onClick={() => setLastSimulationNotice(null)}
              className="text-xs text-[#9CA3AF] hover:text-[#F1F2F4]"
            >
              Dismiss
            </button>
          </div>
        )}

        {studioView === 'source' ? (
          <div className="space-y-4">
            <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-2">
              <div>
                <h1 className="text-2xl font-semibold tracking-tight text-[#F1F2F4]">
                  Kotlin & Jetpack Compose Project Source
                </h1>
                <p className="text-sm text-[#9CA3AF]">
                  Complete Room, DataStore, WorkManager, NotificationListenerService, Material 3 UI, and JUnit4 test files.
                </p>
              </div>
            </div>
            <AndroidSourceView />
          </div>
        ) : studioView === 'permissions' ? (
          <div className="max-w-3xl mx-auto">
            <PermissionsPanel
              permissions={permissions}
              onTogglePermission={(key) =>
                setPermissions((prev) => ({ ...prev, [key]: !prev[key] }))
              }
            />
          </div>
        ) : studioView === 'sandbox' ? (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
            <div className="lg:col-span-6 bg-[#13151B] border border-white/[0.08] rounded-2xl p-6 space-y-5">
              <div className="flex items-center justify-between gap-4">
                <div className="flex items-center gap-2.5">
                  <FlaskConical className="w-5 h-5 text-amber-400" />
                  <div>
                    <h1 className="text-lg font-semibold text-[#F1F2F4]">
                      Test Rule Sandbox
                    </h1>
                    <p className="text-xs text-[#9CA3AF]">
                      Paste sample StatusBarNotification fields to trace priority rule matching
                    </p>
                  </div>
                </div>
                <button
                  onClick={() => openNewRuleModal()}
                  className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-amber-500 text-[#291800] text-xs font-semibold whitespace-nowrap shrink-0"
                >
                  <Plus className="w-3.5 h-3.5" />
                  New Rule
                </button>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs text-[#9CA3AF] mb-1">Package Name</label>
                  <input
                    type="text"
                    value={sandboxPkg}
                    onChange={(e) => setSandboxPkg(e.target.value)}
                    className="w-full px-3.5 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm font-mono-tnum text-[#F1F2F4]"
                  />
                </div>
                <div>
                  <label className="block text-xs text-[#9CA3AF] mb-1">Title / Sender</label>
                  <input
                    type="text"
                    value={sandboxTitle}
                    onChange={(e) => setSandboxTitle(e.target.value)}
                    className="w-full px-3.5 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm text-[#F1F2F4]"
                  />
                </div>
              </div>

              <div>
                <label className="block text-xs text-[#9CA3AF] mb-1">
                  Notification Body (EXTRA_BIG_TEXT / EXTRA_TEXT)
                </label>
                <textarea
                  rows={3}
                  value={sandboxBody}
                  onChange={(e) => setSandboxBody(e.target.value)}
                  className="w-full px-3.5 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm text-[#F1F2F4]"
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs text-[#9CA3AF] mb-1">Channel ID</label>
                  <input
                    type="text"
                    value={sandboxChannel}
                    onChange={(e) => setSandboxChannel(e.target.value)}
                    className="w-full px-3.5 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm text-[#F1F2F4]"
                  />
                </div>
                <div>
                  <label className="block text-xs text-[#9CA3AF] mb-1">Category</label>
                  <input
                    type="text"
                    value={sandboxCategory}
                    onChange={(e) => setSandboxCategory(e.target.value)}
                    className="w-full px-3.5 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm text-[#F1F2F4]"
                  />
                </div>
              </div>

              <div className="p-4 rounded-xl bg-[#1A1D26] border border-amber-500/25 space-y-2">
                <div className="flex items-center justify-between gap-2">
                  <span className="text-sm font-semibold text-amber-300">
                    {sandboxOutcome.matchedRuleName
                      ? `Matched: ${sandboxOutcome.matchedRuleName}`
                      : 'No rule matched'}
                  </span>
                  <span className="text-xs font-medium text-[#F1F2F4]">
                    {formatActionLabel(sandboxOutcome.action)}
                  </span>
                </div>
                <div className="space-y-1">
                  {sandboxOutcome.conditionBreakdown.map((line, i) => (
                    <p key={i} className="text-xs font-mono-tnum text-[#9CA3AF]">
                      {line}
                    </p>
                  ))}
                </div>
              </div>
            </div>

            <div className="lg:col-span-6 bg-[#13151B] border border-white/[0.08] rounded-2xl p-6 space-y-3">
              <div className="flex items-center justify-between">
                <h2 className="text-lg font-semibold text-[#F1F2F4]">
                  Active Priority Order ({rules.length})
                </h2>
                <span className="text-xs text-[#9CA3AF]">First matching enabled rule wins</span>
              </div>
              {rules.map((rule, index) => {
                const isWinner = sandboxOutcome.matchedRuleId === rule.id;
                return (
                  <div
                    key={rule.id}
                    className={`p-3.5 rounded-xl border transition-colors ${
                      isWinner
                        ? 'bg-amber-500/10 border-amber-500/40'
                        : 'bg-[#1A1D26] border-white/[0.06]'
                    }`}
                  >
                    <div className="flex items-center justify-between gap-3">
                      <button
                        onClick={() => setEditingRule(rule)}
                        className="flex items-center gap-2 text-left min-w-0 flex-1"
                      >
                        <span className="text-xs font-mono-tnum text-amber-400">#{index + 1}</span>
                        <span className="text-sm font-medium text-[#F1F2F4] truncate">
                          {rule.name}
                        </span>
                      </button>
                      <div className="flex items-center gap-1 shrink-0">
                        <button
                          onClick={() => handleMoveRule(index, -1)}
                          disabled={index === 0}
                          className="p-1 rounded-lg text-[#9CA3AF] hover:text-[#F1F2F4] disabled:opacity-30"
                          aria-label="Move priority up"
                        >
                          <ArrowUp className="w-3.5 h-3.5" />
                        </button>
                        <button
                          onClick={() => handleMoveRule(index, 1)}
                          disabled={index === rules.length - 1}
                          className="p-1 rounded-lg text-[#9CA3AF] hover:text-[#F1F2F4] disabled:opacity-30"
                          aria-label="Move priority down"
                        >
                          <ArrowDown className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    </div>
                    <p className="text-xs text-[#9CA3AF] mt-1">
                      {rule.operator} · {formatActionLabel(rule.action)}
                      {isWinner ? ' · Winning match' : ''}
                    </p>
                  </div>
                );
              })}
            </div>
          </div>
        ) : (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 items-start">
            {/* Left / Primary Interactive Mobile Material 3 Surface */}
            <section className="lg:col-span-5 flex flex-col items-center">
              <div className="w-full max-w-[420px] bg-[#13151B] border border-white/[0.1] rounded-[32px] overflow-hidden shadow-2xl flex flex-col h-[760px]">
                {/* App Top Header */}
                <div className="px-5 pt-5 pb-3 flex items-center justify-between border-b border-white/[0.06]">
                  <div>
                    <h1 className="text-xl font-semibold tracking-tight text-[#F1F2F4]">
                      {activeTab === 'today' && 'QuietPulse'}
                      {activeTab === 'rules' && 'Priority Rules'}
                      {activeTab === 'snoozed' && 'Snoozed Queue'}
                      {activeTab === 'digests' && 'Scheduled Digests'}
                    </h1>
                    <p className="text-xs text-[#9CA3AF]">
                      {activeTab === 'today' && 'On-device notification shield'}
                      {activeTab === 'rules' && 'Evaluated top-to-bottom'}
                      {activeTab === 'snoozed' && `${snoozed.length} waiting to wake`}
                      {activeTab === 'digests' && `${batched.length} held in active batches`}
                    </p>
                  </div>
                  <button
                    onClick={() => setStudioView('permissions')}
                    className="min-h-[40px] min-w-[40px] flex items-center justify-center rounded-xl bg-[#1A1D26] hover:bg-[#232734] text-amber-400 transition-colors"
                    title="Permissions & Setup"
                    aria-label="Open permissions checklist"
                  >
                    <Shield className="w-4 h-4" />
                  </button>
                </div>

                {/* Scrollable Screen Content */}
                <div className="flex-1 overflow-y-auto p-4 space-y-3.5">
                  {activeTab === 'today' && (
                    <>
                      {/* Active Digest Countdown & Quick Filter Toggle */}
                      <div className="p-4 rounded-2xl bg-[#1A1D26] border border-white/[0.07] space-y-3.5">
                        <div className="flex items-center justify-between gap-3">
                          <div>
                            <p className="text-xs text-[#9CA3AF]">Next scheduled digest</p>
                            <p className="text-base font-semibold text-[#F1F2F4]">
                              {nextDigest ? nextDigest.schedule.name : 'No active schedule'}
                            </p>
                          </div>
                          <span className="text-2xl font-semibold font-mono-tnum text-amber-400">
                            {nextDigest
                              ? formatCountdown(nextDigest.triggerAt - nowMillis)
                              : '--:--'}
                          </span>
                        </div>

                        <div className="px-3.5 py-2.5 rounded-xl bg-[#232734] flex items-center justify-between gap-3">
                          <div>
                            <p className="text-sm font-medium text-[#F1F2F4]">
                              {filteringActive ? 'Filtering Active' : 'Filtering Paused'}
                            </p>
                            <p className="text-xs text-[#9CA3AF] font-mono-tnum">
                              {batched.length} queued in digests
                            </p>
                          </div>
                          <button
                            onClick={() => setFilteringActive((v) => !v)}
                            className={`w-12 h-7 rounded-full transition-colors p-1 ${
                              filteringActive ? 'bg-amber-500' : 'bg-[#13151B]'
                            }`}
                            aria-label="Toggle filtering"
                          >
                            <span
                              className={`block w-5 h-5 rounded-full bg-white transition-transform ${
                                filteringActive ? 'translate-x-5' : 'translate-x-0'
                              }`}
                            />
                          </button>
                        </div>
                      </div>

                      <div className="flex items-center justify-between pt-1">
                        <h2 className="text-xs font-semibold text-[#9CA3AF]">
                          Recent intercepted activity
                        </h2>
                        <span className="text-xs font-mono-tnum text-[#6B7280]">
                          {logs.length} total
                        </span>
                      </div>

                      {logs.length === 0 ? (
                        <div className="p-6 rounded-2xl bg-[#1A1D26] border border-white/[0.06] text-center space-y-3">
                          <BellOff className="w-7 h-7 text-amber-400 mx-auto" />
                          <p className="text-sm font-medium text-[#F1F2F4]">
                            No intercepted notifications yet
                          </p>
                          <p className="text-xs text-[#9CA3AF]">
                            Use Simulate Notification above or enable seed data in Digests.
                          </p>
                          <button
                            onClick={() => setShowSimulateModal(true)}
                            className="px-4 py-2 rounded-xl bg-amber-500/15 text-amber-300 text-xs font-medium"
                          >
                            Simulate Incoming Alert
                          </button>
                        </div>
                      ) : (
                        logs.map((item) => (
                          <div
                            key={item.id}
                            className="p-3.5 rounded-2xl bg-[#1A1D26] border border-white/[0.06] space-y-2"
                          >
                            <div className="flex items-center justify-between gap-2 text-xs">
                              <span className="text-amber-400 font-medium">
                                {item.appName}
                                <span className="text-[#6B7280] mx-1.5">·</span>
                                <span className="text-[#9CA3AF] font-mono-tnum">
                                  {formatClockTime(item.receivedAtMillis)}
                                </span>
                              </span>
                              <span className="text-[#9CA3AF]">
                                {formatActionLabel(item.actionTaken)}
                              </span>
                            </div>
                            <p className="text-sm font-medium text-[#F1F2F4] truncate">
                              {item.title}
                            </p>
                            {item.body && (
                              <p className="text-xs text-[#9CA3AF] line-clamp-2">{item.body}</p>
                            )}
                            <div className="flex items-center gap-1 pt-1">
                              <button
                                onClick={() => setSnoozeTarget(item)}
                                className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg hover:bg-white/[0.06] text-xs font-medium text-[#D1D5DB] transition-colors"
                              >
                                <Clock className="w-3.5 h-3.5 text-amber-400" />
                                Snooze
                              </button>
                              <button
                                onClick={() => {
                                  const targetId = schedules[0]?.id ?? 'sched-midday';
                                  setBatched((prev) => [
                                    {
                                      id: `batch-${Date.now()}`,
                                      scheduleId: targetId,
                                      packageName: item.packageName,
                                      appName: item.appName,
                                      title: item.title,
                                      body: item.body,
                                      category: item.category,
                                      channelId: item.channelId,
                                      receivedAtMillis: item.receivedAtMillis,
                                    },
                                    ...prev,
                                  ]);
                                  setLogs((prev) => prev.filter((l) => l.id !== item.id));
                                }}
                                className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg hover:bg-white/[0.06] text-xs font-medium text-[#D1D5DB] transition-colors"
                              >
                                <Archive className="w-3.5 h-3.5 text-slate-300" />
                                Batch
                              </button>
                              <button
                                onClick={() =>
                                  openNewRuleModal({
                                    name: `Filter ${item.appName}`,
                                    packageNamesCsv: item.packageName,
                                  })
                                }
                                className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg hover:bg-white/[0.06] text-xs font-medium text-[#D1D5DB] transition-colors"
                              >
                                <SlidersHorizontal className="w-3.5 h-3.5 text-slate-300" />
                                Create Rule
                              </button>
                            </div>
                          </div>
                        ))
                      )}
                    </>
                  )}

                  {activeTab === 'rules' && (
                    <>
                      <div className="flex items-center justify-between">
                        <span className="text-xs text-[#9CA3AF]">
                          Deterministic priority order
                        </span>
                        <button
                          onClick={() => openNewRuleModal()}
                          className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-amber-500 text-[#291800] text-xs font-semibold"
                        >
                          <Plus className="w-3.5 h-3.5" />
                          New Rule
                        </button>
                      </div>

                      {rules.length === 0 ? (
                        <div className="p-6 rounded-2xl bg-[#1A1D26] border border-white/[0.06] text-center space-y-2">
                          <p className="text-sm font-medium text-[#F1F2F4]">No custom rules yet</p>
                          <button
                            onClick={() => openNewRuleModal()}
                            className="px-4 py-2 rounded-xl bg-amber-500 text-[#291800] text-xs font-semibold"
                          >
                            Create First Rule
                          </button>
                        </div>
                      ) : (
                        rules.map((rule, index) => (
                          <div
                            key={rule.id}
                            className="p-3.5 rounded-2xl bg-[#1A1D26] border border-white/[0.06] space-y-2"
                          >
                            <div className="flex items-center justify-between gap-2">
                              <button
                                onClick={() => setEditingRule(rule)}
                                className="flex items-center gap-2 text-left min-w-0 flex-1"
                              >
                                <span className="text-xs font-mono-tnum text-amber-400 shrink-0">
                                  #{index + 1}
                                </span>
                                <span className="text-sm font-medium text-[#F1F2F4] truncate">
                                  {rule.name}
                                </span>
                              </button>
                              <button
                                onClick={() =>
                                  setRules((prev) =>
                                    prev.map((r) =>
                                      r.id === rule.id ? { ...r, enabled: !r.enabled } : r
                                    )
                                  )
                                }
                                className={`w-10 h-6 rounded-full transition-colors p-0.5 shrink-0 ${
                                  rule.enabled ? 'bg-amber-500' : 'bg-[#232734]'
                                }`}
                                aria-label={`Toggle ${rule.name}`}
                              >
                                <span
                                  className={`block w-5 h-5 rounded-full bg-white transition-transform ${
                                    rule.enabled ? 'translate-x-4' : 'translate-x-0'
                                  }`}
                                />
                              </button>
                            </div>
                            <p className="text-xs text-[#9CA3AF]">
                              {rule.operator} · {formatActionLabel(rule.action)}
                              {rule.isRegex ? ' · Regex' : ''}
                            </p>
                            <div className="flex items-center justify-end gap-1">
                              <button
                                onClick={() => handleMoveRule(index, -1)}
                                disabled={index === 0}
                                className="p-1.5 rounded-lg text-[#9CA3AF] hover:text-[#F1F2F4] disabled:opacity-30"
                                aria-label="Move priority up"
                              >
                                <ArrowUp className="w-3.5 h-3.5" />
                              </button>
                              <button
                                onClick={() => handleMoveRule(index, 1)}
                                disabled={index === rules.length - 1}
                                className="p-1.5 rounded-lg text-[#9CA3AF] hover:text-[#F1F2F4] disabled:opacity-30"
                                aria-label="Move priority down"
                              >
                                <ArrowDown className="w-3.5 h-3.5" />
                              </button>
                              <button
                                onClick={() =>
                                  setRules((prev) =>
                                    prev
                                      .filter((r) => r.id !== rule.id)
                                      .map((r, i) => ({ ...r, priority: i }))
                                  )
                                }
                                className="p-1.5 rounded-lg text-red-400/80 hover:text-red-300"
                                aria-label="Delete rule"
                              >
                                <Trash2 className="w-3.5 h-3.5" />
                              </button>
                            </div>
                          </div>
                        ))
                      )}
                    </>
                  )}

                  {activeTab === 'snoozed' && (
                    <>
                      {snoozed.length === 0 ? (
                        <div className="p-6 rounded-2xl bg-[#1A1D26] border border-white/[0.06] text-center space-y-2">
                          <Clock className="w-7 h-7 text-amber-400 mx-auto" />
                          <p className="text-sm font-medium text-[#F1F2F4]">No snoozed alerts</p>
                          <p className="text-xs text-[#9CA3AF]">
                            Snooze any notification from Today or configure an Auto-Snooze rule.
                          </p>
                        </div>
                      ) : (
                        snoozed.map((item) => {
                          const remaining = Math.max(0, item.wakeUpAtMillis - nowMillis);
                          return (
                            <div
                              key={item.id}
                              className="p-3.5 rounded-2xl bg-[#1A1D26] border border-white/[0.06] space-y-2"
                            >
                              <div className="flex items-center justify-between gap-2">
                                <span className="text-xs text-[#9CA3AF]">
                                  {item.appName} · {formatClockTime(item.wakeUpAtMillis)}
                                </span>
                                <span className="px-2 py-0.5 rounded-md bg-amber-500/15 text-amber-300 text-xs font-mono-tnum">
                                  {formatCountdown(remaining)}
                                </span>
                              </div>
                              <p className="text-sm font-medium text-[#F1F2F4]">{item.title}</p>
                              {item.body && (
                                <p className="text-xs text-[#9CA3AF]">{item.body}</p>
                              )}
                              <div className="flex items-center justify-between pt-1">
                                <button
                                  onClick={() => {
                                    setLogs((prev) => [
                                      {
                                        id: `restored-${Date.now()}`,
                                        packageName: item.packageName,
                                        appName: item.appName,
                                        title: item.title,
                                        body: item.body,
                                        category: item.category,
                                        channelId: item.channelId,
                                        receivedAtMillis: Date.now(),
                                        matchedRuleId: null,
                                        matchedRuleName: 'Unsnoozed early',
                                        actionTaken: 'ALLOW_IMMEDIATELY',
                                      },
                                      ...prev,
                                    ]);
                                    setSnoozed((prev) => prev.filter((s) => s.id !== item.id));
                                  }}
                                  className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-[#232734] hover:bg-white/[0.08] text-xs font-medium text-[#F1F2F4]"
                                >
                                  <RotateCcw className="w-3.5 h-3.5 text-amber-400" />
                                  Restore Now
                                </button>
                                <button
                                  onClick={() =>
                                    setSnoozed((prev) => prev.filter((s) => s.id !== item.id))
                                  }
                                  className="p-1.5 rounded-lg text-red-400/80 hover:text-red-300"
                                  aria-label="Delete snoozed alert"
                                >
                                  <Trash2 className="w-4 h-4" />
                                </button>
                              </div>
                            </div>
                          );
                        })
                      )}
                    </>
                  )}

                  {activeTab === 'digests' && (
                    <>
                      <div className="space-y-2">
                        <span className="text-xs font-semibold text-[#9CA3AF]">
                          Batch schedules
                        </span>
                        {schedules.map((sched) => (
                          <div
                            key={sched.id}
                            className="p-3.5 rounded-2xl bg-[#1A1D26] border border-white/[0.06] flex items-center justify-between gap-3"
                          >
                            <div>
                              <p className="text-sm font-medium text-[#F1F2F4]">{sched.name}</p>
                              <p className="text-xs font-mono-tnum text-amber-400">
                                {formatTimeOfDay(sched.hourOfDay, sched.minute)} ·{' '}
                                {formatDaysLabel(sched.daysOfWeek)}
                              </p>
                            </div>
                            <button
                              onClick={() =>
                                setSchedules((prev) =>
                                  prev.map((s) =>
                                    s.id === sched.id ? { ...s, enabled: !s.enabled } : s
                                  )
                                )
                              }
                              className={`w-10 h-6 rounded-full transition-colors p-0.5 shrink-0 ${
                                sched.enabled ? 'bg-amber-500' : 'bg-[#232734]'
                              }`}
                              aria-label={`Toggle ${sched.name}`}
                            >
                              <span
                                className={`block w-5 h-5 rounded-full bg-white transition-transform ${
                                  sched.enabled ? 'translate-x-4' : 'translate-x-0'
                                }`}
                              />
                            </button>
                          </div>
                        ))}
                      </div>

                      <div className="flex items-center justify-between pt-1">
                        <span className="text-xs font-semibold text-[#9CA3AF]">
                          Unread grouped digest
                        </span>
                        {batched.length > 0 && (
                          <button
                            onClick={() => setBatched([])}
                            className="text-xs font-medium text-amber-400 hover:text-amber-300"
                          >
                            Clear all
                          </button>
                        )}
                      </div>

                      {groupedBatched.length === 0 ? (
                        <div className="p-6 rounded-2xl bg-[#1A1D26] border border-white/[0.06] text-center space-y-2">
                          <Inbox className="w-7 h-7 text-amber-400 mx-auto" />
                          <p className="text-sm font-medium text-[#F1F2F4]">
                            Digest inbox is clear
                          </p>
                        </div>
                      ) : (
                        groupedBatched.map(([appName, appItems]) => (
                          <div key={appName} className="space-y-1.5">
                            <p className="text-xs font-medium text-amber-400 px-1">
                              {appName} ({appItems.length})
                            </p>
                            {appItems.map((b) => (
                              <div
                                key={b.id}
                                className="p-3 rounded-xl bg-[#1A1D26] border border-white/[0.06] flex items-start justify-between gap-2"
                              >
                                <div className="min-w-0">
                                  <p className="text-sm font-medium text-[#F1F2F4] truncate">
                                    {b.title}
                                  </p>
                                  <p className="text-xs text-[#9CA3AF] line-clamp-2">{b.body}</p>
                                </div>
                                <button
                                  onClick={() =>
                                    setBatched((prev) => prev.filter((item) => item.id !== b.id))
                                  }
                                  className="p-1.5 rounded-lg text-[#9CA3AF] hover:text-red-300 shrink-0"
                                  aria-label="Dismiss batched item"
                                >
                                  <Trash2 className="w-3.5 h-3.5" />
                                </button>
                              </div>
                            ))}
                          </div>
                        ))
                      )}

                      {/* Debug Preview Seed Toggle */}
                      <div className="p-3.5 rounded-2xl bg-[#1A1D26] border border-white/[0.06] flex items-center justify-between gap-3">
                        <div>
                          <p className="text-xs font-medium text-[#F1F2F4]">
                            Preview Seed Data (Debug)
                          </p>
                          <p className="text-[11px] text-[#9CA3AF]">
                            Populate realistic sample notifications
                          </p>
                        </div>
                        <button
                          onClick={() => handleToggleSeedData(!debugSeedEnabled)}
                          className={`w-10 h-6 rounded-full transition-colors p-0.5 shrink-0 ${
                            debugSeedEnabled ? 'bg-amber-500' : 'bg-[#232734]'
                          }`}
                          aria-label="Toggle debug seed data"
                        >
                          <span
                            className={`block w-5 h-5 rounded-full bg-white transition-transform ${
                              debugSeedEnabled ? 'translate-x-4' : 'translate-x-0'
                            }`}
                          />
                        </button>
                      </div>
                    </>
                  )}
                </div>

                {/* 4-Tab Material 3 Bottom Navigation Bar */}
                <nav className="grid grid-cols-4 border-t border-white/[0.08] bg-[#0F1117] px-2 py-2">
                  {(
                    [
                      ['today', 'Today', Sparkles],
                      ['rules', 'Rules', SlidersHorizontal],
                      ['snoozed', 'Snoozed', Clock],
                      ['digests', 'Digests', Inbox],
                    ] as Array<[AppTab, string, typeof Sparkles]>
                  ).map(([tabKey, label, Icon]) => {
                    const active = activeTab === tabKey;
                    return (
                      <button
                        key={tabKey}
                        onClick={() => setActiveTab(tabKey)}
                        className="flex flex-col items-center justify-center gap-1 py-1.5 rounded-xl min-h-[48px] transition-colors"
                      >
                        <span
                          className={`px-4 py-1 rounded-full transition-colors ${
                            active ? 'bg-amber-500/20 text-amber-400' : 'text-[#9CA3AF]'
                          }`}
                        >
                          <Icon className="w-4 h-4" />
                        </span>
                        <span
                          className={`text-[11px] font-medium ${
                            active ? 'text-[#F1F2F4]' : 'text-[#9CA3AF]'
                          }`}
                        >
                          {label}
                        </span>
                      </button>
                    );
                  })}
                </nav>
              </div>
            </section>

            {/* Right Column: Live Rule Tester Sandbox & Architecture Inspector */}
            <section className="lg:col-span-7 space-y-6">
              <div className="bg-[#13151B] border border-white/[0.08] rounded-2xl p-6 space-y-5">
                <div className="flex items-center justify-between gap-4">
                  <div className="flex items-center gap-2.5">
                    <FlaskConical className="w-5 h-5 text-amber-400" />
                    <div>
                      <h2 className="text-lg font-semibold text-[#F1F2F4]">
                        Live Rule Tester Sandbox
                      </h2>
                      <p className="text-xs text-[#9CA3AF]">
                        Paste sample notification fields to preview deterministic priority matching
                      </p>
                    </div>
                  </div>
                  <button
                    onClick={() => setStudioView('source')}
                    className="px-3 py-1.5 rounded-xl bg-[#1A1D26] hover:bg-[#232734] border border-white/[0.08] text-xs font-medium text-[#E5E7EB] whitespace-nowrap shrink-0"
                  >
                    View Kotlin Source
                  </button>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <div>
                    <label className="block text-xs text-[#9CA3AF] mb-1">Package Name</label>
                    <input
                      type="text"
                      value={sandboxPkg}
                      onChange={(e) => setSandboxPkg(e.target.value)}
                      className="w-full px-3.5 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm font-mono-tnum text-[#F1F2F4]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs text-[#9CA3AF] mb-1">Title / Sender</label>
                    <input
                      type="text"
                      value={sandboxTitle}
                      onChange={(e) => setSandboxTitle(e.target.value)}
                      className="w-full px-3.5 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm text-[#F1F2F4]"
                    />
                  </div>
                </div>

                <div>
                  <label className="block text-xs text-[#9CA3AF] mb-1">
                    Notification Body (EXTRA_BIG_TEXT / EXTRA_TEXT)
                  </label>
                  <textarea
                    rows={2}
                    value={sandboxBody}
                    onChange={(e) => setSandboxBody(e.target.value)}
                    className="w-full px-3.5 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm text-[#F1F2F4]"
                  />
                </div>

                <div className="grid grid-cols-2 gap-3">
                  <div>
                    <label className="block text-xs text-[#9CA3AF] mb-1">Channel ID</label>
                    <input
                      type="text"
                      value={sandboxChannel}
                      onChange={(e) => setSandboxChannel(e.target.value)}
                      className="w-full px-3.5 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm text-[#F1F2F4]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs text-[#9CA3AF] mb-1">Category</label>
                    <input
                      type="text"
                      value={sandboxCategory}
                      onChange={(e) => setSandboxCategory(e.target.value)}
                      className="w-full px-3.5 py-2 rounded-xl bg-[#1A1D26] border border-white/[0.08] text-sm text-[#F1F2F4]"
                    />
                  </div>
                </div>

                {/* Live Evaluation Result */}
                <div className="p-4 rounded-xl bg-[#1A1D26] border border-amber-500/25 space-y-2">
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-sm font-semibold text-amber-300">
                      {sandboxOutcome.matchedRuleName
                        ? `Matched: ${sandboxOutcome.matchedRuleName}`
                        : 'No rule matched'}
                    </span>
                    <span className="text-xs font-medium text-[#F1F2F4]">
                      {formatActionLabel(sandboxOutcome.action)}
                    </span>
                  </div>
                  <div className="space-y-1">
                    {sandboxOutcome.conditionBreakdown.map((line, i) => (
                      <p key={i} className="text-xs font-mono-tnum text-[#9CA3AF]">
                        {line}
                      </p>
                    ))}
                  </div>
                </div>
              </div>

              <PermissionsPanel
                permissions={permissions}
                onTogglePermission={(key) =>
                  setPermissions((prev) => ({ ...prev, [key]: !prev[key] }))
                }
              />
            </section>
          </div>
        )}
      </main>

      {editingRule && (
        <RuleEditorModal
          initialRule={editingRule}
          schedules={schedules}
          onClose={() => setEditingRule(null)}
          onSave={handleSaveRule}
        />
      )}

      {snoozeTarget && (
        <SnoozeModal
          title={`${snoozeTarget.appName} — ${snoozeTarget.title}`}
          onClose={() => setSnoozeTarget(null)}
          onSelectWakeUp={(wakeUpAtMillis) => {
            setSnoozed((prev) =>
              [
                ...prev,
                {
                  id: `snz-${Date.now()}`,
                  packageName: snoozeTarget.packageName,
                  appName: snoozeTarget.appName,
                  title: snoozeTarget.title,
                  body: snoozeTarget.body,
                  category: snoozeTarget.category,
                  channelId: snoozeTarget.channelId,
                  originalTimestampMillis: snoozeTarget.receivedAtMillis,
                  wakeUpAtMillis,
                },
              ].sort((a, b) => a.wakeUpAtMillis - b.wakeUpAtMillis)
            );
            setActiveTab('snoozed');
          }}
        />
      )}

      {showSimulateModal && (
        <SimulateModal
          onClose={() => setShowSimulateModal(false)}
          onDispatch={handleSimulateNotification}
        />
      )}
    </div>
  );
}
