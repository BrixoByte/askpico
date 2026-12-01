type StorageName = 'localStorage' | 'sessionStorage';
type StorageHost = Pick<Window, StorageName>;

const STORAGE_NAMES: StorageName[] = ['localStorage', 'sessionStorage'];

/** A session-lived stand-in for Web Storage. Stored keys are reported as own enumerable
 * properties, as on a real `Storage`, so `Object.keys(localStorage)` keeps working. */
export function createMemoryStorage(): Storage {
  const items = new Map<string, string>();
  const storage: Storage = {
    get length() {
      return items.size;
    },
    key: (index: number) => Array.from(items.keys())[index] ?? null,
    getItem: (key: string) => items.get(String(key)) ?? null,
    setItem: (key: string, value: string) => {
      items.set(String(key), String(value));
    },
    removeItem: (key: string) => {
      items.delete(String(key));
    },
    clear: () => items.clear(),
  };

  return new Proxy(storage, {
    get: (target, property, receiver) => {
      if (typeof property !== 'string' || property in target) {
        return Reflect.get(target, property, receiver);
      }
      return items.get(property);
    },
    set: (target, property, value, receiver) => {
      if (typeof property !== 'string' || property in target) {
        return Reflect.set(target, property, value, receiver);
      }
      items.set(property, String(value));
      return true;
    },
    deleteProperty: (target, property) => {
      if (typeof property !== 'string' || property in target) {
        return Reflect.deleteProperty(target, property);
      }
      items.delete(property);
      return true;
    },
    ownKeys: () => Array.from(items.keys()),
    getOwnPropertyDescriptor: (_target, property) => {
      if (typeof property !== 'string' || !items.has(property)) {
        return undefined;
      }
      return { value: items.get(property), writable: true, enumerable: true, configurable: true };
    },
  });
}

function isAccessible(target: StorageHost, name: StorageName): boolean {
  try {
    return target[name] != null;
  } catch {
    return false;
  }
}

/**
 * A browser that denies Web Storage by policy throws a `SecurityError` from the
 * `localStorage`/`sessionStorage` getter itself, which would take down every reader in the
 * app. Where the getter throws, it is replaced with an in-memory storage for the page's
 * lifetime, so the app runs on defaults and remembers nothing across reloads.
 */
export function installStorageFallback(target: StorageHost): StorageName[] {
  return STORAGE_NAMES.filter((name) => {
    if (isAccessible(target, name)) {
      return false;
    }
    const fallback = createMemoryStorage();
    Object.defineProperty(target, name, {
      configurable: true,
      enumerable: true,
      get: () => fallback,
    });
    return true;
  });
}

/**
 * One-time rebrand migration: every persisted `librechat*` key (and the `LC_*`
 * debug flag and `lc-*` short-prefix families, e.g. `lc-rum-queue`) is copied to
 * its `pico*`/`PICO_*`/`pico-*` equivalent so the renamed readers find existing
 * data. The old keys are kept — a rollback to a build that reads them keeps
 * working — until a later release drops them. A copy only happens when the new
 * key is absent, so a value the new code already wrote wins. A third-party `lc-*`
 * key copied this way is inert: readers only consult the specific renamed keys.
 */
const MIGRATED_PREFIXES: ReadonlyArray<readonly [string, string]> = [
  ['librechat', 'pico'],
  ['LC_', 'PICO_'],
  ['lc-', 'pico-'],
];

export function migrateStorageBranding(target: StorageHost): void {
  for (const name of STORAGE_NAMES) {
    try {
      if (!isAccessible(target, name)) {
        continue;
      }
      const storage = target[name];
      const keys: string[] = [];
      for (let i = 0; i < storage.length; i++) {
        const key = storage.key(i);
        if (key != null) {
          keys.push(key);
        }
      }
      for (const key of keys) {
        for (const [from, to] of MIGRATED_PREFIXES) {
          if (!key.startsWith(from)) {
            continue;
          }
          const migrated = `${to}${key.slice(from.length)}`;
          if (storage.getItem(migrated) == null) {
            const value = storage.getItem(key);
            if (value != null) {
              storage.setItem(migrated, value);
            }
          }
          break;
        }
      }
    } catch {
      /* A store that cannot be enumerated gets no migration; readers run on defaults. */
    }
  }
}

if (typeof window !== 'undefined') {
  installStorageFallback(window);
  migrateStorageBranding(window);
}
