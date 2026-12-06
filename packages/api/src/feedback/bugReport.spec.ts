import type { Response } from 'express';
import { createBugReportController, BUG_REPORT_INVALID_CODE } from './bugReport';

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

function makeReq(body: unknown, user?: { id: string; tenantId?: string }) {
  return { body, user } as never;
}

describe('createBugReportController', () => {
  it('stores a valid report with user linkage and returns a bare acknowledgement', async () => {
    const createBugReport = jest.fn().mockResolvedValue({});
    const controller = createBugReportController({ createBugReport });
    const res = mockResponse();

    await controller(
      makeReq(
        {
          text: 'voice button freezes',
          deviceModel: 'TECNO CL6',
          osVersion: '16',
          appVersion: '1.0',
        },
        { id: 'user-1', tenantId: 'tenant-1' },
      ),
      res,
    );

    expect(res.statusCode).toBe(201);
    expect(res.body).toEqual({ ok: true });
    expect(createBugReport).toHaveBeenCalledWith(
      expect.objectContaining({
        user: 'user-1',
        tenantId: 'tenant-1',
        text: 'voice button freezes',
        deviceModel: 'TECNO CL6',
      }),
    );
  });

  it('accepts guest reports without a user', async () => {
    const createBugReport = jest.fn().mockResolvedValue({});
    const controller = createBugReportController({ createBugReport });
    const res = mockResponse();

    await controller(makeReq({ text: 'crash on open' }), res);

    expect(res.statusCode).toBe(201);
    expect(createBugReport).toHaveBeenCalledWith(expect.objectContaining({ user: undefined }));
  });

  it('rejects empty text with a stable code', async () => {
    const createBugReport = jest.fn();
    const controller = createBugReportController({ createBugReport });
    const res = mockResponse();

    await controller(makeReq({ text: '   ' }), res);

    expect(res.statusCode).toBe(400);
    expect((res.body as { code: string }).code).toBe(BUG_REPORT_INVALID_CODE);
    expect(createBugReport).not.toHaveBeenCalled();
  });

  it('rejects oversized text and never stores it', async () => {
    const createBugReport = jest.fn();
    const controller = createBugReportController({ createBugReport });
    const res = mockResponse();

    await controller(makeReq({ text: 'x'.repeat(4001) }), res);

    expect(res.statusCode).toBe(400);
    expect(createBugReport).not.toHaveBeenCalled();
  });

  it('drops non-string device fields instead of failing', async () => {
    const createBugReport = jest.fn().mockResolvedValue({});
    const controller = createBugReportController({ createBugReport });
    const res = mockResponse();

    await controller(makeReq({ text: 'bug', deviceModel: { evil: true } }), res);

    expect(res.statusCode).toBe(201);
    expect(createBugReport).toHaveBeenCalledWith(
      expect.objectContaining({ deviceModel: undefined }),
    );
  });

  it('returns a safe 500 without details when storage fails', async () => {
    const createBugReport = jest
      .fn()
      .mockRejectedValue(new Error('mongodb down with secret details'));
    const controller = createBugReportController({ createBugReport });
    const res = mockResponse();

    await controller(makeReq({ text: 'bug' }), res);

    expect(res.statusCode).toBe(500);
    expect(JSON.stringify(res.body)).not.toContain('mongodb');
    expect(JSON.stringify(res.body)).not.toContain('secret');
  });
});
