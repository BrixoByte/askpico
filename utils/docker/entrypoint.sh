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

exec su-exec node "$@"
