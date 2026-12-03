import { featureFlags, isFeatureEnabled } from './registry';

describe('feature flag registry', () => {
  it('ships every beta gate default-off', () => {
    expect(featureFlags.length).toBeGreaterThan(0);
    for (const flag of featureFlags) {
      expect(flag.betaDefault).toBe(false);
      expect(flag.owner).toBe('ADMIN');
    }
  });

  it('applies the beta default when no override is set', () => {
    expect(isFeatureEnabled(undefined, 'agents')).toBe(false);
    expect(isFeatureEnabled({}, 'agents')).toBe(false);
    expect(isFeatureEnabled({ features: {} }, 'agents')).toBe(false);
  });

  it('lets the admin override win over the default', () => {
    expect(isFeatureEnabled({ features: { agents: true } }, 'agents')).toBe(true);
    expect(isFeatureEnabled({ features: { agents: false } }, 'agents')).toBe(false);
  });

  it('fails closed for unknown flags', () => {
    expect(isFeatureEnabled({ features: { agents: true } }, 'doesNotExist')).toBe(false);
    expect(isFeatureEnabled(undefined, 'doesNotExist')).toBe(false);
  });

  it('leaves behavior unchanged when features is unset entirely', () => {
    const names = featureFlags.map((flag) => flag.name);
    for (const name of names) {
      expect(isFeatureEnabled({}, name)).toBe(false);
    }
  });
});
