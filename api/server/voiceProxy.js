/**
 * WebSocket proxy for the merged voice pipeline (voice-service, python, internal port).
 *
 * The monolith runs the TTS service as a sibling process on LOOPBACK only; Railway
 * exposes a single public port, so upgrade requests for /v1/voice are piped at the
 * TCP level. No business logic here — this is transport wiring: the python service
 * owns auth, quota, admission control and the turn protocol. If the python process
 * is down the socket is destroyed and the app plays its prerecorded busy clip.
 */
const net = require('net');

const VOICE_PORT = parseInt(process.env.VOICE_INTERNAL_PORT || '8080', 10);
const VOICE_ENABLED = process.env.VOICE_PIPELINE !== 'false';

function attachVoiceProxy(server, logger) {
  if (!VOICE_ENABLED) {
    return;
  }
  server.on('upgrade', (req, socket, head) => {
    if (!req.url || !req.url.startsWith('/v1/voice')) {
      return; // not ours — other upgrade handlers (if any) keep their behavior
    }
    const upstream = net.connect(VOICE_PORT, '127.0.0.1');
    upstream.on('connect', () => {
      // Rebuild the exact HTTP upgrade request the client sent.
      const headers = Object.entries(req.headers)
        .map(([k, v]) => `${k}: ${v}`)
        .join('\r\n');
      upstream.write(`${req.method} ${req.url} HTTP/${req.httpVersion}\r\n${headers}\r\n\r\n`);
      if (head && head.length) {
        upstream.write(head);
      }
      upstream.pipe(socket);
      socket.pipe(upstream);
    });
    upstream.on('error', () => {
      socket.destroy();
    });
    socket.on('error', () => {
      upstream.destroy();
    });
  });
  logger.info(`Voice pipeline proxy attached: /v1/voice -> 127.0.0.1:${VOICE_PORT}`);
}

/**
 * Express middleware: HTTP (non-upgrade) voice endpoints — currently only the
 * warm-up ping — forwarded to the python service. Fire-and-forget from the app's
 * perspective; failures are soft (a cold model load is slow, never fatal).
 */
function voiceHttpProxy(req, res) {
  const payload = JSON.stringify(req.body || {});
  const upstream = net.connect(VOICE_PORT, '127.0.0.1');
  const CRLF = '\r\n';
  let settled = false;
  const finish = (code, body) => {
    if (!settled) {
      settled = true;
      res.status(code).type('application/json').send(body);
    }
  };
  upstream.setTimeout(8000);
  upstream.on('connect', () => {
    const head =
      'POST /v1/voice/warm HTTP/1.1' + CRLF +
      'Host: 127.0.0.1' + CRLF +
      'Content-Type: application/json' + CRLF +
      'Content-Length: ' + Buffer.byteLength(payload) + CRLF +
      'Connection: close' + CRLF + CRLF;
    upstream.write(head + payload);
  });
  const chunks = [];
  upstream.on('data', (c) => chunks.push(c));
  upstream.on('end', () => {
    const raw = Buffer.concat(chunks).toString('utf8');
    const split = raw.indexOf(CRLF + CRLF);
    const statusMatch = raw.match(/^HTTP\/\d\.\d (\d{3})/);
    finish(
      statusMatch ? parseInt(statusMatch[1], 10) : 502,
      split >= 0 ? raw.slice(split + 4) : '{"ok":false}',
    );
  });
  upstream.on('timeout', () => {
    upstream.destroy();
    finish(504, '{"ok":false,"code":"VOICE_TIMEOUT"}');
  });
  upstream.on('error', () => finish(503, '{"ok":false,"code":"VOICE_UNAVAILABLE"}'));
}

module.exports = { attachVoiceProxy, voiceHttpProxy };
