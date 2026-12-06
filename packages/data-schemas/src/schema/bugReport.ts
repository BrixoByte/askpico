import { Schema } from 'mongoose';
import type { IBugReport } from '~/types';

const bugReportSchema: Schema<IBugReport> = new Schema<IBugReport>(
  {
    user: {
      type: Schema.Types.ObjectId,
      ref: 'User',
      index: true,
    },
    text: {
      type: String,
      required: true,
    },
    kind: {
      type: String,
    },
    platform: {
      type: String,
    },
    deviceModel: {
      type: String,
    },
    osVersion: {
      type: String,
    },
    appVersion: {
      type: String,
    },
    tenantId: {
      type: String,
      index: true,
    },
  },
  { timestamps: true },
);

export default bugReportSchema;
