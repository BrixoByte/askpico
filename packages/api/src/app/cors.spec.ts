import { createCorsOptions, parseCorsOrigins } from './cors';

describe('parseCorsOrigins', () => {
  it('returns null when unset or blank', () => {
    expect(parseCorsOrigins(undefined)).toBeNull();
    expect(parseCorsOrigins('')).toBeNull();
    expect(parseCorsOrigins(' , ')).toBeNull();
  });

  it('splits on commas, trims whitespace, and drops empty entries', () => {
    expect(parseCorsOrigins(' https://go.askpico.app , https://admin.askpico.app,')).toEqual([
      'https://go.askpico.app',
      'https://admin.askpico.app',
    ]);
  });
});

describe('createCorsOptions', () => {
  const allow = (
    options: ReturnType<typeof createCorsOptions>,
    origin: string | undefined,
  ): boolean | undefined => {
    let result: boolean | undefined;
    options?.origin(origin, (_err, allowed) => {
      result = allowed;
    });
    return result;
  };

  it('returns undefined when unset, so cors() keeps its default behavior', () => {
    expect(createCorsOptions(undefined)).toBeUndefined();
    expect(createCorsOptions('')).toBeUndefined();
  });

  it('enables credentials and allows only the listed origins', () => {
    const options = createCorsOptions('https://go.askpico.app,https://admin.askpico.app');

    expect(options?.credentials).toBe(true);
    expect(allow(options, 'https://go.askpico.app')).toBe(true);
    expect(allow(options, 'https://admin.askpico.app')).toBe(true);
    expect(allow(options, 'https://evil.example')).toBe(false);
    expect(allow(options, 'https://go.askpico.app.evil.example')).toBe(false);
    expect(allow(options, undefined)).toBe(false);
  });
});
