/**
 * Pages middleware: per-request CSP nonce and runtime API origin for the SPA shell.
 *
 * Mirrors the server-side policy in packages/api/src/security/csp.ts so the
 * statically hosted frontend gets the same protection the Express shell would
 * apply: a fresh nonce per response stamped onto the shell's <script> elements
 * and module preload links, with 'strict-dynamic' covering the module graph
 * those bootstrap scripts pull in.
 *
 * Only HTML responses are rewritten; assets pass through untouched.
 */

const DEFAULT_API_ORIGIN = 'https://askpico-newapi-production.up.railway.app';
const API_ORIGIN_META_NAMES = ['pico-api-origin', 'librechat-api-origin'];
const NONCEABLE_TAG_PATTERN = /<(script|link)\b([^>]*)>/gi;
const NONCE_ATTRIBUTE_PATTERN = /\snonce\s*=\s*(?:"[^"]*"|'[^']*'|[^\s>]+)/gi;
const REL_PATTERN = /\srel\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))/i;
const AS_SCRIPT_PATTERN = /\sas\s*=\s*(?:"script"|'script'|script\b)/i;

function escapeHtmlAttribute(value) {
  return value
    .replace(/&/g, '&amp;')
    .replace(/"/g, '&quot;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');
}

function resolveApiOrigin(value) {
  const raw = value?.trim();
  if (!raw) {
    return undefined;
  }
  let url;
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

function injectApiOrigin(html, value) {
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

function isScriptPreload(attributes) {
  const match = REL_PATTERN.exec(attributes);
  const rel = (match?.[1] ?? match?.[2] ?? match?.[3] ?? '').toLowerCase();
  if (rel === 'modulepreload') {
    return true;
  }
  return rel === 'preload' && AS_SCRIPT_PATTERN.test(attributes);
}

function applyCspNonce(html, nonce) {
  return html.replace(NONCEABLE_TAG_PATTERN, (match, tag, attributes) => {
    const isScript = tag.toLowerCase() === 'script';
    if (!isScript && !isScriptPreload(attributes)) {
      return match;
    }
    const stripped = attributes.replace(NONCE_ATTRIBUTE_PATTERN, '');
    return `<${tag} nonce="${nonce}"${stripped}>`;
  });
}

function generateNonce() {
  const bytes = new Uint8Array(16);
  crypto.getRandomValues(bytes);
  let binary = '';
  for (const byte of bytes) {
    binary += String.fromCharCode(byte);
  }
  return btoa(binary);
}

function buildCspHeader(nonce) {
  const directives = [
    `default-src 'self'`,
    `base-uri 'self'`,
    `object-src 'none'`,
    `script-src 'nonce-${nonce}' 'strict-dynamic' 'wasm-unsafe-eval' 'self'`,
    `script-src-attr 'none'`,
    `style-src 'self' 'unsafe-inline'`,
    `img-src 'self' data: blob: https:`,
    `font-src 'self' data:`,
    `connect-src 'self' https: wss:`,
    `media-src 'self' data: blob:`,
    `frame-src 'self' https: blob: data: about:`,
    /* data: is required by Monaco's default CDN loader, which bootstraps its
       workers from a data: URL (mirrors the server-side default). */
    `worker-src 'self' blob: data:`,
    `manifest-src 'self'`,
    `form-action 'self' https:`,
    `frame-ancestors 'self'`,
  ];
  return directives.join('; ');
}

export async function onRequest(context) {
  const response = await context.next();
  const contentType = response.headers.get('content-type') || '';
  if (!contentType.includes('text/html')) {
    return response;
  }

  const nonce = generateNonce();
  const apiOrigin = context.env?.API_ORIGIN || DEFAULT_API_ORIGIN;
  const html = injectApiOrigin(applyCspNonce(await response.text(), nonce), apiOrigin);

  const headers = new Headers(response.headers);
  headers.set('Content-Security-Policy', buildCspHeader(nonce));
  /* The rewritten body length differs from the original; letting the platform
     recompute avoids truncated or over-read bodies. */
  headers.delete('content-length');
  /* Nonce variance makes every HTML response unique. */
  headers.set('Cache-Control', 'no-store');

  return new Response(html, {
    status: response.status,
    statusText: response.statusText,
    headers,
  });
}
