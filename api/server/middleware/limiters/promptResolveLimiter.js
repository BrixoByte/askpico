const { createPromptResolveLimiter } = require('@pico/api');

const promptResolveLimiter = createPromptResolveLimiter();

module.exports = { promptResolveLimiter };
