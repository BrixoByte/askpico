// Starts a local MongoDB on 127.0.0.1:27017 so the default
// MONGO_URI=mongodb://127.0.0.1:27017/LibreChat in .env works unchanged.
// dbPath persists data to disk (./data/mongodb) — accounts/chats survive restarts.
import { mkdirSync } from 'node:fs';
import { resolve } from 'node:path';
import { MongoMemoryServer } from 'mongodb-memory-server';

const dbPath = resolve('./data/mongodb');
mkdirSync(dbPath, { recursive: true });

const mongod = await MongoMemoryServer.create({
  instance: {
    port: 27017,
    ip: '127.0.0.1',
    dbName: 'LibreChat',
    dbPath,
    storageEngine: 'wiredTiger',
  },
});

console.log(`[mongo-memory] MongoDB running at ${mongod.getUri()} (data: ${dbPath})`);

const shutdown = async () => {
  await mongod.stop();
  process.exit(0);
};
process.on('SIGINT', shutdown);
process.on('SIGTERM', shutdown);
