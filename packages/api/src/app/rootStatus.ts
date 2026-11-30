import type { Request, Response } from 'express';

/**
 * Root response for an API-only deployment (`SERVE_FRONTEND=false`).
 * Returns a small JSON status instead of the framework's default HTML 404.
 */
export const rootStatusHandler = (_req: Request, res: Response): void => {
  res.status(200).json({ status: 'ok' });
};
