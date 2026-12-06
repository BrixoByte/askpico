import { isNativeAppRequest, NATIVE_CLIENT_HEADER } from './nativeClient';

describe('isNativeAppRequest', () => {
  it('accepts the android native client header', () => {
    expect(isNativeAppRequest({ headers: { [NATIVE_CLIENT_HEADER]: 'android' } })).toBe(true);
  });

  it('ignores header case and surrounding whitespace', () => {
    expect(isNativeAppRequest({ headers: { [NATIVE_CLIENT_HEADER]: ' Android ' } })).toBe(true);
  });

  it('rejects requests without the header', () => {
    expect(isNativeAppRequest({ headers: {} })).toBe(false);
  });

  it('rejects unknown clients and repeated header values', () => {
    expect(isNativeAppRequest({ headers: { [NATIVE_CLIENT_HEADER]: 'ios' } })).toBe(false);
    expect(
      isNativeAppRequest({ headers: { [NATIVE_CLIENT_HEADER]: ['android', 'android'] } }),
    ).toBe(false);
  });

  it('does not treat the OkHttp default user agent as a native client', () => {
    expect(isNativeAppRequest({ headers: { 'user-agent': 'okhttp/4.12.0' } })).toBe(false);
  });
});
