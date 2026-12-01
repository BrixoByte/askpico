const mongoose = require('mongoose');
const { createModels } = require('@pico/data-schemas');
const models = createModels(mongoose);

module.exports = { ...models };
