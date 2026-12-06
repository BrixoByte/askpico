import type { Response } from 'express';
import { createProfileUpdateController, PROFILE_INVALID_NAME_CODE } from './profile';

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

describe('createProfileUpdateController', () => {
  it('updates a valid name', async () => {
    const updateUser = jest.fn().mockResolvedValue({ name: 'Ali' });
    const controller = createProfileUpdateController({ updateUser });
    const res = mockResponse();

    await controller({ body: { name: 'Ali' }, user: { id: 'u1' } } as never, res);

    expect(res.statusCode).toBe(200);
    expect(updateUser).toHaveBeenCalledWith('u1', { name: 'Ali' });
  });

  it('rejects empty and overlong names with a stable code', async () => {
    const updateUser = jest.fn();
    const controller = createProfileUpdateController({ updateUser });
    const res = mockResponse();

    await controller({ body: { name: '  ' }, user: { id: 'u1' } } as never, res);
    expect(res.statusCode).toBe(400);
    expect((res.body as { code: string }).code).toBe(PROFILE_INVALID_NAME_CODE);

    await controller({ body: { name: 'x'.repeat(81) }, user: { id: 'u1' } } as never, res);
    expect(res.statusCode).toBe(400);
    expect(updateUser).not.toHaveBeenCalled();
  });

  it('requires authentication', async () => {
    const controller = createProfileUpdateController({ updateUser: jest.fn() });
    const res = mockResponse();

    await controller({ body: { name: 'Ali' } } as never, res);

    expect(res.statusCode).toBe(401);
  });
});
