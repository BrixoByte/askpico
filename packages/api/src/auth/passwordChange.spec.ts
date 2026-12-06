import { CREDENTIAL_RETIREMENT_INCOMPLETE_CODE } from 'pico-data-provider';
import type { Response } from 'express';
import {
  createPasswordChangeController,
  PASSWORD_CHANGE_WRONG_CODE,
  PASSWORD_CHANGE_WEAK_CODE,
  PASSWORD_CHANGE_NO_PASSWORD_CODE,
} from './passwordChange';

function mockResponse() {
  const res = {
    statusCode: 200,
    body: undefined as unknown,
    status(code: number) {
      res.statusCode = code;
      return res;
    },
    json(payload: unknown) {
      res.body = payload;
      return res;
    },
  };
  return res as unknown as Response & { statusCode: number; body: unknown };
}

function makeDeps(overrides: Record<string, unknown> = {}) {
  return {
    getUserById: jest
      .fn()
      .mockResolvedValue({ _id: 'u1', password: 'hash', credentialsChangedAt: null }),
    comparePassword: jest.fn().mockResolvedValue(true),
    hashPassword: jest.fn().mockResolvedValue('newhash'),
    updateUser: jest.fn().mockResolvedValue({ _id: 'u1', credentialsChangedAt: new Date() }),
    restampUpdateUser: jest.fn().mockResolvedValue({}),
    deleteAllUserSessions: jest.fn().mockResolvedValue({ deletedCount: 2 }),
    awaitAuthUserDocEviction: jest.fn().mockResolvedValue(undefined),
    ...overrides,
  };
}

function makeReq(body: unknown, user = { id: 'u1' }) {
  return { body, user } as never;
}

describe('createPasswordChangeController', () => {
  it('changes the password and retires sessions', async () => {
    const deps = makeDeps();
    const controller = createPasswordChangeController(deps);
    const res = mockResponse();

    await controller(makeReq({ currentPassword: 'old-pass', newPassword: 'new-pass-123' }), res);

    expect(res.statusCode).toBe(200);
    expect(deps.updateUser).toHaveBeenCalledWith(
      'u1',
      expect.objectContaining({ password: 'newhash' }),
      expect.anything(),
    );
    expect(deps.deleteAllUserSessions).toHaveBeenCalledWith({ userId: 'u1' });
    expect(deps.awaitAuthUserDocEviction).toHaveBeenCalledWith('u1');
  });

  it('rejects a wrong current password without touching anything', async () => {
    const deps = makeDeps({ comparePassword: jest.fn().mockResolvedValue(false) });
    const controller = createPasswordChangeController(deps);
    const res = mockResponse();

    await controller(makeReq({ currentPassword: 'nope', newPassword: 'new-pass-123' }), res);

    expect(res.statusCode).toBe(400);
    expect((res.body as { code: string }).code).toBe(PASSWORD_CHANGE_WRONG_CODE);
    expect(deps.updateUser).not.toHaveBeenCalled();
    expect(deps.deleteAllUserSessions).not.toHaveBeenCalled();
  });

  it('rejects a weak new password', async () => {
    const deps = makeDeps();
    const controller = createPasswordChangeController(deps);
    const res = mockResponse();

    await controller(makeReq({ currentPassword: 'old', newPassword: 'short' }), res);

    expect(res.statusCode).toBe(400);
    expect((res.body as { code: string }).code).toBe(PASSWORD_CHANGE_WEAK_CODE);
    expect(deps.comparePassword).not.toHaveBeenCalled();
  });

  it('refuses federated accounts with no local password', async () => {
    const deps = makeDeps({
      getUserById: jest.fn().mockResolvedValue({ _id: 'u1', credentialsChangedAt: null }),
    });
    const controller = createPasswordChangeController(deps);
    const res = mockResponse();

    await controller(makeReq({ currentPassword: 'x', newPassword: 'new-pass-123' }), res);

    expect(res.statusCode).toBe(400);
    expect((res.body as { code: string }).code).toBe(PASSWORD_CHANGE_NO_PASSWORD_CODE);
  });

  it('reports incomplete retirement when session revocation fails after the write', async () => {
    const deps = makeDeps({
      deleteAllUserSessions: jest.fn().mockRejectedValue(new Error('mongo down')),
    });
    const controller = createPasswordChangeController(deps);
    const res = mockResponse();

    await controller(makeReq({ currentPassword: 'old', newPassword: 'new-pass-123' }), res);

    expect(res.statusCode).toBe(500);
    expect((res.body as { code: string }).code).toBe(CREDENTIAL_RETIREMENT_INCOMPLETE_CODE);
  });

  it('conflict on concurrent credential change returns 409 without retirement', async () => {
    const deps = makeDeps({ updateUser: jest.fn().mockResolvedValue(null) });
    const controller = createPasswordChangeController(deps);
    const res = mockResponse();

    await controller(makeReq({ currentPassword: 'old', newPassword: 'new-pass-123' }), res);

    expect(res.statusCode).toBe(409);
    expect(deps.deleteAllUserSessions).not.toHaveBeenCalled();
  });
});
