import type { Request } from 'express';

/**
 * Identifies the Pico native apps on every request. It names the client; it does not authenticate it.
 * Routes that require a session still enforce JWT auth on their own.
 */
export const NATIVE_CLIENT_HEADER = 'x-pico-client';

const NATIVE_CLIENTS = new Set(['android']);

/** True when the request comes from a Pico native app, which is not a browser and skips the browser check. */
export function isNativeAppRequest(req: Pick<Request, 'headers'>): boolean {
  const value = req.headers[NATIVE_CLIENT_HEADER];
  return typeof value === 'string' && NATIVE_CLIENTS.has(value.trim().toLowerCase());
}
