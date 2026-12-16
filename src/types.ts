export type LogicalOperator = 'AND' | 'OR';

export type RuleAction =
  | 'ALLOW_IMMEDIATELY'
  | 'BATCH_INTO_DIGEST'
  | 'AUTO_SNOOZE'
  | 'MUTE_SILENTLY'
  | 'DISMISS';

export type AppTab = 'today' | 'rules' | 'snoozed' | 'digests';
export type StudioView = 'emulator' | 'sandbox' | 'permissions' | 'source';

export interface NotificationRule {
  id: string;
  name: string;
  enabled: boolean;
  priority: number;
  operator: LogicalOperator;
  packageNamesCsv: string;
  titleKeywordsCsv: string;
  bodyKeywordsCsv: string;
  isRegex: boolean;
  channelsCsv: string;
  categoriesCsv: string;
  startTimeMinutes: number | null;
  endTimeMinutes: number | null;
  daysOfWeek: number[]; // 1 (Mon) .. 7 (Sun)
  action: RuleAction;
  targetDigestId: string | null;
  snoozeDurationMinutes: number;
}

export interface NotificationLogItem {
  id: string;
  packageName: string;
  appName: string;
  title: string;
  body: string;
  category: string;
  channelId: string;
  receivedAtMillis: number;
  matchedRuleId: string | null;
  matchedRuleName: string | null;
  actionTaken: RuleAction;
  isSeedData?: boolean;
}

export interface SnoozedItem {
  id: string;
  packageName: string;
  appName: string;
  title: string;
  body: string;
  category: string;
  channelId: string;
  originalTimestampMillis: number;
  wakeUpAtMillis: number;
  isSeedData?: boolean;
}

export interface BatchSchedule {
  id: string;
  name: string;
  hourOfDay: number;
  minute: number;
  daysOfWeek: number[];
  enabled: boolean;
}

export interface BatchedNotification {
  id: string;
  scheduleId: string;
  packageName: string;
  appName: string;
  title: string;
  body: string;
  category: string;
  channelId: string;
  receivedAtMillis: number;
  isSeedData?: boolean;
}

export interface NotificationPayload {
  packageName: string;
  appName: string;
  title: string;
  body: string;
  category: string;
  channelId: string;
  timestampMillis: number;
}

export interface RuleEvaluationOutcome {
  matchedRuleId: string | null;
  matchedRuleName: string | null;
  action: RuleAction;
  targetDigestId: string | null;
  snoozeDurationMinutes: number;
  conditionBreakdown: string[];
}

export interface PermissionChecklistState {
  notificationListenerGranted: boolean;
  postNotificationsGranted: boolean;
  exactAlarmGranted: boolean;
  batteryOptimizationExempt: boolean;
}
