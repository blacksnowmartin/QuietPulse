import { CheckCircle2, AlertCircle, ShieldCheck } from 'lucide-react';
import { PermissionChecklistState } from '../types';

interface PermissionsPanelProps {
  permissions: PermissionChecklistState;
  onTogglePermission: (key: keyof PermissionChecklistState) => void;
}

export function PermissionsPanel({
  permissions,
  onTogglePermission,
}: PermissionsPanelProps) {
  const items: Array<{
    key: keyof PermissionChecklistState;
    title: string;
    intentLabel: string;
    description: string;
  }> = [
    {
      key: 'notificationListenerGranted',
      title: 'Notification Access',
      intentLabel: 'ACTION_NOTIFICATION_LISTENER_SETTINGS',
      description:
        'Allows QuietPulseNotificationListenerService to intercept, cancel, and inspect StatusBarNotification extras locally.',
    },
    {
      key: 'postNotificationsGranted',
      title: 'Post Notifications (Android 13+)',
      intentLabel: 'Manifest.permission.POST_NOTIFICATIONS',
      description:
        'Required to re-post unsnoozed alerts and grouped digest summaries into the notification shade.',
    },
    {
      key: 'exactAlarmGranted',
      title: 'Exact Alarms',
      intentLabel: 'SCHEDULE_EXACT_ALARM / setExactAndAllowWhileIdle',
      description:
        'Delivers snoozed alerts and scheduled digests at the exact minute, with graceful inexact fallback if denied.',
    },
    {
      key: 'batteryOptimizationExempt',
      title: 'Battery Optimization Exemption',
      intentLabel: 'ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS',
      description:
        'Prevents aggressive Doze throttling from delaying evening digest summaries.',
    },
  ];

  return (
    <div className="bg-[#13151B] border border-white/[0.08] rounded-2xl p-6 space-y-5">
      <div className="flex items-start justify-between gap-4">
        <div className="space-y-1">
          <div className="flex items-center gap-2">
            <ShieldCheck className="w-5 h-5 text-amber-400" />
            <h2 className="text-lg font-semibold text-[#F1F2F4]">
              On-Device Permissions Checklist
            </h2>
          </div>
          <p className="text-sm text-[#9CA3AF]">
            AndroidManifest.xml omits android.permission.INTERNET completely. All filtering runs offline on device.
          </p>
        </div>
      </div>

      <div className="space-y-3">
        {items.map((item) => {
          const granted = permissions[item.key];
          return (
            <div
              key={item.key}
              className="p-4 rounded-xl bg-[#1A1D26] border border-white/[0.06] flex flex-col sm:flex-row sm:items-center justify-between gap-4"
            >
              <div className="space-y-1">
                <div className="flex items-center gap-2.5">
                  <span className="text-sm font-semibold text-[#F1F2F4]">{item.title}</span>
                  <span className="text-xs text-[#6B7280]" aria-hidden="true">
                    ·
                  </span>
                  <span
                    className={`inline-flex items-center gap-1 text-xs font-medium ${
                      granted ? 'text-emerald-400' : 'text-amber-400'
                    }`}
                  >
                    {granted ? (
                      <>
                        <CheckCircle2 className="w-3.5 h-3.5" />
                        Granted
                      </>
                    ) : (
                      <>
                        <AlertCircle className="w-3.5 h-3.5" />
                        Missing
                      </>
                    )}
                  </span>
                </div>
                <p className="text-xs font-mono-tnum text-[#9CA3AF]">{item.intentLabel}</p>
                <p className="text-xs text-[#9CA3AF] leading-relaxed">{item.description}</p>
              </div>
              <button
                onClick={() => onTogglePermission(item.key)}
                className={`px-3.5 py-2 rounded-xl text-xs font-medium shrink-0 whitespace-nowrap transition-colors ${
                  granted
                    ? 'bg-[#232734] text-[#D1D5DB] hover:bg-white/[0.08]'
                    : 'bg-amber-500 text-[#291800] hover:bg-amber-400'
                }`}
              >
                {granted ? 'Revoke (Test)' : 'Grant Access'}
              </button>
            </div>
          );
        })}
      </div>
    </div>
  );
}
