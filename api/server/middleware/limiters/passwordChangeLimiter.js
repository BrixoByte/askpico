const rateLimit = require('express-rate-limit');
const { limiterCache, removePorts } = require('@pico/api');

/** Password change verifies the current password — bounded so a stolen access token
 * cannot brute-force the account password through it. */
const windowMs = 15 * 60 * 1000;
const max = 10;
const message = 'Too many password change attempts, please try again later.';

const passwordChangeLimiter = rateLimit({
  windowMs,
  max,
  handler: (req, res) => res.status(429).json({ message }),
  keyGenerator: removePorts,
  store: limiterCache('password_change_limiter'),
});

module.exports = passwordChangeLimiter;
