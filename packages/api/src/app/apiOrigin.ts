import { escapeHtmlAttribute } from '~/security/html';

export const API_ORIGIN_META_NAME = 'pico-api-origin';
export const LEGACY_API_ORIGIN_META_NAME = 'librechat-api-origin';

/** New name first; the legacy name stays until old deployments and nginx injections are gone. */
const API_ORIGIN_META_NAMES = [API_ORIGIN_META_NAME, LEGACY_API_ORIGIN_META_NAME];

/**
 * Normalizes the deployment's API origin for the frontend shell.
 * Returns undefined when unset, so the client keeps resolving the API at the
 * page's own origin. Throws on an invalid value instead of silently serving a
 * broken shell.
 */
export function resolveApiOrigin(value: string | null | undefined): string | undefined {
  const raw = value?.trim();
  if (!raw) {
    return undefined;
  }
  let url: URL;
  try {
    url = new URL(raw);
  } catch {
    throw new Error(`API_ORIGIN is not a valid URL: ${raw}`);
  }
  if (url.protocol !== 'https:' && url.protocol !== 'http:') {
    throw new Error(`API_ORIGIN must be http(s): ${raw}`);
  }
  if (url.pathname !== '/' && url.pathname !== '') {
    throw new Error(`API_ORIGIN must not include a path: ${raw}`);
  }
  url.search = '';
  url.hash = '';
  return url.toString().replace(/\/$/, '');
}

/**
 * Injects the API origin into the shell as a meta tag the client reads at
 * runtime. Returns the HTML unchanged when no origin is configured.
 */
export function injectApiOrigin(html: string, value: string | null | undefined): string {
  const origin = resolveApiOrigin(value);
  if (!origin) {
    return html;
  }
  if (API_ORIGIN_META_NAMES.some((name) => html.includes(`name="${name}"`))) {
    return html;
  }
  const tags = API_ORIGIN_META_NAMES.map(
    (name) => `<meta name="${name}" content="${escapeHtmlAttribute(origin)}">`,
  ).join('');
  return html.replace(/<head([^>]*)>/i, `<head$1>${tags}`);
}
