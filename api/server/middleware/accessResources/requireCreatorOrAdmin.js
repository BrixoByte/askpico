const { SystemRoles } = require('librechat-data-provider');

/**
 * Restricts deletion to the resource's creator or an admin. Runs after an ACL middleware that
 * sets `req.resourceAccess.resourceInfo`. Fails closed when the owner cannot be read.
 *
 * @param {Object} options
 * @param {(resourceInfo: object | null | undefined) => unknown | Promise<unknown>} options.getOwnerId - Returns the creator ID
 * @returns {Function} Express middleware
 */
const requireCreatorOrAdmin = ({ getOwnerId }) => {
  if (typeof getOwnerId !== 'function') {
    throw new Error('requireCreatorOrAdmin: getOwnerId is required');
  }

  return async (req, res, next) => {
    if (req.user?.role === SystemRoles.ADMIN) {
      return next();
    }
    let ownerId;
    try {
      ownerId = await getOwnerId(req.resourceAccess?.resourceInfo);
    } catch (error) {
      return next(error);
    }
    if (ownerId != null && req.user?.id && String(ownerId) === String(req.user.id)) {
      return next();
    }
    return res.status(403).json({
      error: 'Forbidden',
      message: 'Only the creator or an admin can delete this resource',
    });
  };
};

module.exports = {
  requireCreatorOrAdmin,
};
