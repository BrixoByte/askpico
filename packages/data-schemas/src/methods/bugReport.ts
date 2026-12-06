import type { Model, Types } from 'mongoose';
import type { IBugReport } from '~/types';

export interface CreateBugReportInput {
  user?: string | Types.ObjectId;
  text: string;
  kind?: string;
  platform?: string;
  deviceModel?: string;
  osVersion?: string;
  appVersion?: string;
  tenantId?: string;
}

export function createBugReportMethods(mongoose: typeof import('mongoose')): {
  createBugReport: (input: CreateBugReportInput) => Promise<IBugReport>;
} {
  /**
   * Persists one bug report. Throws on query failure — absence is impossible here,
   * and a swallowed outage would make users believe their report arrived.
   */
  async function createBugReport(input: CreateBugReportInput): Promise<IBugReport> {
    const BugReport = mongoose.models.BugReport as Model<IBugReport>;
    const report = new BugReport(input);
    return report.save();
  }

  return { createBugReport };
}

export type BugReportMethods = ReturnType<typeof createBugReportMethods>;
