import type { Document, Types } from 'mongoose';

export interface IBugReport extends Document {
  user?: Types.ObjectId;
  /** What the user wrote — never message text unless the user typed it themselves. */
  text: string;
  /** 'bug' or 'feedback' — triage hint from the client form. */
  kind?: string;
  platform?: string;
  deviceModel?: string;
  osVersion?: string;
  appVersion?: string;
  tenantId?: string;
}
