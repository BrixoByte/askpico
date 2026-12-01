const { logger } = require('@pico/data-schemas');
const { CacheKeys } = require('pico-data-provider');
const { createLinkedInstructionsResolver } = require('@pico/api');
const { promptService } = require('~/server/services/Prompts');
const { getLogStores } = require('~/cache');

/**
 * Shared resolver for an agent's `instructionsPrompt` link. Resolve and cache
 * logic lives in `@pico/api` (`createLinkedInstructionsResolver`); this
 * module wires in the LibreChat prompt service and the
 * `AGENT_LINKED_INSTRUCTIONS` cache namespace (`~/cache/getLogStores.js`).
 */
const linkedInstructionsResolver = createLinkedInstructionsResolver({
  promptService,
  cache: getLogStores(CacheKeys.AGENT_LINKED_INSTRUCTIONS),
  logger,
});

/** @returns {import('@pico/api').ResolveLinkedInstructions} */
function getLinkedInstructionsResolver() {
  return linkedInstructionsResolver;
}

module.exports = { getLinkedInstructionsResolver };
