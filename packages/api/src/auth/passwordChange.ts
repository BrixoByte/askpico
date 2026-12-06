import { logger } from '@pico/data-schemas';
import { CREDENTIAL_RETIREMENT_INCOMPLETE_CODE } from 'pico-data-provider';
import type { Response } from 'express';
import type { ServerRequest } from '~/types';
import { restampRetirementCutoff } from './twoFactor';

/**
 * Authenticated password change (mobile account screen). Mirrors the reset pipeline:
 * the write commits first, then every credential minted before it is retired — sessions
 * are revoked, the auth-document cache is evicted, and the cutoff is re-dated so a token
 * minted mid-flight cannot survive. Passkeys are device-bound and stay untouched.
 */

export const PASSWORD_CHANGE_WRONG_CODE = 'PASSWORD_CHANGE_WRONG';
export const PASSWORD_CHANGE_WEAK_CODE = 'PASSWORD_CHANGE_WEAK';
export const PASSWORD_CHANGE_NO_PASSWORD_CODE = 'PASSWORD_CHANGE_NO_PASSWORD';
export const PASSWORD_CHANGE_FAILED_CODE = 'PASSWORD_CHANGE_FAILED';

const MIN_PASSWORD_LENGTH = 8;

interface PasswordChangeBody {
  currentPassword?: unknown;
  newPassword?: unknown;
}

type PasswordChangeRequest = Omit<ServerRequest, 'body'> & {
  body: PasswordChangeBody;
};

export interface PasswordChangeUser {
  _id: string;
  password?: string;
  credentialsChangedAt?: Date | string | null;
}

export interface PasswordChangeDeps {
  /** Must select the password hash and credentialsChangedAt. */
  getUserById: (userId: string, select: string) => Promise<PasswordChangeUser | null>;
  comparePassword: (candidate: string, hash: string) => Promise<boolean>;
  hashPassword: (password: string) => Promise<string>;
  updateUser: (
    userId: string,
    update: { password: string; credentialsChangedAt: Date },
    expectedState: { credentialsChangedAt: Date | string | null },
  ) => Promise<PasswordChangeUser | null>;
  restampUpdateUser: (
    userId: string,
    update: { credentialsChangedAt: Date },
    expectedState: { credentialsChangedAt: Date },
  ) => Promise<unknown>;
  deleteAllUserSessions: (query: { userId: string }) => Promise<{ deletedCount?: number }>;
  awaitAuthUserDocEviction: (userId: string) => Promise<void>;
}

export function createPasswordChangeController(deps: PasswordChangeDeps) {
  return async (req: PasswordChangeRequest, res: Response): Promise<Response> => {
    const userId = req.user?.id;
    if (!userId) {
      return res.status(401).json({ message: 'Unauthorized' });
    }

    const currentPassword =
      typeof req.body?.currentPassword === 'string' ? req.body.currentPassword : '';
    const newPassword = typeof req.body?.newPassword === 'string' ? req.body.newPassword : '';
    if (!currentPassword) {
      return res
        .status(400)
        .json({ code: PASSWORD_CHANGE_WRONG_CODE, message: 'Current password is required' });
    }
    if (newPassword.length < MIN_PASSWORD_LENGTH) {
      return res.status(400).json({
        code: PASSWORD_CHANGE_WEAK_CODE,
        message: `New password must be at least ${MIN_PASSWORD_LENGTH} characters`,
      });
    }

    let user: PasswordChangeUser | null;
    try {
      user = await deps.getUserById(userId, 'password credentialsChangedAt');
    } catch (error) {
      logger.error('[passwordChange] User lookup failed:', error);
      return res.status(500).json({ message: 'Password change failed' });
    }
    if (!user) {
      return res.status(401).json({ message: 'Unauthorized' });
    }
    if (!user.password) {
      /** Federated/social accounts have no local password to change. */
      return res.status(400).json({
        code: PASSWORD_CHANGE_NO_PASSWORD_CODE,
        message: 'This account does not use a password',
      });
    }

    let matches = false;
    try {
      matches = await deps.comparePassword(currentPassword, user.password);
    } catch (error) {
      logger.error('[passwordChange] Comparison failed:', error);
      return res.status(500).json({ message: 'Password change failed' });
    }
    if (!matches) {
      return res
        .status(400)
        .json({ code: PASSWORD_CHANGE_WRONG_CODE, message: 'Current password is incorrect' });
    }

    /** Everything up to and including the write may fail cleanly; after it, retirement must run. */
    let committed: PasswordChangeUser | null;
    try {
      const hash = await deps.hashPassword(newPassword);
      committed = await deps.updateUser(
        userId,
        { password: hash, credentialsChangedAt: new Date() },
        { credentialsChangedAt: user.credentialsChangedAt ?? null },
      );
    } catch (error) {
      logger.error('[passwordChange] Write failed:', error);
      return res.status(500).json({ message: 'Password change failed' });
    }
    if (!committed) {
      /** A concurrent credential change won the race; this attempt never committed. */
      return res
        .status(409)
        .json({ code: PASSWORD_CHANGE_FAILED_CODE, message: 'Password change failed, try again' });
    }

    let complete = true;
    const stampedAt = committed.credentialsChangedAt;
    try {
      if (stampedAt != null) {
        await restampRetirementCutoff(
          'credentialsChangedAt',
          userId,
          new Date(stampedAt),
          (cutoff, expectedState) => deps.restampUpdateUser(userId, cutoff, expectedState),
        );
      }
    } catch (error) {
      complete = false;
      logger.error('[passwordChange] Failed to re-date the cutoff:', error);
    }
    try {
      await deps.deleteAllUserSessions({ userId });
      await deps.awaitAuthUserDocEviction(userId);
    } catch (error) {
      complete = false;
      logger.error('[passwordChange] Failed to retire sessions:', error);
    }

    if (!complete) {
      return res.status(500).json({
        code: CREDENTIAL_RETIREMENT_INCOMPLETE_CODE,
        message: 'Your password was changed, but other sessions may stay signed in.',
      });
    }
    return res.status(200).json({ message: 'Password changed' });
  };
}
