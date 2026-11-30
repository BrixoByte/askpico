import { rootStatusHandler } from './rootStatus';

describe('rootStatusHandler', () => {
  it('responds 200 with a JSON status body', () => {
    const json = jest.fn();
    const status = jest.fn().mockReturnValue({ json });
    const res = { status } as unknown as Parameters<typeof rootStatusHandler>[1];

    rootStatusHandler({} as Parameters<typeof rootStatusHandler>[0], res);

    expect(status).toHaveBeenCalledWith(200);
    expect(json).toHaveBeenCalledWith({ status: 'ok' });
  });
});
