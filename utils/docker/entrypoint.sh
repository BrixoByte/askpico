#!/bin/sh
set -eu

if [ "$(id -u)" -ne 0 ]; then
  exec "$@"
fi

mkdir -p /app/uploads/images /app/uploads/temp /app/data /app/api/logs /app/logs

if [ ! -f /app/uploads/.node-owner-migrated ]; then
  chown -R node:node /app/uploads
  touch /app/uploads/.node-owner-migrated
fi

# The split api-only image copies files as root, unlike the classic image which
# copies --chown=node:node. Ownership of the runtime write paths must therefore
# be enforced here, before dropping privileges; on the classic image these are
# already node-owned and the chown is a no-op.
chown node:node /app/api/logs /app/logs

chown node:node /app/uploads /app/uploads/images /app/uploads/temp
chmod 1777 /app/data

# Voice pipeline (merged monolith): python TTS service runs as a sibling process
# on loopback only. A crash of the voice service must never take down chat, so it
# runs under a tiny restart loop in the background, completely detached from the
# node process. Set VOICE_PIPELINE=false to disable entirely.
if [ "${VOICE_PIPELINE:-true}" != "false" ] && [ -d /srv/voice ]; then
  chown -R node:node /srv/voice || true
  cat > /usr/local/bin/pico-voice-loop <<'LOOP'
#!/bin/sh
# The node backend listens on Railway's $PORT (or 3080 locally); the voice
# pipeline reaches it over loopback for internal generation calls.
NODE_PORT="${PORT:-3080}"
export CHAT_BACKEND_URL="${CHAT_BACKEND_URL:-http://127.0.0.1:$NODE_PORT}"
while true; do
  /srv/venv/bin/python -m uvicorn app.main:app --host 127.0.0.1 --port "${VOICE_INTERNAL_PORT:-8189}" --workers 1 2>&1 | tee -a /app/logs/voice.log
  echo "voice-service exited code=$? — restarting in 2s" | tee -a /app/logs/voice.log
  sleep 2
done
LOOP
  chmod 755 /usr/local/bin/pico-voice-loop
  (cd /srv/voice && gosu node /usr/local/bin/pico-voice-loop &) 
fi

exec gosu node "$@"
