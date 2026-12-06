const express = require('express');
const {
  createUserPreferencesHandler,
  createPasswordChangeController,
  createProfileUpdateController,
  preAuthTenantMiddleware,
  requirePreAuthTenantContext,
  comparePassword,
  compareSecret,
  hashSecret,
} = require('@pico/api');
const {
  updateUserPluginsController,
  resendVerificationController,
  getTermsStatusController,
  acceptTermsController,
  verifyEmailController,
  requestEmailChangeController,
  confirmEmailChangeController,
  deleteUserController,
  getUserController,
} = require('~/server/controllers/UserController');
const {
  verifyEmailLimiter,
  emailChangeLimiter,
  emailChangeSubmissionLimiter,
  emailChangeSubmissionIpLimiter,
  verifyEmailSubmissionLimiter,
  passwordChangeLimiter,
  configMiddleware,
  strictConfigMiddleware,
  canDeleteAccount,
  requireJwtAuth,
} = require('~/server/middleware');

const settings = require('./settings');
const {
  updateUserStatefulCodeEnvironment,
  getUserById,
  updateUser,
  deleteAllUserSessions,
  awaitAuthUserDocEviction,
} = require('~/models');

const router = express.Router();

const updateUserPreferences = createUserPreferencesHandler({
  updateStatefulCodeEnvironment: updateUserStatefulCodeEnvironment,
});

/** Mobile account screen endpoints: display-name update and authenticated password change. */
const profileUpdateController = createProfileUpdateController({ updateUser });

const passwordChangeController = createPasswordChangeController({
  getUserById,
  comparePassword: (candidate, hash) =>
    comparePassword({ password: hash }, candidate, { compare: compareSecret }),
  hashPassword: hashSecret,
  updateUser,
  restampUpdateUser: updateUser,
  deleteAllUserSessions,
  awaitAuthUserDocEviction,
});

router.use('/settings', settings);
router.get('/', requireJwtAuth, getUserController);
router.patch('/preferences', requireJwtAuth, configMiddleware, updateUserPreferences);
router.patch('/profile', requireJwtAuth, profileUpdateController);
router.post('/password/change', requireJwtAuth, passwordChangeLimiter, passwordChangeController);
router.get('/terms', requireJwtAuth, getTermsStatusController);
router.post('/terms/accept', requireJwtAuth, acceptTermsController);
router.post('/plugins', requireJwtAuth, updateUserPluginsController);
router.delete('/delete', requireJwtAuth, canDeleteAccount, configMiddleware, deleteUserController);
router.post(
  '/email/change',
  requireJwtAuth,
  emailChangeLimiter,
  strictConfigMiddleware,
  requestEmailChangeController,
);
router.post(
  '/email/verify',
  emailChangeSubmissionIpLimiter,
  emailChangeSubmissionLimiter,
  confirmEmailChangeController,
);
router.post(
  '/verify',
  preAuthTenantMiddleware,
  requirePreAuthTenantContext,
  verifyEmailSubmissionLimiter,
  passwordChangeLimiter,
  verifyEmailController,
);
router.post(
  '/verify/resend',
  preAuthTenantMiddleware,
  requirePreAuthTenantContext,
  verifyEmailLimiter,
  resendVerificationController,
);

module.exports = router;
