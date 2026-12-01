const { CacheKeys } = require('pico-data-provider');
const { createPasskeyHandlers, compareSecret } = require('@pico/api');
const { checkBan } = require('~/server/middleware');
const { getLogStores } = require('~/cache');
const { getAppConfig } = require('~/server/services/Config/app');
const db = require('~/models');

module.exports = createPasskeyHandlers({
  checkBan,
  compare: compareSecret,
  getChallengeCache: () => getLogStores(CacheKeys.PASSKEY_CHALLENGE),
  getAppConfig,
  getUserById: db.getUserById,
  updateUser: db.updateUser,
  createPasskey: db.createPasskey,
  deletePasskey: db.deletePasskey,
  renamePasskey: db.renamePasskey,
  recordPasskeyUse: db.recordPasskeyUse,
  findPasskeysByUser: db.findPasskeysByUser,
  countPasskeysByUser: db.countPasskeysByUser,
  findPasskeyByCredentialId: db.findPasskeyByCredentialId,
  recordAuditEntry: db.recordAuditEntry,
});
