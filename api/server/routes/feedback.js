const express = require('express');
const { createBugReportController } = require('@pico/api');
const { createBugReport } = require('~/models');
const optionalJwtAuth = require('~/server/middleware/optionalJwtAuth');
const { bugReportLimiter } = require('~/server/middleware');

const router = express.Router();

const bugReportController = createBugReportController({ createBugReport });

/** Android/web Help form (FINAL-PLAN §13.12). Auth optional: guests can report too. */
router.post(
  '/bug',
  optionalJwtAuth,
  bugReportLimiter,
  express.json({ limit: '20kb' }),
  bugReportController,
);

module.exports = router;
