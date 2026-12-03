import { createMemoryStorage, installStorageFallback, migrateStorageBranding } from '../storage';

function deniedWindow(): Pick<Window, 'localStorage' | 'sessionStorage'> {
  const target = {} as Pick<Window, 'localStorage' | 'sessionStorage'>;
  for (const name of ['localStorage', 'sessionStorage']) {
    Object.defineProperty(target, name, {
      configurable: true,
      get() {
        throw new DOMException('denied', 'SecurityError');
      },
    });
  }
  return target;
}

describe('installStorageFallback', () => {
  it('leaves accessible storage untouched', () => {
    const storage = createMemoryStorage();
    const target = { localStorage: storage, sessionStorage: storage };
    expect(installStorageFallback(target)).toEqual([]);
    expect(target.localStorage).toBe(storage);
  });

  it('replaces a throwing getter with a working in-memory storage', () => {
    const target = deniedWindow();
    expect(() => target.localStorage).toThrow('denied');

    expect(installStorageFallback(target)).toEqual(['localStorage', 'sessionStorage']);

    target.localStorage.setItem('color-theme', 'dark');
    expect(target.localStorage.getItem('color-theme')).toBe('dark');
    target.sessionStorage.setItem('lc-rum-queue', '[]');
    expect(target.sessionStorage.getItem('lc-rum-queue')).toBe('[]');
    expect(target.localStorage.getItem('lc-rum-queue')).toBeNull();
    expect(target.localStorage).toBe(target.localStorage);
  });
});

describe('migrateStorageBranding', () => {
  it('copies librechat-prefixed keys to pico names in both stores', () => {
    const local = createMemoryStorage();
    const session = createMemoryStorage();
    local.setItem('librechat-pasted-text-file-ids', '["a"]');
    local.setItem('librechat:welcome-greeting-settled', '1');
    session.setItem('librechat-tab-session', 'tab-1');
    session.setItem('librechat-live-tab:tab-1', '{"seenAt":1}');

    migrateStorageBranding({ localStorage: local, sessionStorage: session });

    expect(local.getItem('pico-pasted-text-file-ids')).toBe('["a"]');
    expect(local.getItem('pico:welcome-greeting-settled')).toBe('1');
    expect(session.getItem('pico-tab-session')).toBe('tab-1');
    expect(session.getItem('pico-live-tab:tab-1')).toBe('{"seenAt":1}');
  });

  it('keeps the old keys so an earlier build still reads them', () => {
    const local = createMemoryStorage();
    local.setItem('librechat-live-tab:t', '{}');
    local.setItem('LC_FLAT_THREAD', 'false');
    local.setItem('lc-rum-queue', '[]');

    migrateStorageBranding({ localStorage: local, sessionStorage: createMemoryStorage() });

    expect(local.getItem('librechat-live-tab:t')).toBe('{}');
    expect(local.getItem('LC_FLAT_THREAD')).toBe('false');
    expect(local.getItem('lc-rum-queue')).toBe('[]');
    expect(local.getItem('pico-live-tab:t')).toBe('{}');
    expect(local.getItem('PICO_FLAT_THREAD')).toBe('false');
    expect(local.getItem('pico-rum-queue')).toBe('[]');
  });

  it('does not overwrite a value the new code already wrote', () => {
    const local = createMemoryStorage();
    local.setItem('librechat-rum-proxy', 'old');
    local.setItem('pico-rum-proxy', 'new');

    migrateStorageBranding({ localStorage: local, sessionStorage: createMemoryStorage() });

    expect(local.getItem('pico-rum-proxy')).toBe('new');
  });

  it('leaves unrelated keys alone', () => {
    const local = createMemoryStorage();
    local.setItem('color-theme', 'dark');
    local.setItem('side:width', '320');
    local.setItem('lang', '"en"');

    migrateStorageBranding({ localStorage: local, sessionStorage: createMemoryStorage() });

    expect(local.getItem('color-theme')).toBe('dark');
    expect(local.getItem('pico-theme')).toBeNull();
    expect(local).toHaveLength(3);
  });

  it('ignores a storage that throws on access', () => {
    const target = deniedWindow();
    expect(() => migrateStorageBranding(target)).not.toThrow();
  });
});

describe('createMemoryStorage', () => {
  it('implements the Storage methods', () => {
    const storage = createMemoryStorage();
    expect(storage.getItem('missing')).toBeNull();
    storage.setItem('a', '1');
    storage.setItem('b', '2');
    expect(storage).toHaveLength(2);
    expect(storage.key(1)).toBe('b');
    expect(storage.key(5)).toBeNull();
    storage.removeItem('a');
    expect(storage.getItem('a')).toBeNull();
    storage.clear();
    expect(storage).toHaveLength(0);
  });

  it('reports stored keys as own properties, as key-scanning readers expect', () => {
    const storage = createMemoryStorage();
    storage.setItem('textDraft_1', 'hello');
    storage.setItem('getItem', 'shadow');
    expect(Object.keys(storage)).toEqual(['textDraft_1', 'getItem']);
    expect(storage.textDraft_1).toBe('hello');
    expect(typeof storage.getItem).toBe('function');
    expect(storage.getItem('getItem')).toBe('shadow');
  });

  it('routes named-property writes and deletes through the stored items', () => {
    const storage = createMemoryStorage();
    storage.lastModel = 'gpt';
    expect(storage.getItem('lastModel')).toBe('gpt');
    expect(storage).toHaveLength(1);
    expect(Object.keys(storage)).toEqual(['lastModel']);
    delete storage.lastModel;
    expect(storage.getItem('lastModel')).toBeNull();
    expect(storage).toHaveLength(0);
  });
});
