export type CorsOriginCallback = (err: Error | null, allow?: boolean) => void;

export interface AllowlistCorsOptions {
  credentials: true;
  origin: (origin: string | undefined, callback: CorsOriginCallback) => void;
}

/** Parses a comma-separated `CORS_ORIGINS` value. Returns null when no origin is configured. */
export function parseCorsOrigins(value: string | null | undefined): string[] | null {
  const origins = (value ?? '')
    .split(',')
    .map((origin) => origin.trim())
    .filter(Boolean);
  return origins.length > 0 ? origins : null;
}

/**
 * Builds the CORS options for an explicit origin allowlist, with credentials enabled.
 * Returns undefined when no origin is configured, so the caller keeps the default `cors()`.
 */
export function createCorsOptions(
  value: string | null | undefined,
): AllowlistCorsOptions | undefined {
  const origins = parseCorsOrigins(value);
  if (!origins) {
    return undefined;
  }
  const allowed = new Set(origins);
  return {
    credentials: true,
    origin: (origin, callback) => callback(null, origin != null && allowed.has(origin)),
  };
}
