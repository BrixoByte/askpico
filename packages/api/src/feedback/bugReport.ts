import { logger } from '@pico/data-schemas';
import type { IUser } from '@pico/data-schemas';
import type { Response } from 'express';
import type { ServerRequest } from '~/types';

/**
 * Bug reports (FINAL-PLAN §13.12): the Android Help form posts here — what happened,
 * device info, no message text unless the user typed it themselves. Guests may report
 * too, so auth is optional and user linkage happens only when a JWT is present.
 */

export const BUG_REPORT_INVALID_CODE = 'BUG_REPORT_INVALID';

const MAX_TEXT_LENGTH = 4000;
const MAX_FIELD_LENGTH = 120;

interface BugReportBody {
  text?: unknown;
  kind?: unknown;
  platform?: unknown;
  deviceModel?: unknown;
  osVersion?: unknown;
  appVersion?: unknown;
}

type BugReportRequest = Omit<ServerRequest, 'body' | 'user'> & {
  body: BugReportBody;
  user?: IUser;
};

export interface BugReportControllerDeps {
  createBugReport: (input: {
    user?: string;
    text: string;
    kind?: string;
    platform?: string;
    deviceModel?: string;
    osVersion?: string;
    appVersion?: string;
    tenantId?: string;
  }) => Promise<unknown>;
}

function boundedString(value: unknown, max: number): string | undefined {
  if (typeof value !== 'string') {
    return undefined;
  }
  const trimmed = value.trim();
  if (!trimmed) {
    return undefined;
  }
  return trimmed.slice(0, max);
}

export function createBugReportController(
  deps: BugReportControllerDeps,
): (req: BugReportRequest, res: Response) => Promise<Response> {
  return async (req: BugReportRequest, res: Response): Promise<Response> => {
    const text = typeof req.body?.text === 'string' ? req.body.text.trim() : '';
    if (!text || text.length > MAX_TEXT_LENGTH) {
      return res.status(400).json({
        code: BUG_REPORT_INVALID_CODE,
        message: `text is required and must be at most ${MAX_TEXT_LENGTH} characters`,
      });
    }

    try {
      await deps.createBugReport({
        user: req.user?.id,
        text: text.slice(0, MAX_TEXT_LENGTH),
        kind: boundedString(req.body?.kind, MAX_FIELD_LENGTH),
        platform: boundedString(req.body?.platform, MAX_FIELD_LENGTH),
        deviceModel: boundedString(req.body?.deviceModel, MAX_FIELD_LENGTH),
        osVersion: boundedString(req.body?.osVersion, MAX_FIELD_LENGTH),
        appVersion: boundedString(req.body?.appVersion, MAX_FIELD_LENGTH),
        tenantId: req.user?.tenantId,
      });
      /** Never echo the report content back — a generic acknowledgement is enough. */
      return res.status(201).json({ ok: true });
    } catch (error) {
      logger.error('[bugReport] Failed to store bug report:', error);
      return res.status(500).json({ message: 'Could not save the report' });
    }
  };
}
