import { injectApiOrigin, resolveApiOrigin } from './apiOrigin';

describe('resolveApiOrigin', () => {
  it('returns undefined when unset or blank', () => {
    expect(resolveApiOrigin(undefined)).toBeUndefined();
    expect(resolveApiOrigin('')).toBeUndefined();
    expect(resolveApiOrigin('   ')).toBeUndefined();
  });

  it('normalizes a valid origin without a trailing slash', () => {
    expect(resolveApiOrigin(' https://api.askpico.app/ ')).toBe('https://api.askpico.app');
  });

  it('rejects non-http(s), paths, and invalid URLs', () => {
    expect(() => resolveApiOrigin('ftp://api.askpico.app')).toThrow();
    expect(() => resolveApiOrigin('https://api.askpico.app/api')).toThrow();
    expect(() => resolveApiOrigin('not a url')).toThrow();
  });

  it('strips query and hash', () => {
    expect(resolveApiOrigin('https://api.askpico.app?x=1#y')).toBe('https://api.askpico.app');
  });
});

describe('injectApiOrigin', () => {
  it('leaves the shell unchanged when unset', () => {
    const html = '<html><head><title>x</title></head><body></body></html>';
    expect(injectApiOrigin(html, undefined)).toBe(html);
  });

  it('injects the origin meta into the head', () => {
    const html = '<html><head><title>x</title></head><body></body></html>';
    expect(injectApiOrigin(html, 'https://api.askpico.app')).toBe(
      '<html><head><meta name="pico-api-origin" content="https://api.askpico.app"><meta name="librechat-api-origin" content="https://api.askpico.app"><title>x</title></head><body></body></html>',
    );
  });

  it('does not inject twice', () => {
    const html =
      '<html><head><meta name="pico-api-origin" content="https://api.askpico.app"></head></html>';
    expect(injectApiOrigin(html, 'https://api.askpico.app')).toBe(html);
  });

  it('does not inject when only the legacy tag is present', () => {
    const html =
      '<html><head><meta name="librechat-api-origin" content="https://api.askpico.app"></head></html>';
    expect(injectApiOrigin(html, 'https://api.askpico.app')).toBe(html);
  });
});
