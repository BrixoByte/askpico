const { SystemRoles } = require('librechat-data-provider');
const { requireCreatorOrAdmin } = require('./requireCreatorOrAdmin');

const ownerOf = (info) => info?.author;

const run = async (middleware, req) => {
  const res = { status: jest.fn().mockReturnThis(), json: jest.fn().mockReturnThis() };
  const next = jest.fn();
  await middleware(req, res, next);
  return { res, next };
};

describe('requireCreatorOrAdmin', () => {
  const creatorId = '64b000000000000000000001';
  const otherId = '64b000000000000000000002';

  it('allows the creator to delete', async () => {
    const { next, res } = await run(requireCreatorOrAdmin({ getOwnerId: ownerOf }), {
      user: { id: creatorId, role: SystemRoles.USER },
      resourceAccess: { resourceInfo: { author: creatorId } },
    });
    expect(next).toHaveBeenCalled();
    expect(res.status).not.toHaveBeenCalled();
  });

  it('allows an admin to delete a resource created by someone else', async () => {
    const { next } = await run(requireCreatorOrAdmin({ getOwnerId: ownerOf }), {
      user: { id: otherId, role: SystemRoles.ADMIN },
      resourceAccess: { resourceInfo: { author: creatorId } },
    });
    expect(next).toHaveBeenCalled();
  });

  it('denies a non-creator user with 403', async () => {
    const { next, res } = await run(requireCreatorOrAdmin({ getOwnerId: ownerOf }), {
      user: { id: otherId, role: SystemRoles.USER },
      resourceAccess: { resourceInfo: { author: creatorId } },
    });
    expect(next).not.toHaveBeenCalled();
    expect(res.status).toHaveBeenCalledWith(403);
  });

  it('fails closed when the owner cannot be read', async () => {
    const { next, res } = await run(requireCreatorOrAdmin({ getOwnerId: ownerOf }), {
      user: { id: creatorId, role: SystemRoles.USER },
      resourceAccess: { resourceInfo: null },
    });
    expect(next).not.toHaveBeenCalled();
    expect(res.status).toHaveBeenCalledWith(403);
  });

  it('reads the owner through an async lookup', async () => {
    const getOwnerId = jest.fn(async () => creatorId);
    const { next } = await run(requireCreatorOrAdmin({ getOwnerId }), {
      user: { id: creatorId, role: SystemRoles.USER },
      resourceAccess: { resourceInfo: { _id: 'group' } },
    });
    expect(getOwnerId).toHaveBeenCalledWith({ _id: 'group' });
    expect(next).toHaveBeenCalled();
  });

  it('passes a lookup failure to next instead of allowing or hiding it', async () => {
    const failure = new Error('database unavailable');
    const { next, res } = await run(
      requireCreatorOrAdmin({
        getOwnerId: async () => {
          throw failure;
        },
      }),
      {
        user: { id: creatorId, role: SystemRoles.USER },
        resourceAccess: { resourceInfo: { _id: 'group' } },
      },
    );
    expect(next).toHaveBeenCalledWith(failure);
    expect(res.status).not.toHaveBeenCalled();
  });

  it('requires getOwnerId', () => {
    expect(() => requireCreatorOrAdmin({})).toThrow('getOwnerId is required');
  });
});
