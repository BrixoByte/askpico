# Security Gaps To Close Before Real Users

Status of the beta deployment (frontend on Cloudflare Pages, API on Railway, database on MongoDB Atlas).
Secret values are intentionally not recorded here.

## Open Issues

- **Atlas network access is open to the internet**
  - Current state: `0.0.0.0/0` allowed for the beta.
  - Risk: the MongoDB port is reachable from anywhere; only the database user password protects it.
  - Fix: restrict the access list to the Railway egress IPs (requires a static outbound IP plan), or keep the entry only during beta and remove it after.

- **Test database credentials were shared in chat**
  - Risk: the Atlas database user and password are present in the chat transcript and in Railway variables.
  - Fix: rotate the Atlas user password before real deployment and update `MONGO_URI` in Railway.

- **Backend API URL is publicly reachable**
  - Current state: `https://askpico-newapi-production.up.railway.app` responds to any client, including scripts.
  - Risk: CORS only restricts browsers. Protection depends entirely on authentication and authorization.
  - Fix: put the API behind a custom domain (for example `api.<domain>`) with Cloudflare proxy and WAF rules.

- **Registration policy not verified**
  - Risk: open self-service signup in beta could let anyone create accounts.
  - Fix: confirm `ALLOW_REGISTRATION` (or equivalent) is disabled, and create users through an admin flow.

- **Metrics endpoint secret not set**
  - Current state: `METRICS_SECRET` is unset; `/metrics` returns `401` without a secret.
  - Fix: set `METRICS_SECRET` in Railway.

- **Rate limiting and proxy trust not verified**
  - Risk: brute-force login attempts and abusive API traffic.
  - Fix: verify login and API rate limits are enabled, and confirm `TRUST_PROXY` matches the Railway proxy setup.

- **Frontend and backend are on different origins**
  - Current state: Pages proxies `/api/*` to Railway; the Railway URL is still reachable directly.
  - Risk: the origin split does not by itself block direct API access.
  - Fix: covered by the custom domain item above.

- **Config file not in the backend image**
  - Current state: `librechat.yaml` is missing in the Railway container, so default config applies.
  - Risk: unexpected endpoints or permissions may be enabled by default.
  - Fix: review the effective config and set the intended values through environment variables or a mounted config.

## Done

- `SERVE_FRONTEND=false` on the backend; frontend served only from Cloudflare Pages.
- Auth cookies, CORS allowlist (`CORS_ORIGINS`) and API origin injection implemented in the split commit `69d63f9`.
- Generated `CREDS_KEY`, `CREDS_IV`, `JWT_SECRET`, `JWT_REFRESH_SECRET` are stored as Railway variables, not in the repo.
