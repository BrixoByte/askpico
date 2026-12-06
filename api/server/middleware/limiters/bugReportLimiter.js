const rateLimit = require('express-rate-limit');
const { limiterCache, removePorts } = require('@pico/api');

const windowMs = 60 * 60 * 1000;
const max = 10;
const message = 'Too many reports, please try again later.';

const bugReportLimiter = rateLimit({
  windowMs,
  max,
  handler: (req, res) => res.status(429).json({ message }),
  keyGenerator: removePorts,
  store: limiterCache('bug_report_limiter'),
});

module.exports = bugReportLimiter;
