require('dotenv').config();

const { bootstrapCredentials } = require('@pico/api/credentials');

module.exports = bootstrapCredentials();
