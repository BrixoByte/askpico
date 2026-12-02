/**
 * Pages middleware: per-request CSP nonce for the SPA shell.
 *
 * Mirrors the server-side policy in packages/api/src/security/csp.ts so the
 * statically hosted frontend gets the same protection the Express shell would
 * apply: a fresh nonce per response stamped onto the shell's <script> elements
 * and module preload links, with 'strict-dynamic' covering the module graph
 * those bootstrap scripts pull in.
 *
 * Only HTML responses are rewritten; assets and proxied API responses pass
 * through untouched.
 */

const NONCEABLE_TAG_PATTERN = /<(script|link)\b([^>]*)>/gi;
const NONCE_ATTRIBUTE_PATTERN = /\snonce\s*=\s*(?:"[^"]*"|'[^']*'|[^\s>]+)/gi;
const REL_PATTERN = /\srel\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))/i;
const AS_SCRIPT_PATTERN = /\sas\s*=\s*(?:"script"|'script'|script\b)/i;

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
  const html = applyCspNonce(await response.text(), nonce);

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
