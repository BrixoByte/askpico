const { createBlockRetiredSetupToken } = require('@pico/api');
const { getUserById } = require('~/models');

module.exports = createBlockRetiredSetupToken({ getUserById });
