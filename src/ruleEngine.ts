import {
  BatchSchedule,
  NotificationPayload,
  NotificationRule,
  RuleAction,
  RuleEvaluationOutcome,
} from './types';

function parseCsv(raw: string): string[] {
  return raw
    .split(',')
    .map((s) => s.trim())
    .filter((s) => s.length > 0);
}

function matchesKeywords(text: string, patterns: string[], isRegex: boolean): boolean {
  if (!text.trim()) return false;
  return patterns.some((pattern) => {
    if (isRegex) {
      try {
        return new RegExp(pattern, 'is').test(text);
      } catch {
        return false;
      }
    }
    return text.toLowerCase().includes(pattern.toLowerCase());
  });
}

function isWithinTimeWindow(current: number, start: number, end: number): boolean {
  if (start <= end) {
    return current >= start && current <= end;
  }
  return current >= start || current <= end;
}

function formatMinutes(totalMinutes: number): string {
  const clamped = Math.max(0, Math.min(1439, totalMinutes));
  const h = Math.floor(clamped / 60)
    .toString()
    .padStart(2, '0');
  const m = (clamped % 60).toString().padStart(2, '0');
  return `${h}:${m}`;
}

function getIsoDay(date: Date): number {
  const jsDay = date.getDay(); // 0=Sun..6=Sat
  return jsDay === 0 ? 7 : jsDay;
}

export function evaluateRules(
  payload: NotificationPayload,
  rules: NotificationRule[]
): RuleEvaluationOutcome {
  const ordered = [...rules]
    .filter((r) => r.enabled)
    .sort((a, b) => a.priority - b.priority);

  for (const rule of ordered) {
    const checks: Array<{ label: string; passed: boolean }> = [];

    const packages = parseCsv(rule.packageNamesCsv);
    if (packages.length > 0) {
      checks.push({
        label: `Package in ${packages.join(', ')}`,
        passed: packages.some((p) => p.toLowerCase() === payload.packageName.toLowerCase()),
      });
    }

    const titleKeywords = parseCsv(rule.titleKeywordsCsv);
    if (titleKeywords.length > 0) {
      checks.push({
        label: `Title matches ${titleKeywords.join(', ')}`,
        passed: matchesKeywords(payload.title, titleKeywords, rule.isRegex),
      });
    }

    const bodyKeywords = parseCsv(rule.bodyKeywordsCsv);
    if (bodyKeywords.length > 0) {
      checks.push({
        label: `Body matches ${bodyKeywords.join(', ')}`,
        passed: matchesKeywords(payload.body, bodyKeywords, rule.isRegex),
      });
    }

    const channels = parseCsv(rule.channelsCsv);
    if (channels.length > 0) {
      checks.push({
        label: `Channel in ${channels.join(', ')}`,
        passed: channels.some((c) => c.toLowerCase() === payload.channelId.toLowerCase()),
      });
    }

    const categories = parseCsv(rule.categoriesCsv);
    if (categories.length > 0) {
      checks.push({
        label: `Category in ${categories.join(', ')}`,
        passed: categories.some((c) => c.toLowerCase() === payload.category.toLowerCase()),
      });
    }

    const dt = new Date(payload.timestampMillis);

    if (rule.startTimeMinutes !== null && rule.endTimeMinutes !== null) {
      const currentMinutes = dt.getHours() * 60 + dt.getMinutes();
      checks.push({
        label: `Time window ${formatMinutes(rule.startTimeMinutes)}-${formatMinutes(rule.endTimeMinutes)}`,
        passed: isWithinTimeWindow(currentMinutes, rule.startTimeMinutes, rule.endTimeMinutes),
      });
    }

    if (rule.daysOfWeek.length > 0 && rule.daysOfWeek.length < 7) {
      const day = getIsoDay(dt);
      const dayNames = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
      checks.push({
        label: `Day of week (${dayNames[day - 1]})`,
        passed: rule.daysOfWeek.includes(day),
      });
    }

    if (checks.length === 0) continue;

    const matched =
      rule.operator === 'AND'
        ? checks.every((c) => c.passed)
        : checks.some((c) => c.passed);

    if (matched) {
      return {
        matchedRuleId: rule.id,
        matchedRuleName: rule.name,
        action: rule.action,
        targetDigestId: rule.targetDigestId,
        snoozeDurationMinutes: rule.snoozeDurationMinutes,
        conditionBreakdown: checks.map(
          (c) => `${c.passed ? 'PASS' : 'FAIL'}: ${c.label}`
        ),
      };
    }
  }

  return {
    matchedRuleId: null,
    matchedRuleName: null,
    action: 'ALLOW_IMMEDIATELY',
    targetDigestId: null,
    snoozeDurationMinutes: 0,
    conditionBreakdown: ['No matching rule — allowed by default'],
  };
}

export function computeNextDigestTrigger(
  schedule: BatchSchedule,
  nowMillis: number = Date.now()
): number | null {
  if (!schedule.enabled || schedule.daysOfWeek.length === 0) return null;
  const now = new Date(nowMillis);

  for (let offset = 0; offset <= 7; offset++) {
    const candidate = new Date(now);
    candidate.setDate(now.getDate() + offset);
    candidate.setHours(schedule.hourOfDay, schedule.minute, 0, 0);
    const isoDay = getIsoDay(candidate);
    if (!schedule.daysOfWeek.includes(isoDay)) continue;
    if (candidate.getTime() > nowMillis + 5000) {
      return candidate.getTime();
    }
  }
  return null;
}

export function formatActionLabel(action: RuleAction): string {
  switch (action) {
    case 'ALLOW_IMMEDIATELY':
      return 'Allow immediately';
    case 'BATCH_INTO_DIGEST':
      return 'Batch into digest';
    case 'AUTO_SNOOZE':
      return 'Auto-snooze';
    case 'MUTE_SILENTLY':
      return 'Mute silently';
    case 'DISMISS':
      return 'Dismiss';
  }
}

export function formatCountdown(millis: number): string {
  const totalSeconds = Math.max(0, Math.floor(millis / 1000));
  const hours = Math.floor(totalSeconds / 3600);
  const minutes = Math.floor((totalSeconds % 3600) / 60);
  const seconds = totalSeconds % 60;
  const pad = (n: number) => n.toString().padStart(2, '0');
  if (hours > 0) {
    return `${pad(hours)}:${pad(minutes)}:${pad(seconds)}`;
  }
  return `${pad(minutes)}:${pad(seconds)}`;
}

export function formatTimeOfDay(hour: number, minute: number): string {
  const period = hour < 12 ? 'AM' : 'PM';
  const h = hour === 0 ? 12 : hour > 12 ? hour - 12 : hour;
  return `${h}:${minute.toString().padStart(2, '0')} ${period}`;
}

export function formatDaysLabel(days: number[]): string {
  if (days.length === 7) return 'Every day';
  if (days.length === 5 && [1, 2, 3, 4, 5].every((d) => days.includes(d))) return 'Weekdays';
  if (days.length === 2 && days.includes(6) && days.includes(7)) return 'Weekends';
  if (days.length === 0) return 'No days';
  const names = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
  return days.map((d) => names[d - 1]).join(', ');
}
