const path = require('path');
const {
  loadYaml,
  recordLoadedConfig,
  redactConfigSecretMaps,
  createCustomConfigLoader,
} = require('@pico/api');

const projectRoot = path.resolve(__dirname, '..', '..', '..', '..');
const defaultConfigPath = path.resolve(projectRoot, 'pico.yaml');
const legacyConfigPath = path.resolve(projectRoot, 'librechat.yaml');

module.exports = createCustomConfigLoader({
  loadLocal: loadYaml,
  defaultConfigPath,
  legacyConfigPath,
  redactConfig: redactConfigSecretMaps,
  onLoad: recordLoadedConfig,
});
