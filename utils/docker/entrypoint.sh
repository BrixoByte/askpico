#!/bin/sh
set -eu

if [ "$(id -u)" -ne 0 ]; then
  exec "$@"
fi

mkdir -p /app/uploads/images /app/uploads/temp /app/data

if [ ! -f /app/uploads/.node-owner-migrated ]; then
  chown -R node:node /app/uploads
  touch /app/uploads/.node-owner-migrated
fi

chown node:node /app/uploads /app/uploads/images /app/uploads/temp
chmod 1777 /app/data

exec su-exec node "$@"
