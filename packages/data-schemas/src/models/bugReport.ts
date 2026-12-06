import { Model } from 'mongoose';
import type { IBugReport } from '~/types';
import { applyTenantIsolation } from '~/models/plugins/tenantIsolation';
import bugReportSchema from '~/schema/bugReport';

export function createBugReportModel(mongoose: typeof import('mongoose')): Model<IBugReport> {
  applyTenantIsolation(bugReportSchema);
  return mongoose.models.BugReport || mongoose.model<IBugReport>('BugReport', bugReportSchema);
}
