import type { TCustomConfig } from 'pico-data-provider';

export interface FeatureFlag {
  name: string;
  betaDefault: boolean;
  owner: 'ADMIN';
  description: string;
}

/** Lookup-only registry of beta feature gates. One entry per flag; the beta
 * default for every Group A and B module is off, so a missing override always
 * fails closed. */
export const featureFlags: readonly FeatureFlag[] = [
  { name: 'agents', betaDefault: false, owner: 'ADMIN', description: 'Agents and marketplace' },
  { name: 'mcpServers', betaDefault: false, owner: 'ADMIN', description: 'MCP servers' },
  { name: 'webSearch', betaDefault: false, owner: 'ADMIN', description: 'Web search' },
  { name: 'stt', betaDefault: false, owner: 'ADMIN', description: 'Speech to text' },
  { name: 'tts', betaDefault: false, owner: 'ADMIN', description: 'Text to speech' },
  { name: 'channels', betaDefault: false, owner: 'ADMIN', description: 'Channels (Slack and others)' },
  { name: 'imageGen', betaDefault: false, owner: 'ADMIN', description: 'Image generation' },
  { name: 'socialLogin', betaDefault: false, owner: 'ADMIN', description: 'Social login providers' },
  { name: 'ldapSaml', betaDefault: false, owner: 'ADMIN', description: 'LDAP and SAML authentication' },
  { name: 'vectorMemory', betaDefault: false, owner: 'ADMIN', description: 'Vector memory recall' },
  { name: 'codeInterpreter', betaDefault: false, owner: 'ADMIN', description: 'Code execution environments' },
  { name: 'userApiKeys', betaDefault: false, owner: 'ADMIN', description: 'User-managed API keys' },
  { name: 'customEndpoints', betaDefault: false, owner: 'ADMIN', description: 'Custom OpenAI-compatible endpoints' },
  { name: 'projects', betaDefault: false, owner: 'ADMIN', description: 'Projects' },
] as const;

const byName = new Map(featureFlags.map((flag) => [flag.name, flag]));

type FeatureConfig = Partial<TCustomConfig> | undefined;

/** Resolves one flag: the admin override in `features` wins when set, otherwise
 * the registry beta default applies. Unknown flags fail closed. Pure; the
 * caller supplies the loaded config. */
export function isFeatureEnabled(appConfig: FeatureConfig, name: string): boolean {
  const flag = byName.get(name);
  if (!flag) {
    return false;
  }
  const override = appConfig?.features?.[name as keyof NonNullable<TCustomConfig['features']>];
  if (typeof override === 'boolean') {
    return override;
  }
  return flag.betaDefault;
}
