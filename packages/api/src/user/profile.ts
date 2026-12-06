import { logger } from '@pico/data-schemas';
import type { Response } from 'express';
import type { ServerRequest } from '~/types';

/** Profile update (mobile account screen): display name only. Email and password
 * changes have their own endpoints with their own verification flows. */

export const PROFILE_INVALID_NAME_CODE = 'PROFILE_INVALID_NAME';

const MAX_NAME_LENGTH = 80;

interface ProfileBody {
  name?: unknown;
}

type ProfileRequest = Omit<ServerRequest, 'body'> & {
  body: ProfileBody;
};

export interface ProfileUpdateDeps {
  updateUser: (userId: string, update: { name: string }) => Promise<{ name?: string } | null>;
}

export function createProfileUpdateController(deps: ProfileUpdateDeps) {
  return async (req: ProfileRequest, res: Response): Promise<Response> => {
    const userId = req.user?.id;
    if (!userId) {
      return res.status(401).json({ message: 'Unauthorized' });
    }

    const name = typeof req.body?.name === 'string' ? req.body.name.trim() : '';
    if (!name || name.length > MAX_NAME_LENGTH) {
      return res.status(400).json({
        code: PROFILE_INVALID_NAME_CODE,
        message: `name is required and must be at most ${MAX_NAME_LENGTH} characters`,
      });
    }

    try {
      const updated = await deps.updateUser(userId, { name });
      if (!updated) {
        return res.status(404).json({ message: 'User not found' });
      }
      return res.status(200).json({ ok: true, name: updated.name ?? name });
    } catch (error) {
      logger.error('[profileUpdate] Failed:', error);
      return res.status(500).json({ message: 'Profile update failed' });
    }
  };
}
