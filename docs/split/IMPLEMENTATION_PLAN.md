# Backend Split Implementation Plan

Scope: split the LibreChat backend (`api/` + `packages/api` + `packages/data-schemas`) so it can run standalone on Railway, with the frontend (`client/`) and admin panel kept in the repo for now.

Status of this document: read-only analysis. No source, config, or dependency files were changed. No install, build, or test commands were run (see Repository inventory, "Baseline status"). Items that could not be verified are marked **UNVERIFIED** and collected in Open questions.

Line numbers refer to the files as they exist on branch `main` at commit `4700c44`.

Note (2026-12-02): this analysis predates the Pico rebrand. Package names in the repo are now `@pico/api`, `@pico/client`, `@pico/chat`, `@pico/data-schemas` and `pico-data-provider` (see `docs/split/changetopico.md`); the `@librechat/*` and `librechat-data-provider` names below refer to the same packages. Wire identifiers now prefer `pico-*` names with `librechat-*` fallback.

---

## Repository inventory

### Scope limits of this inventory

- The LibreChat repo is the workspace `f:\Developer\Temp\librechat`.
- The admin panel lives in a separate directory, `f:\Developer\Temp\admin-panel`. It is outside the open workspace, so this plan only reads its `server.ts` and `package.json`. Its `src/` tree was not searched (**UNVERIFIED**).
- `.env` and `.env.temp` at the repo root were not opened, to avoid reading secrets. Only their presence and size were noted.

### Top-level layout

| Path | Purpose | Classification |
| --- | --- | --- |
| `api/` | Express backend (legacy wiring: routes, controllers, services, middleware). `api/server/index.js` is the entry point. | Backend |
| `packages/api/` | TypeScript backend logic (`@librechat/api`). Holds the server bootstrap helpers, auth/OAuth, security headers, CSP, timeouts. | Backend (shared) |
| `packages/data-schemas/` | Mongoose schemas and DB methods (`@librechat/data-schemas`). | Backend (shared, DB) |
| `packages/data-provider/` | Shared API types, endpoint URL builders, zod config schemas (`librechat-data-provider`). | Shared (frontend + backend) |
| `packages/client/` | Shared React primitives. | Frontend (shared) |
| `packages/chat/` | Chat state and message components (`@librechat/chat`). | Frontend (shared) |
| `packages/channel-gateway/` | Channel gateway package (Slack and similar). Not yet inspected. | Backend (**UNVERIFIED** role) |
| `client/` | React + Vite frontend. Build output goes to `client/dist`. | Frontend |
| `e2e/` | Playwright end-to-end, lighthouse, bombadil suites. | Tooling |
| `config/` | Operator CLI scripts (`add-balance.js`, `create-user.js`, migrations, and so on). | Tooling |
| `helm/` | Two charts: `helm/librechat` (28 items, `Chart.yaml`, `values.yaml`, `templates/`, `tests/`) and `helm/librechat-rag-api` (9 items, pgvector Postgres dependency, see `supabase-references.md`). Chart contents beyond the RAG Postgres references were not read (**UNVERIFIED**). | Deployment (**UNVERIFIED** details) |
| `docs/` | Repo docs (10 items; not inspected). | Docs |
| `scripts/` | Repo scripts (79 items; includes `static-checks.mts`, `sort-imports.mts`). | Tooling |
| `vendor/` | Vendored code. `vendor/code` is copied by the Dockerfile. | Build input |
| `redis-config/`, `otel/`, `search/`, `examples/`, `skill/`, `utils/` | Supporting configs and assets. Not inspected in depth. | Mixed (**UNVERIFIED**) |
| `.github/workflows/` | CI workflows (about 40 files). | CI |

### Monorepo and package manager

- Package manager: npm. `packageManager` is `npm@11.13.0` (`package.json`, line 5).
- Workspaces: `api`, `client`, `packages/*` (`package.json`, lines 9-13).
- Bun is also supported. `.bun-version` exists, and `b:*` scripts run Bun (`package.json`, lines 131-144).
- Orchestration: Turborepo (`turbo.json`; root script `build` at `package.json`, line 64).
- Node version: `.nvmrc` present (not read). The Dockerfile pins `node:24.22.3-alpine` (`Dockerfile`, line 4).

### Packages and apps

| Name | Path | Language | Entry point | Role |
| --- | --- | --- | --- | --- |
| `@librechat/backend` | `api/` | JavaScript (CJS) | `api/server/index.js` (`package.json` at root, line 45) | Backend server |
| `@librechat/api` | `packages/api/` | TypeScript | `packages/api/src/index.ts` (**UNVERIFIED** path; referenced via `require('@librechat/api')` at `api/server/index.js`, line 81) | Backend shared logic |
| `@librechat/data-schemas` | `packages/data-schemas/` | TypeScript | **UNVERIFIED** (not read) | DB schemas and methods |
| `librechat-data-provider` | `packages/data-provider/` | TypeScript | **UNVERIFIED** (not read) | Shared API types, URL builders |
| `@librechat/client` | `packages/client/` | TypeScript/React | **UNVERIFIED** | Shared UI primitives |
| `@librechat/chat` | `packages/chat/` | TypeScript/React | **UNVERIFIED** | Chat UI |
| `librechat-frontend` (client) | `client/` | TypeScript/React + Vite | `client/vite.config.ts` (read) | Frontend SPA |
| Admin panel | `f:\Developer\Temp\admin-panel` (external) | TypeScript, Bun + TanStack Start | `server.ts` (`admin-panel/server.ts`, lines 121-143) | Separate admin app |

Admin panel facts (external repo, verified from its `package.json` and `server.ts`):

- Name `librechat-admin-panel` (`admin-panel/package.json`, line 2).
- Runs on Bun (`start: bun server.ts`, line 13).
- Depends directly on `mongoose` 8.24.9 (line 51) and `librechat-data-provider` (line 48). It has a direct DB dependency. This is a coupling point (see Boundary map).
- `server.ts` serves a static build from `dist/client` and proxies other requests to a server handler (`admin-panel/server.ts`, lines 121-143). It refuses to start without `SESSION_SECRET` of at least 32 characters (lines 16-25).
- `docker-compose.yml` in this repo sets `API_SERVER_URL=http://api:${PORT:-3080}` for the admin panel (`docker-compose.yml`, line 53). The admin panel's `server.ts` does not read `API_SERVER_URL` (verified: not present in lines 1-154). How it reaches the backend is **UNVERIFIED**.

### Scripts (root `package.json`)

| Purpose | Script | Line |
| --- | --- | --- |
| Backend start (prod) | `backend`: `cross-env NODE_ENV=production node api/server/index.js` | 45 |
| Backend dev | `backend:dev` (nodemon) | 47 |
| Build all (turbo) | `build`: `npx turbo run build` | 64 |
| Build frontend (full) | `frontend`: builds data-provider, data-schemas, api, client-package, chat, then `client` | 66 |
| Build packages | `build:packages` | 63 |
| Test API | `test:api`: `cd api && npm run test:ci` | 107 |
| Test packages | `test:packages:api`, `test:packages:data-provider`, `test:packages:data-schemas`, `test:packages:chat` | 108-111 |
| Test all | `test:all` | 115 |
| Lint | `lint`: `npm run build:client-package && eslint . --pass-on-unpruned-suppressions` | 120 |
| Typecheck | `typecheck`: `npm run typecheck --workspaces --if-present` | 129 |
| Static checks | `static-checks`, `static-checks:full` | 127-128 |
| Deployed compose | `start:deployed` / `stop:deployed` (`deploy-compose.yml`) | 32-33 |

`api/package.json`:

- Name `@librechat/backend` (line 2). `start` only echoes "please run this from the root directory" (line 6).
- `test:ci`: `jest --ci --logHeapUsage` (line 10).

### Containers, compose, Helm, CI

- `Dockerfile` (single-stage on `node:24.22.3-alpine`, lines 4-83):
  - Runs `npm ci` (lines 38-57).
  - Copies the whole repo (line 59).
  - Runs `npm run frontend` at build time (line 64). The backend image therefore always contains the built frontend.
  - `EXPOSE 3080` (line 81), `ENV HOST=0.0.0.0` (line 82), `CMD ["npm", "run", "backend"]` (line 83).
  - Creates `client/public/images`, `logs`, `uploads`, `skill`, `data` (line 42). These are local writable paths.
- `Dockerfile.multi` (149 lines, verified): multi-stage build; copies `client/dist` into the API image (`Dockerfile.multi`, line 134); `CMD ["node", "server/index.js"]` in `/app/api` (line 148); `HOST=0.0.0.0` (line 147); uses uv 0.6.13 (line 113) where `Dockerfile` uses 0.9.5 (`Dockerfile`, line 16). It has the same R1 dependency on `client/dist`. Whether it is used in production is UNVERIFIED (open question).
- `docker-compose.yml`:
  - `api` service (lines 5-39): image `registry.librechat.ai/librechat-ai/librechat-dev:latest`, `MONGO_URI` `mongodb://mongodb:27017/LibreChat` (line 19), `MEILI_HOST` (line 20), `RAG_API_URL` (line 23). Volumes for `.env`, `images`, `uploads`, `logs`, `skill`, `data` (lines 31-39).
  - `admin-panel` service (lines 40-55): `VITE_API_BASE_URL=${DOMAIN_CLIENT:-http://localhost:3080}` (line 54), `SESSION_COOKIE_SECURE` (line 55).
  - `mongodb` (`mongo:8.0.20`, lines 56-63), `meilisearch` (lines 64-74), `vectordb` (`pgvector`, lines 75-84), `rag_api` (lines 85-96).
- Other compose files: `deploy-compose.yml`, `deploy-compose.langfuse-fanout.yml`, `docker-compose.override.yml.example`, `docker-compose.mongo-replica.yml`, `docker-compose.channels*.yml`, `docker-compose.slack-workspaces.yml`. Not inspected.
- CI workflows (names only, from `.github/workflows/`): `docker-smoke.yml`, `docker-publish.yml`, `backend-review.yml`, `static-checks.yml`, `helmcharts.yml`, `data-provider.yml`, `data-schemas.yml`, `client.yml`, `playwright-mock.yml`, `lighthouse.yml`, `channel-gateway.yml`, and others. Contents not inspected.

### Baseline status (Phase 0 input)

- Git: branch `main`, tracking `origin/main`, HEAD `4700c44` (`git log`). Verified with `git rev-parse --is-shallow-repository` (returns `true`) and `git rev-list --count HEAD` (returns `1`): only `4700c44` is reachable (author Danny Avila, 2026-11-19). Consequence for rollback: revert only commits made during the split work, and create a tag at `4700c44` as the restore point (tag creation is a state change and needs approval). Earlier history cannot be restored from this clone.
- Working tree: **not clean**. One untracked file: `scripts/mongo-memory.mjs`. Classification: keep out of the split branch and do not commit it. It is a local dev helper that starts `mongodb-memory-server` on `127.0.0.1:27017` with data in `./data/mongodb` (`scripts/mongo-memory.mjs`, lines 1-21). Nothing in `package.json`, compose, or docs references it (grep). `mongodb-memory-server` is not a root dependency (root `package.json` devDependencies, lines 185-223), so the script's import resolves only if installed transitively (**UNVERIFIED**). Owner decision: see `docs/split/open-questions.md`.
- Root contains log files `backend.log`, `backend-detached.log`, `frontend-build.log` (about 1.1 MB), `npm-ci.log`, `mongo-memory.log`. Whether they are tracked or gitignored was not checked (**UNVERIFIED**, `.gitignore` not read).
- Tests and lint: **not run**. The brief allowed read-only baseline runs. Running `npm ci`, `npm run build`, or jest was deferred because they change state (`node_modules`, build output, caches) and take a long time. Commands for Phase 0 are listed in the Phased plan.

---

## Backend deep dive

Entry point: `api/server/index.js` (736 lines). The file is CommonJS and calls `require('../config/credentials')` first (line 1).

### Bootstrap sequence

Verified order in `startServer()` (`api/server/index.js`, lines 208-635):

1. `waitForKeyvRedisClient()` (line 209). Blocks until the cache client is ready. If Redis is off, it should resolve immediately (**UNVERIFIED**).
2. `createMetrics(...)` (lines 210-224). `/metrics` is protected by `METRICS_SECRET`. Missing secret logs a warning (lines 225-227).
3. `connectDb()` (line 232). MongoDB connection. Failure is fatal (see the `startServer().catch` at lines 645-649).
4. `startCodeEnvironmentLifecycleReconciler` (line 235), `indexSync()` in background (lines 236-238). Non-fatal.
5. Express setup: `x-powered-by` disabled (line 240), `trust proxy` from `TRUST_PROXY` (lines 139, 241).
6. Security headers (lines 244-247). Tenant header warnings (lines 249-259).
7. `runAsSystem(seedDatabase)` (line 261). Seeds data. Fatal if it throws (no catch).
8. `sweepOrphanedPreviews` in background (lines 266-268).
9. `initializeFavorites(...)` (line 269-270), `getAppConfig({ baseOnly: true })` (line 271). Loads `librechat.yaml` through `loadCustomConfig`.
10. Role cache invalidation (lines 272-282).
11. SDK hosts, subagent routing, background task shutdown, agent event runtime (lines 283-290).
12. File storage init: `initializeFileStorage(appConfig)` (line 291).
13. Plugins and skills: `initializeDeploymentPlugins` (lines 295-298), `initializeDeploymentSkills` (lines 306-309), GitHub skill sync (line 310), skill deletion sweep (line 311), expired file sweep (line 312).
14. Tool approval hooks (lines 319-322).
15. `performStartupChecks(appConfig)` and `updateInterfacePermissions` (lines 323-331).
16. Routes are loaded only after startup checks, because rate limiters read `rateLimits` from `librechat.yaml` (lines 333-335, comment at 333-334).
17. **Frontend index.html is read synchronously** (lines 337-338):

    ```js
    const indexPath = path.join(appConfig.paths.dist, 'index.html');
    let indexHTML = fs.readFileSync(indexPath, 'utf8');
    ```

    If `client/dist/index.html` is missing, this throws and the process fails to start. This is the single biggest blocker for a backend-only deployment (see Risk register R1).
18. `DOMAIN_CLIENT` base href rewrite (lines 342-351), footer and color mode injection (lines 358-363), theme shell (lines 364-368), CSP policy (lines 370-371).
19. Route registration and middleware (lines 396-530). Details in the next section.
20. `app.listen(port, host, ...)` (line 551). Post-listen init runs in the callback (lines 573-618): MCP init (line 575), OAuth reconnect (line 576), endpoint overrides report (lines 579-585), `checkMigrations()` (line 586), memory diagnostics (lines 588-591), background responses (line 592), agent trigger service (lines 593-601), schedule engine (line 602), channel feedback and cleanup (lines 603-606). `serverReady = true` at line 617. On failure, `process.exit(1)` (line 622).
21. HTTP timeouts from env via `configureServerTimeouts(server)` (line 626). Logged at lines 627-632.
22. `setupGracefulShutdown(server)` (line 634).

Optional vs required (from the code):

- Required: `MONGO_URI` (`api/db/connect.js`, line 10-12, throws at require time), MongoDB reachability (line 232), `client/dist/index.html` (lines 337-338), `JWT_SECRET` and session secrets (**UNVERIFIED** exact enforcement, `performStartupChecks` not read).
- Optional, guarded by env: LDAP (`LDAP_URL` and `LDAP_USER_SEARCH_BASE`, lines 459-461), social login (`ALLOW_SOCIAL_LOGIN`, lines 449-451 and 463-465), telemetry (`telemetry.enabled`, lines 444-446 and 539-541), Redis (`USE_REDIS`, read via `cacheConfig`, line 401), compression (`DISABLE_COMPRESSION`, lines 433-437), memory diagnostics (`MEM_DIAG`, lines 589-591).
- Optional, with a warning: `METRICS_SECRET` (lines 225-227).

### Full HTTP route list

Mounts from `api/server/index.js` (lines 472-530). The concrete route files are in `api/server/routes/` and were not all read, so the auth level is UNVERIFIED for most. The auth level column is what the mount name suggests and must be confirmed per file.

| Mount | Line | Route module | Likely access (**UNVERIFIED** per route) |
| --- | --- | --- | --- |
| `/oauth` | 472 | `routes.oauth` | Public (OAuth callbacks) |
| `/api/auth` | 474 | `routes.auth` | Public login/register, then authenticated |
| `/api/insights` | 475 | `routes.insights` | Unknown |
| `/api/admin` | 476 | `routes.adminAuth` | Admin |
| `/api/admin/config` | 477 | `routes.adminConfig` | Admin |
| `/api/admin/code-environments` | 478 | `routes.adminCodeEnvironments` | Admin |
| `/api/code-environments` | 479 | `routes.codeEnvironments` | Authenticated |
| `/api/admin/langfuse` | 480 | `routes.adminLangfuse` | Admin |
| `/api/admin/grants` | 481 | `routes.adminGrants` | Admin |
| `/api/admin/groups` | 482 | `routes.adminGroups` | Admin |
| `/api/admin/roles` | 483 | `routes.adminRoles` | Admin |
| `/api/admin/skills` | 484 | `routes.adminSkills` | Admin |
| `/api/admin/users` | 485 | `routes.adminUsers` | Admin |
| `/api/admin/audit-log` | 486 | `routes.adminAuditLog` | Admin |
| `/api/actions` | 487 | `routes.actions` | Authenticated |
| `/api/keys` | 488 | `routes.keys` | Authenticated |
| `/api/api-keys` | 489 | `routes.apiKeys` | Authenticated |
| `/api/user` | 490 | `routes.user` | Authenticated |
| `/api/search` | 491 | `routes.search` | Authenticated |
| `/api/messages` | 492 | `routes.messages` | Authenticated |
| `/api/convos` | 493 | `routes.convos` | Authenticated |
| `/api/pull-requests` | 494 | `routes.pullRequests` | Authenticated |
| `/api/traces` | 495 | `routes.traces` | Authenticated |
| `/api/presets` | 496 | `routes.presets` | Authenticated |
| `/api/projects` | 497 | `routes.projects` | Authenticated |
| `/api/prompts` | 498 | `routes.prompts` | Authenticated |
| `/api/skills` | 499 | `routes.skills` | Authenticated |
| `/api/categories` | 500 | `routes.categories` | Authenticated |
| `/api/endpoints` | 501 | `routes.endpoints` | Authenticated |
| `/api/balance` | 502 | `routes.balance` | Authenticated |
| `/api/models` | 503 | `routes.models` | Authenticated |
| `/api/config` | 504 | `routes.config` (with `optionalJwtAuth`) | Public-optional |
| `/api/assistants` | 505 | `routes.assistants` | Authenticated |
| `/api/files` | 506 | `routes.files.initialize()` | Authenticated |
| `/images/` | 507-513 | `routes.staticRoute` + `createValidateImageRequest` | Authenticated or signed |
| `/api/share` | 514 | `routes.share` | Public-shared |
| `/api/roles` | 515 | `routes.roles` | Authenticated |
| `/api/agents/chat` | 516 | `rejectChatStartsUntilReady` gate | SSE entry |
| `/api/agents` | 517 | `routes.agents` | Authenticated (SSE streaming) |
| `/api/channels` | 518 | `routes.channels` | Authenticated |
| `/api/banner` | 519 | `routes.banner` | Public or authenticated |
| `/api/memories` | 520 | `routes.memories` | Authenticated |
| `/api/schedules` | 521 | `rejectScheduleWritesUntilReady` gate | Authenticated |
| `/api/permissions` | 522 | `routes.accessPermissions` | Authenticated |
| `/api/tags` | 524 | `routes.tags` | Authenticated |
| `/api/mcp` | 525 | `routes.mcp` | Authenticated |
| `/api/rum` | 526 | `routes.rum` | Unknown (RUM telemetry) |
| `/metrics` | 528 | `metricsRouter` | `METRICS_SECRET` bearer (`createMetrics`, lines 210-227) |
| `/api` | 530 | `routes.openapi` | Public (OpenAPI doc) |
| `/api/*` (unmatched) | 533 | `apiNotFound` | n/a |
| `*` (SPA fallback) | 536 | `createSpaFallback(sendIndexHtml)` | Public, serves `index.html` |

Per-route auth, verified in this pass (`api/server/routes/`). Everything not listed remains UNVERIFIED:

- `banner.js` line 8: `optionalJwtAuth` (public with optional user).
- `endpoints.js` lines 10-17: `requireJwtAuth` and `configMiddleware` on all three routes.
- `models.js` line 6: `requireJwtAuth`.
- `settings.js` lines 42-54: `requireJwtAuth` on every favorites, pinned-order, and skill-state route.
- `share.js`: `optionalJwtAuth` on config, get, and file routes (lines 347, 364, 467, 511, 535); `requireJwtAuth` on fork (line 416), list (line 560), link (line 609), create (line 633), patch (line 701), and delete (line 766).
- `mcp.js`: `requireJwtAuth` on tools (line 124), OAuth tokens and status (lines 745, 805), bind (line 782), cancel (line 842), connection status (lines 941, 1006), auth values (line 1076), and servers (line 1144).
- `rum.js` lines 23-37: OTLP proxy protected by `requireRumProxyAuth`, a rate limiter, and `requireRumProxyEnabled`. It is not JWT-based.
- `static.js` line 9: serves `paths.imageOutput` with no JWT in the file. Images are guarded upstream by `createValidateImageRequest` (`api/server/index.js`, lines 507-513). The guard's contents are UNVERIFIED.
- `auth.js` (13 references) mixes public login with authenticated routes. Not classified per route.
- `routes/admin/*.js`: each file references the auth middleware twice. The role check (admin capability) per file is UNVERIFIED.

Health and readiness (defined before middleware, so they bypass the request pipeline):

- `GET /health` returns `OK` (`api/server/index.js`, line 396).
- `GET /livez` returns `OK` (line 397). Liveness only.
- `GET /readyz` uses `createReadinessHandler(() => serverReady, ...)` (lines 398-405). Checks `serverReady` and Redis state. Implementation: `packages/api/src/app/readiness.ts` (lines 54-60).

### Middleware chain (in order)

From `api/server/index.js` lines 240-530:

1. `securityHeaders` from `createSecurityHeaders()` (line 246). Env: `SECURITY_HEADERS` (`packages/api/src/security/headers.ts`, line 174-177).
2. `requestContextMiddleware` (line 408).
3. `agentStartupIngressMiddleware` on `/api/agents/chat` (line 409).
4. `metricsMiddleware` (line 410).
5. `noIndex` (line 411).
6. `express.json` limit 3 MB, via `excludeRumBodyParser` (line 412). `express.urlencoded` 3 MB (line 413).
7. `handleJsonParseError` (line 414).
8. Express 5 `req.query` shim (lines 420-427).
9. `createRequestSanitizer(mongoSanitize)` (line 429).
10. **`cors()` with no options (line 430)**. Allows all origins. No env control. See Risk R2.
11. `cookieParser()` (line 431).
12. `compression()` unless `DISABLE_COMPRESSION` (lines 433-437).
13. `/index.html` via `sendIndexHtml` (line 439). Static serving with `staticCache` for `dist`, `fonts`, `assets` (lines 440-442).
14. Telemetry middleware, if enabled (lines 444-446).
15. `agentStartupTelemetryMiddleware` (line 447).
16. `passport.initialize()`, `jwtLogin`, `passportLogin` (lines 454-456). LDAP conditional (lines 459-461). Social login conditional (lines 463-465).
17. `capabilityContextMiddleware` (line 468).
18. `preAuthTenantMiddleware` on `/oauth`, `/api/auth`, `/api/pull-requests`, `/api/config`, `/api/share` (lines 472, 474, 494, 504, 514).
19. `optionalJwtAuth` on `/api/config` (line 504).
20. Error controller `ErrorController` last (line 543). Telemetry error middleware before it (lines 539-541).

Auth enforcement per route is inside each route module (**UNVERIFIED**, not read).

### Session and auth mechanism

Verified:

- Access is JWT via Passport `jwtLogin()` and `passportLogin()` (`api/server/index.js`, lines 454-456). Strategies live in `api/strategies/` (not all read).
- Refresh and session tokens are set as cookies. `setLocalSessionCookies`, `setRefreshTokenCookie`, and `setOpenIDMarkerCookies` are called from `api/server/services/AuthService.js` (imports, lines 20-28; usage around lines 699-704).
- Cookie options in `packages/api/src/oauth/csrf.ts`:
  - `secure: shouldUseSecureCookie()` on every cookie (lines 70, 97-98, 119, 155, 221, 271).
  - `sameSite: 'strict'` for session, hint, and token-provider cookies (lines 71, 98, 120, 156).
  - `sameSite: 'lax'` for OAuth CSRF and session cookies (lines 222, 272).
  - **No `domain` attribute is set.** Cookies are host-only.
  - `httpOnly: true` on the auth cookies (lines 69, 118, 154, 220, 270).
- `shouldUseSecureCookie()` (`packages/api/src/oauth/csrf.ts`, lines 22-33): explicit `SESSION_COOKIE_SECURE` wins. Otherwise it is `true` in production, unless `DOMAIN_SERVER` is a localhost-style hostname.
- `DOMAIN_CLIENT` and `DOMAIN_SERVER` are read in `api/server/services/AuthService.js` (lines 65-68). They build email verification and reset links (lines 288-290, 550).
- `api/server/socialLogins.js` (lines 55-61, 130-136): `express-session` with `secure: shouldUseSecureCookie()`, store from `getLogStores(...)`.
- Session expiry: `SESSION_EXPIRY` (`AuthService.js`, line 696) and `DEFAULT_SESSION_EXPIRY` (`socialLogins.js`, line 10 import).
- OpenID: access tokens are read from the server-side session first, then from cookies `openid_access_token`, `openid_id_token`, `refreshToken` (`api/strategies/openIdJwtStrategy.js`, lines 267-278). Pre-existing comment at line 267 says tokens are kept server-side to avoid large cookies.
- Refresh and rotation logic: **UNVERIFIED** beyond the above (`/api/auth/refresh` handler not read).

### Streaming endpoints (SSE)

- Agent chat SSE is set up in `api/server/routes/agents/index.js` (the file reviewed is at lines 307-316):
  - `Content-Type: text/event-stream` (line 310).
  - `Cache-Control: no-cache, no-transform` (line 311).
  - `Connection: keep-alive` (line 312).
  - `X-Accel-Buffering: no` (line 313). Tells nginx-style proxies not to buffer.
  - `Content-Encoding: identity` (line 309), so compression does not buffer the stream.
  - `res.flushHeaders()` (line 315). A keepalive runs at a default interval until config is read (line 317-318).
- Generation stream manager is configured in `configureGenerationStreams()` (`api/server/index.js`, lines 167-203). Uses `createStreamServices()` and `GenerationJobManager`. Whether the stream store is in-memory or Redis depends on `USE_REDIS` (**UNVERIFIED** default).
- HTTP timeouts are env-driven (`packages/api/src/app/server.ts`):
  - `HTTP_KEEP_ALIVE_TIMEOUT_MS`, `HTTP_KEEP_ALIVE_TIMEOUT_BUFFER_MS`, `HTTP_HEADERS_TIMEOUT_MS`, `HTTP_REQUEST_TIMEOUT_MS` (lines 48-51).
  - `headersTimeout` is clamped to `requestTimeout` (lines 17-32).
  - Applied from `index.js` line 626.
- Graceful shutdown stops active generations and closes SSE streams (`api/server/index.js`, lines 181-189).

### Database layer

- Engine: MongoDB via Mongoose (`api/db/connect.js`).
- Connection: `MONGO_URI` read once at module load (`api/db/connect.js`, line 6). Missing URI throws (lines 10-12).
- Pool: `MONGO_MAX_POOL_SIZE` (line 14).
- Connect with `mongoose.connect(MONGO_URI, opts)` (line 68). Connection is cached on `global.mongoose` (lines 36-37).
- TLS options for Atlas: `opts` built at lines 43-63 (**UNVERIFIED** contents of `opts`; TLS flags not confirmed).
- Models and schemas: `packages/data-schemas/src/schema/*.ts` (for example `balance.ts`, verified). `createModels(mongoose)` is called in `api/db/index.js` (line 2, 6-8).
- Migrations: scripts in `config/migrate-*.js` (root `package.json`, lines 147-169). Run manually via npm scripts. Also `checkMigrations()` at startup (`api/server/index.js`, line 586; **UNVERIFIED** whether it blocks).
- Seed: `seedDatabase` at startup (line 261).
- Search index sync: `indexSync()` (`api/db/index.js` line 11, called at `api/server/index.js` lines 236-238). Background, non-fatal.
- Redis: optional. `USE_REDIS`, `REDIS_URI`, `USE_REDIS_CLUSTER` (root `package.json` scripts, lines 51-54).

### External services

Verified from code paths. Full env list per service needs a grep pass (**UNVERIFIED** beyond what is listed).

| Service | Env read | Missing behavior | Evidence |
| --- | --- | --- | --- |
| MongoDB | `MONGO_URI`, `MONGO_MAX_POOL_SIZE` | Process fails at require time | `api/db/connect.js` lines 6-12 |
| Meilisearch | `MEILI_HOST`, `MEILI_MASTER_KEY` (compose) | Search disabled; "Meilisearch error, search will be disabled" | `api/server/index.js` lines 669-672; `docker-compose.yml` lines 20, 72 |
| RAG API | `RAG_API_URL`, `RAG_PORT` | **UNVERIFIED** | `docker-compose.yml` lines 22-23 |
| Redis | `USE_REDIS`, `REDIS_URI`, `USE_REDIS_CLUSTER` | Falls back to in-memory (**UNVERIFIED**) | `package.json` lines 51-54; `api/server/index.js` lines 209, 401 |
| Email (SMTP) | `EMAIL_ENCRYPTION` and SMTP vars | Email features unavailable (**UNVERIFIED**) | `api/server/utils/sendEmail.js` lines 119-125 |
| Firebase CDN | `FIREBASE_API_KEY`, `FIREBASE_AUTH_DOMAIN`, `FIREBASE_PROJECT_ID`, `FIREBASE_STORAGE_BUCKET`, `FIREBASE_MESSAGING_SENDER_ID` | **UNVERIFIED** | `packages/api/src/cdn/firebase.ts` lines 15-20 |
| OAuth / social (Google, GitHub, etc.) | `ALLOW_SOCIAL_LOGIN`, `JWT_SECRET` | Social login disabled with a warning | `api/server/index.js` lines 449-451, 463-465; `api/server/socialLogins.js` lines 86-87 |
| OpenID | `OPENID_*` (**UNVERIFIED**) | **UNVERIFIED** | `api/strategies/openIdJwtStrategy.js` |
| LDAP | `LDAP_URL`, `LDAP_USER_SEARCH_BASE` | LDAP strategy not registered | `api/server/index.js` lines 459-461 |
| CloudFront | `cookieDomain`, `imageSigning` (config) | Cookies skipped with reason | `api/server/services/AuthService.js` lines 597-609 |
| Metrics | `METRICS_SECRET` | `/metrics` returns 401 | `api/server/index.js` lines 225-227 |
| Telemetry (OpenTelemetry, Langfuse) | `telemetry.enabled` (**UNVERIFIED** env) | Disabled | `api/server/index.js` lines 444-446 |
| MCP servers | `librechat.yaml` (`initializeMCPs`) | **UNVERIFIED** | `api/server/index.js` line 575 |
| File storage (local, S3, Azure, Firebase) | `initializeFileStorage(appConfig)` (line 291) | **UNVERIFIED** strategy selection | `packages/api/src/...` (not read) |

### Serving the frontend build

- Paths come from `api/config/paths.js` (verified):
  - `dist` = `client/dist` (line 7).
  - `fonts` = `client/public/fonts` (line 9), `assets` = `client/public/assets` (line 10), `imageOutput` = `client/public/images` (line 11).
  - `uploads` = `<root>/uploads` (line 5).
- Static serving: `staticCache(appConfig.paths.dist)` and two more calls (`api/server/index.js` lines 440-442). `staticCache` is `api/server/utils/staticCache.js`. In non-production it sets no-cache headers (lines 24-30).
- SPA fallback: `createSpaFallback(sendIndexHtml)` (`api/server/index.js` line 536; source at `api/server/utils/fallback.js`, **UNVERIFIED** contents).
- `index.html` is rewritten per request (`sendIndexHtml`, lines 373-394): language, query devtools, CSP nonce.
- `DOMAIN_CLIENT` rewrites `<base href>` for a subpath deployment (lines 340-351). The code logs `Setting base href to ...` when the subpath is not `/`.
- Build-time coupling: the Dockerfile runs `npm run frontend` (line 64). The backend image cannot run without `client/dist`.

### Places that read `process.env` directly, or hardcode hosts, ports, domains, or URLs

Verified in the files read. A full repo count was not produced (the search output is too large for this pass, and `packages/api/src` was only partly searched). Full enumeration is UNVERIFIED and is a Phase 3 task.

| File | Line(s) | Variable or value | Note |
| --- | --- | --- | --- |
| `api/server/index.js` | 134 | `PORT`, `HOST`, `ALLOW_SOCIAL_LOGIN`, `DISABLE_COMPRESSION`, `TRUST_PROXY` | Read once |
| `api/server/index.js` | 137 | `port` default `3080` | Hardcoded default |
| `api/server/index.js` | 138 | `host` default `'localhost'` | On Railway, `HOST` must be `0.0.0.0` |
| `api/server/index.js` | 139 | `trusted_proxy` default `1` | |
| `api/server/index.js` | 171 | `STREAM_KEEP_COMPLETED_JOBS` | |
| `api/server/index.js` | 225 | `METRICS_SECRET` | |
| `api/server/index.js` | 249, 254 | `TRUST_TENANT_HEADER`, `TENANT_ISOLATION_STRICT` | Security warnings |
| `api/server/index.js` | 342-343 | `DOMAIN_CLIENT` | Base href |
| `api/server/index.js` | 359 | `CUSTOM_FOOTER` | |
| `api/server/index.js` | 449, 463 | `ALLOW_SOCIAL_LOGIN` | |
| `api/server/index.js` | 459-460 | `LDAP_URL`, `LDAP_USER_SEARCH_BASE` | |
| `api/server/index.js` | 557-562 | Log text uses `localhost` | Cosmetic |
| `api/server/index.js` | 589 | `MEM_DIAG` | |
| `api/server/index.js` | 696 | `CONTINUE_ON_UNCAUGHT_EXCEPTION` | |
| `api/config/paths.js` | 4-13 | Paths computed from `__dirname` | Not env, but hardcoded to repo layout |
| `api/db/connect.js` | 6, 14 | `MONGO_URI`, `MONGO_MAX_POOL_SIZE` | |
| `api/server/services/AuthService.js` | 65-68 | `DOMAIN_CLIENT`, `DOMAIN_SERVER` | |
| `api/server/services/AuthService.js` | 551 | `APP_TITLE` | |
| `api/server/services/AuthService.js` | 696 | `SESSION_EXPIRY` | |
| `api/server/socialLogins.js` | 86 | `JWT_SECRET` | |
| `api/server/controllers/UserController.js` | 72 | `DOMAIN_CLIENT` default `http://localhost:3080` | Hardcoded default |
| `api/server/controllers/UserController.js` | 73 | `APP_TITLE` | |
| `packages/api/src/oauth/csrf.ts` | 23, 29 | `SESSION_COOKIE_SECURE`, `DOMAIN_SERVER`, `NODE_ENV` | Cookie security |
| `packages/api/src/security/headers.ts` | 174 | `SECURITY_HEADERS` | |
| `packages/api/src/security/csp.ts` | 200-201 | `CSP_ENABLED` | |
| `packages/api/src/app/server.ts` | 48-51 | `HTTP_KEEP_ALIVE_TIMEOUT_MS`, `HTTP_KEEP_ALIVE_TIMEOUT_BUFFER_MS`, `HTTP_HEADERS_TIMEOUT_MS`, `HTTP_REQUEST_TIMEOUT_MS` | Timeouts |
| `packages/api/src/cdn/firebase.ts` | 16-20 | `FIREBASE_*` | |
| `packages/api/src/...` (auth/email) | n/a | `clientDomain` passed in | `packages/api/src/auth/email.ts` line 178; `emailChangeStore.ts` line 94 |
| `packages/data-provider/src/api-endpoints.ts` | 7-21 | Browser base URL from `<base href>` | Frontend, runtime |
| `client/vite.config.ts` | 39-45 | `BACKEND_PORT` (default 3080), `HOST` | Dev proxy target |
| `client/vite.config.ts` | 60-61 | `HOST` (default `localhost`), `PORT` (default 3090) | Dev server |
| `client/vite.config.ts` | 58-59 | `VITE_ALLOWED_HOSTS` | Dev only |
| `client/vite.config.ts` | 75-76 | `envDir: '../'`, `envPrefix: ['VITE_', 'SCRIPT_', 'DOMAIN_', 'ALLOW_', 'REACT_APP_THEME_']` | Exposes prefixed vars to the bundle (see R6) |
| `Dockerfile` | 82 | `HOST=0.0.0.0` | Required for container networking |
| `docker-compose.yml` | 18-30, 53-55 | Internal hosts (`mongodb`, `meilisearch`, `rag_api`, `api`) | Compose-only |

---

## Frontend and admin coupling

### How the frontend calls the backend

- Base URL: `packages/data-provider/src/api-endpoints.ts`, lines 7-21.
  - `BASE_URL` is set from `<base href>` in the HTML document at module load in the browser (line 15-16). Default `/`.
  - Trailing slash removed (lines 19-21).
  - `apiBaseUrl()` returns it (line 23). Most endpoint builders prefix `BASE_URL`, for example `/api/messages` (line 78), `/api/share` (line 129), `/api/keys` (line 151), `/api/convos` (line 174).
- Request wrapper: `packages/data-provider/src/request.ts`. Strips the base path from the current pathname (lines 100-115). Login redirect uses `endpoints.apiBaseUrl()` (lines 256, 329, 334).
- Data service: `packages/data-provider/src/data-service.ts`, uses `request.get/post/...` with `endpoints.apiBaseUrl()` prefixes (for example lines 267-281, 458-465).
- Vite dev proxy: `client/vite.config.ts`, lines 63-72, proxies `/api` and `/oauth` to `backendURL` (lines 39-45).

Resolution: the base URL is resolved at **runtime in the browser** from the HTML `<base href>`. The server writes that tag (`api/server/index.js` lines 340-351 for `DOMAIN_CLIENT`; the static `client/index.html` ships `base href="/"`, **UNVERIFIED**). That is a runtime decision made by the backend, not a build-time value. The plan's Phase 4 wording ("configurable at build time with a same-origin default") does not match the current design. Keep the runtime model and make the value configurable through `DOMAIN_CLIENT`, which needs no rebuild.

### Cookie and auth assumptions in the frontend

- The frontend relies on cookies set by the backend (`httpOnly`, `SameSite=Strict` for session cookies, see csrf.ts lines 68-72). Requests are same-origin in the current bundled deployment, so cookies flow automatically.
- If the frontend moves to another origin, `SameSite=Strict` cookies are sent only for same-site requests. A same-site check is by registrable domain (eTLD+1). `app.example.com` and `api.example.com` are same-site. `*.up.railway.app` default domains are on the public suffix list, so two Railway subdomains are cross-site (**general web platform behavior, not verified in this repo**).
- 401 and 403 handling: **UNVERIFIED** (the client error handling in `client/src/...` was not read).
- `request.ts` lines 246-265 and 326-335 redirect the browser to the login path via `window.location.href` after auth failures. This is a client-side redirect to `apiBaseUrl()`.

### Shared code from the backend package

- `packages/data-provider` is imported by both the backend (`require('librechat-data-provider')`, for example `api/server/index.js` line 16) and the frontend. It is shared. It is the source of `CacheKeys`, `SystemRoles`, `SESSION_HINT_COOKIE`, endpoint URL builders, and zod config schemas (`packages/data-provider/src/config.ts`).
- `packages/api` (`@librechat/api`) is backend-only per its name, but `client/vite.config.ts` line 7 imports `THEME_BOOT_FILE` from `librechat-data-provider`. This is data-provider, not packages/api.
- `packages/data-schemas` (`@librechat/data-schemas`) is backend-only.
- `client/vite.config.ts` line 14 imports `./src/Providers/bootVersion.ts` and line 15 `./src/locales/resolve.ts`. Those are client-internal.

### Routing: admin UI

- The admin **backend** is inside this repo. Routes `/api/admin/*` are mounted in `api/server/index.js` lines 476-486 and implemented in `packages/api/src/admin/`.
- The admin **UI** is a separate app in `f:\Developer\Temp\admin-panel`, served by Bun on its own port (default 3000, `docker-compose.yml` lines 43-44). It is not a route inside the main client.
- Whether the in-repo `client/` also has admin screens: **UNVERIFIED** (not searched).
- Admin panel and backend coupling:
  - The admin panel has `mongoose` as a direct dependency (`admin-panel/package.json` line 51). It may read or write the DB directly, bypassing the backend API. This must be confirmed in `admin-panel/src/` (**UNVERIFIED**, search blocked outside the workspace). If it does, the split must treat the shared DB as an API surface.
  - The admin panel's `server.ts` does not read `API_SERVER_URL` (see Repository inventory).
  - `VITE_API_BASE_URL` is passed by compose (`docker-compose.yml` line 54). This is a build-time `VITE_` value for the admin panel, and its use is **UNVERIFIED**.
  - Its session uses `SESSION_SECRET` (`admin-panel/server.ts` lines 16-25), which is separate from the backend `JWT_SECRET`.

### Places that assume the same port or domain

- `api/server/index.js` line 138 defaults `host` to `localhost` and line 137 defaults `port` to `3080`.
- `client/vite.config.ts` line 39 defaults the backend to port 3080 on localhost.
- `api/server/controllers/UserController.js` line 72 defaults `DOMAIN_CLIENT` to `http://localhost:3080`.
- `docker-compose.yml` line 54 defaults the admin panel's API base to `DOMAIN_CLIENT` or `localhost:3080`.
- `packages/api/src/oauth/csrf.ts` lines 28-33 treat localhost `DOMAIN_SERVER` as non-secure.

---

## Boundary map

Coupling levels: low (isolated, env or config), medium (touches shared module or cookie contract), high (code-level dependency or contract with multiple sites).

Change needed: none, config (env only), code (small code change), redesign (structural).

| # | Source file | Target file or endpoint | Type | Coupling | Change for split |
| --- | --- | --- | --- | --- | --- |
| B1 | `api/server/index.js` L337-338 | `client/dist/index.html` | static file (required at boot) | high | code |
| B2 | `api/config/paths.js` L7-11 | `client/dist`, `client/public/*` | static file path | medium | code (make optional) |
| B3 | `api/server/index.js` L440-442 | `client/dist`, fonts, assets | static serving | medium | code |
| B4 | `api/server/index.js` L536 | `api/server/utils/fallback.js` (SPA) | HTTP (catch-all) | medium | code |
| B5 | `api/server/index.js` L342-351 | `DOMAIN_CLIENT` env to `<base href>` | env to HTML | medium | config |
| B6 | `api/server/index.js` L358-368 | `interfaceConfig`, theme, `CUSTOM_FOOTER` to HTML | HTML shell | medium | code (skip when frontend off) |
| B7 | `api/server/index.js` L430 | `cors()` default | HTTP | high | code (env origin list) |
| B8 | `api/server/index.js` L431 | `cookieParser()` | cookie | low | none |
| B9 | `packages/api/src/oauth/csrf.ts` L22-33 | `SESSION_COOKIE_SECURE`, `DOMAIN_SERVER`, `NODE_ENV` | env to cookie flag | high | config (+ code for domain) |
| B10 | `packages/api/src/oauth/csrf.ts` L68-72, 117-121, 153-157 | Browser cookies (`SameSite=Strict`, no `Domain`) | cookie contract | high | config or code |
| B11 | `api/server/services/AuthService.js` L65-68, 288-290, 550 | `DOMAIN_CLIENT` to email links | env, URL | medium | config |
| B12 | `api/server/controllers/UserController.js` L72 | `DOMAIN_CLIENT` default | env, URL | low | config |
| B13 | `packages/data-provider/src/api-endpoints.ts` L7-21 | `<base href>` in HTML | runtime, HTML | medium | none (keep runtime) |
| B14 | `packages/data-provider/src/request.ts` L246-265, 326-335 | `apiBaseUrl()` login redirect | HTTP, redirect | medium | none if same-origin |
| B15 | `packages/data-provider/src/data-service.ts` L267-281, 458-465 | `/api/*` endpoints | HTTP | medium | none if same-origin |
| B16 | `client/vite.config.ts` L63-72 | Backend `/api`, `/oauth` | dev proxy | low | none |
| B17 | `client/vite.config.ts` L39-45 | `BACKEND_PORT`, `HOST` | env | low | config |
| B18 | `client/vite.config.ts` L75-76 | `envPrefix` `VITE_`, `DOMAIN_`, `ALLOW_` | env to bundle | medium | code (review prefixes) |
| B19 | `api/db/connect.js` L6-12 | `MONGO_URI` | env, DB | high | config |
| B20 | `api/server/index.js` L209 | `waitForKeyvRedisClient` | Redis | medium | config |
| B21 | `api/server/index.js` L401, 402-404 | `cacheConfig.USE_REDIS`, Redis clients | Redis, readiness | medium | config |
| B22 | `api/server/index.js` L167-203 | `GenerationJobManager` (in-process) | in-memory state | high | redesign for replicas (see R5) |
| B23 | `api/server/routes/agents/index.js` L307-318 | SSE response | HTTP streaming | high | config (timeouts) |
| B24 | `packages/api/src/app/server.ts` L43-64 | `HTTP_*_TIMEOUT_MS` | env, HTTP | medium | config |
| B25 | `api/server/index.js` L134, 137-139 | `PORT`, `HOST`, `TRUST_PROXY` | env | low | config |
| B26 | `Dockerfile` L61-66 | `VITE_MCP_SANDBOX_URL`, `npm run frontend` | build-time | high | code (split build) |
| B27 | `Dockerfile` L42 | `/app/uploads`, `/app/logs`, `/app/skill`, `/app/data`, `client/public/images` | local FS | high | config (move to volumes or object storage) |
| B28 | `api/server/services/Files/Local/images.js` L89-93 | `client/public/images/<userId>` | local FS write | high | code or config |
| B29 | `api/server/services/Files/Local/crud.js` L182-200 | `paths.uploads`, `paths.imageOutput` | local FS read | high | config |
| B30 | `api/server/index.js` L476-486 | `/api/admin/*` | HTTP, admin | medium | none (keep in backend) |
| B31 | `admin-panel/package.json` L51 | `mongoose` direct | DB, shared | high | redesign (UNVERIFIED usage) |
| B32 | `admin-panel/server.ts` L1-154 | Bun server, `dist/client` | static, separate | low | none |
| B33 | `docker-compose.yml` L40-55 | `api:${PORT:-3080}`, `DOMAIN_CLIENT` | compose env | low | config |
| B34 | `packages/api/src/security/csp.ts` L200-201 | `CSP_ENABLED` | env | low | none |
| B35 | `packages/api/src/cdn/firebase.ts` L15-20 | `FIREBASE_*` | env | low | config |
| B36 | `packages/api/src/app/persistence.ts` L15-76; `api/models/index.js` L21-25; `packages/data-provider/src/config.ts` L4865-4867 | Optional PostgreSQL favorites backend (`persistence.favorites: postgres`) | config, DB | high | code (remove, see `supabase-references.md` P1-P12) |
| B37 | `docker-compose.yml` L75-96; `deploy-compose.yml` L94-107; `rag.yml` L4-22; `helm/librechat-rag-api/` | External RAG API with a pgvector Postgres | env (`RAG_API_URL`), HTTP | medium | redesign or config (decision D-RAG in `supabase-references.md`) |
| B38 | `api/server/routes/memories.js` L19; `packages/data-schemas/src/schema/memory.ts` L10-46 | Memory items are key-value text in MongoDB, with no vector field | DB | medium | none for beta |
| B39 | `packages/data-provider/src/request.ts` L463-509 (fetch and axios calls) | Browser requests send no credentials cross-origin (no `withCredentials`, no `credentials: 'include'`) | HTTP, cookie | high | code (Phase 4.5) |
| B40 | `packages/api/src/oauth/csrf.ts` L95-99 (session hint, no `httpOnly`) | `client/src/Providers/themeCache.ts` L141-146 (`document.cookie`) | cookie contract | high | config (`COOKIE_DOMAIN=.askpico.app`) |
| B41 | `api/server/middleware/setHeaders.js` L3-8; `api/server/experimental.js` L15 | SSE `Access-Control-Allow-Origin: *`; `cors()` | HTTP | high | code (Phase 4, R2) |
| B42 | `.env.example` L69-74 (`ADMIN_PANEL_URL`) | Admin panel at `admin.askpico.app` | env, HTTP redirect | low | config |
| B43 | `Dockerfile.multi` L134, L148 | `client/dist` copied into the API image and `CMD node server/index.js` | build-time | high | code (Phase 2 and Phase 7) |

---

## Risk register

Likelihood and impact are about this split specifically. Severity = impact x likelihood, summarized as Critical, High, Medium, Low.

| ID | Risk | Likelihood | Impact | Severity | Evidence | Mitigation |
| --- | --- | --- | --- | --- | --- | --- |
| R1 | Backend cannot start without `client/dist/index.html`. A backend-only image has no frontend build, so boot fails. | High | High | **Critical** | `api/server/index.js` L337-338; `api/config/paths.js` L7; `Dockerfile` L64 | Phase 2: make static and HTML shell optional behind an env flag, default on. Skip L337-368 and L439-442 when off. Gate: Phase 2 R1 gate (backend boots with no `client/dist`). |
| R2 | CORS is open to every origin with no config. Any site can make credentialed-looking requests when the browser allows. Misconfiguration on a split domain is easy to miss. | High | High | **Critical** | `api/server/index.js` L430 (`cors()` with no options) | Phase 4: replace with an env-driven allowlist (`CORS_ORIGINS`). Default keeps today's behavior. Add `credentials: true` only when origins are explicit. Production values: `https://go.askpico.app`, `https://admin.askpico.app`. Also change `api/server/middleware/setHeaders.js` line 6 (`Access-Control-Allow-Origin: *` on SSE) and `api/server/experimental.js` line 15. Gate: Phase 4 R2 gates. |
| R3 | Cookie domain and SameSite across subdomains. `SameSite=Strict` cookies with no `Domain` are host-only. On Railway default domains (public suffix) the frontend and API are cross-site, so cookies will not be sent. | High | High | **Critical** | `packages/api/src/oauth/csrf.ts` L68-72, 117-121, 153-157 (strict), L22-33 (secure); no `domain` option | Put frontend and API under one registrable domain (for example `app.askpico.app` and `api.askpico.app`). Add `COOKIE_DOMAIN` and `COOKIE_SAME_SITE` config (Phase 4). Test login in both browsers. Decided direction (owner brief): `Domain=.askpico.app` for `chat.`, `api.` and `admin.` hosts. Evidence: `csrf.ts` lines 68-72, 117-121, 153-157 have no `domain`; the session-hint cookie is read through `document.cookie` (`client/src/Providers/themeCache.ts`, lines 141-146) and needs `.askpico.app`. Client needs credentials opt-in (Phase 4.5). Gate: Phase 4 R3 gates. |
| R4 | Local file storage is lost on Railway redeploy. Uploads, generated images, skills, logs, and `data/` are written to container paths. | High | High | High | `Dockerfile` L42; `api/server/services/Files/Local/images.js` L89-93; `api/server/services/Files/Local/crud.js` L182-200; `docker-compose.yml` L35-39 (bind mounts in compose only) | Phase 6: use a Railway volume for `uploads`, or move to S3/Azure storage (`initializeFileStorage`, `api/server/index.js` L291, **UNVERIFIED** strategies). Document which paths must persist. Decision in Phase 6.5: env overrides `UPLOADS_DIR` and `IMAGE_OUTPUT_DIR` on a Railway volume, or object storage (open question). Gate: Phase 6.5 test. Evidence: `api/config/paths.js` lines 5 and 11; `images.js` lines 89-93. |
| R5 | In-memory state breaks with multiple replicas: `GenerationJobManager` streams, `serverReady`, scheduler, role cache, agent trigger service, `express-session`. | Medium | High | High | `api/server/index.js` L167-203 (job manager), L145 (`scheduleEngineState`), L574-618 (post-listen init), L454-461, L55-61 (`express-session` store) | Keep one replica at first (Phase 6 and Phase 8). Record Railway replicas = 1 in `docs/split/deploy-railway.md`. Only scale after Redis-backed stores are confirmed (**UNVERIFIED** which stores are Redis when `USE_REDIS=true`). |
| R6 | Secrets exposed in the frontend bundle. `client/vite.config.ts` loads env from the repo root and exposes any variable with the prefixes `VITE_`, `SCRIPT_`, `DOMAIN_`, `ALLOW_`, `REACT_APP_THEME_`. Any `import.meta.env.X` with those prefixes is inlined at build time. | Medium | High | High | `client/vite.config.ts` L75-76; `docker-compose.yml` L54 (`VITE_API_BASE_URL`) | Phase 4: audit `import.meta.env` usages (**UNVERIFIED** count) and confirm no secret is referenced. Keep `DOMAIN_*` values non-secret. Narrow `envPrefix` in a follow-up if needed. |
| R7 | SSE and streaming timeouts through Railway or Cloudflare proxies: buffering, idle disconnects, or the proxy closing long streams. | Medium | High | High | `api/server/routes/agents/index.js` L309-318 (headers, keepalive); `packages/api/src/app/server.ts` L43-64 (timeouts) | Phase 5: verify headers survive the proxy. Set `HTTP_REQUEST_TIMEOUT_MS` and keepalive explicitly. Test a long stream through Railway and through Cloudflare, if used. |
| R8 | MongoDB Atlas connection or TLS issues on Railway (IP allowlist, TLS flags, pool sizing). | Medium | High | High | `api/db/connect.js` L6-12, L14, L43-68 (connection options **UNVERIFIED** in detail) | Phase 6: set `MONGO_URI` as a Railway secret, allowlist Railway egress IPs (or use a private network if available), confirm TLS options. Test `connectDb` on the staging DB before deploy. |
| R9 | Upstream merge conflicts in files that must change: `api/server/index.js` (736 lines, central), `packages/api/src/oauth/csrf.ts`, `api/config/paths.js`, `Dockerfile`. | High | Medium | High | `api/server/index.js` (full file), `packages/api/src/oauth/csrf.ts` L22-33 | Keep changes as env-gated branches with a small surface. Put new logic in `packages/api/src/...` and keep `api/server/index.js` as wiring only (per AGENTS.md). Rebase often. |
| R10 | Writes to the local filesystem at runtime (uploads, logs, skills, `data/`, `client/public/images`). Container filesystem is ephemeral. | High | Medium | High | `Dockerfile` L42; `api/server/services/Files/Local/images.js` L91-93; `docker-compose.yml` L31-39 | Same as R4. Also set log output to stdout only (**UNVERIFIED** logger config). |
| R11 | Admin panel has direct `mongoose` access, so the split may break its data path or bypass backend rules. | Medium | High | High | `admin-panel/package.json` L51; `admin-panel/server.ts` L1-154 (no `API_SERVER_URL` read) | Confirm admin DB usage in `admin-panel/src/` (**UNVERIFIED**, blocked by workspace scope). Decide the admin DB access path before Phase 6. |
| R12 | Trust proxy misconfiguration: `TRUST_PROXY` defaults to 1. On Railway, client IP and secure cookie detection depend on this. | Medium | Medium | Medium | `api/server/index.js` L139, L241 | Set `TRUST_PROXY` explicitly in Railway (likely 1). Verify `req.secure` and `req.ip` in logs. |
| R13 | Host default `localhost` makes the server unreachable in a container unless `HOST=0.0.0.0` is set. | Medium | High | High | `api/server/index.js` L138; `Dockerfile` L82 | Set `HOST=0.0.0.0` in the backend image or Railway env. Confirm Railway's `PORT` is honored (`api/server/index.js` L134, 137). |
| R14 | Rate limiters and caches default to in-process memory when Redis is off. Limits reset on restart and do not share across replicas. | Medium | Medium | Medium | `api/server/index.js` L333-335, L401; **UNVERIFIED** default for `USE_REDIS` | Phase 6: confirm defaults. Set `USE_REDIS` only if Redis is provisioned. |
| R15 | Startup side effects: `seedDatabase`, `checkMigrations`, `indexSync`, and `initializeDeploymentSkills` run on every boot. Multiple replicas or restarts race. | Medium | Medium | Medium | `api/server/index.js` L261, L586, L236-238, L306-309 | Run one replica. Confirm idempotence (**UNVERIFIED**). |
| R16 | Health checks: `/health` and `/livez` return 200 before the server is ready (`serverReady` is false until L617). Railway may route traffic early. | Medium | Medium | Medium | `api/server/index.js` L396-397 (`/health` ignores readiness), L398-405 (`/readyz` checks it), L617 | Point Railway's health check at `/readyz`, not `/health`. |
| R17 | Build-time frontend coupling: `npm run frontend` in the Dockerfile builds the SPA into the backend image, so a backend-only image needs a split build. | High | Medium | High | `Dockerfile` L61-66, `package.json` L66 | Phase 7: a separate backend Dockerfile that runs `npm ci` and `npm run build:packages` without `npm run frontend`. Keep the full image unchanged. |
| R18 | Social login and OpenID session cookies require `ALLOW_SOCIAL_LOGIN` and cookie domain config. Breaks if the callback URL uses the wrong host. | Medium | High | High | `api/server/index.js` L449-465; `api/server/socialLogins.js` L55-61, L130-136 | Phase 4: set `DOMAIN_SERVER` and `DOMAIN_CLIENT` correctly. Register the new callback URLs with each OAuth provider. |
| R19 | Unverified route auth levels. A route marked "Authenticated" here might be public. | Medium | High | High | `api/server/index.js` L472-530 (mounts only) | Phase 1: map each route file's auth middleware. Freeze the list as a contract (see Phase 1). |
| R20 | `api/server/index.js` process exits on several uncaught errors (`process.exit(1)` at L705). A transient upstream error can kill the container on Railway. | Low | High | Medium | `api/server/index.js` L652-706 | Keep `CONTINUE_ON_UNCAUGHT_EXCEPTION` documented. Set Railway restart policy. |
| R21 | Log files at repo root (`backend.log`, `frontend-build.log`, `npm-ci.log`) and an untracked `scripts/mongo-memory.mjs` could be included in the Docker build context. | Low | Low | Low | Repo root listing; `.dockerignore` (223 bytes, not read) | Check `.dockerignore` and `.gitignore` in Phase 0. |
| R22 | PostgreSQL favorites backend is shipped in `packages/data-schemas/src/postgres/` and wired in `api/models/index.js`. It is opt-in, but it is a second database engine, which contradicts the MongoDB-only decision. | Medium | High | High | `packages/data-schemas/src/postgres/pool.ts` L1-31; `api/models/index.js` L21-25; `packages/api/src/app/persistence.ts` L57-68; `packages/data-provider/src/config.ts` L4865-4867 | Remove per `supabase-references.md` P1-P12. Add a config test that rejects `favorites: postgres`. |
| R23 | Rate limits are applied at startup only. Admin changes to `rateLimits` take effect only after restart. | High | Medium | High | `api/server/index.js` L333-335 | Phase 4b.1 adds a per-request read path. Until then, document the restart requirement. |
| R24 | Hidden model names, provider keys, or admin-only flags leak to the frontend through `/api/models`, `/api/endpoints`, or `/api/config`. | Medium | High | High | `api/server/index.js` L501-504; `api/server/routes/config.js` L165-168 | Phase 4b.5: filter responses and add a response-body test for hidden names and keys. |

---

## Phased plan

General rules for every phase:

- Branch per phase from `main`: `split/phase-N-<short-name>`. Merge into a `split/integration` branch, never directly to `main`. (Consistent with the repo's `AGENTS.md`, which asks for `dev`-targeted PRs.)
- Tag the baseline before Phase 0 work: `git tag split-baseline <commit>`.
- Every change is behind an env flag whose default equals today's behavior, unless noted.
- Rollback for a phase, applied to the integration branch: `git revert -m 1 <merge-commit>` (creates a new commit, keeps history). Emergency reset to the baseline: `git reset --hard split-baseline` on a throwaway branch only, never on `main`.
- No phase deletes code. Features are flagged or configured, not removed.

### Confirmed decisions (owner brief, 2026-11-28)

1. **Domain layout.** Frontend `go.askpico.app`, backend API `api.askpico.app`, admin panel `admin.askpico.app`. Railway default domains (`*.up.railway.app`) are not used. Railway default domains are on the Public Suffix List (**general web platform behavior, not in repo**), so each `*.up.railway.app` host is its own site and Strict cookies would not be sent cross-site.
   - Same-site evidence: the three hosts share the registrable domain `askpico.app` (same scheme, all HTTPS), so they are same-site under the web SameSite definition (**standard, not in repo**).
   - Cookie evidence in the repo: `packages/api/src/oauth/csrf.ts` lines 68-72, 117-121, 153-157 set session and token cookies with `sameSite: 'strict'` and **no `domain` option**, so they are host-only to `api.askpico.app`.
   - The session-hint cookie is written without `httpOnly` (`csrf.ts`, lines 95-99) and is read by client JavaScript through `document.cookie` (`client/src/Providers/themeCache.ts`, lines 141-146, `isLiveSessionOf`). A host-only cookie set by `api.askpico.app` is not visible to `go.askpico.app`. So the `Domain=.askpico.app` change is required for that cookie, not optional.
   - Credentials gap: no `withCredentials` or `credentials: 'include'` exists in `client/src` or `packages/*/src` (grep, excluding tests). Requests use `Authorization: Bearer` tokens (`packages/data-provider/src/request.ts`, lines 284-288, 415-421, 463-464). The refresh call is the only cookie-dependent request, and cross-origin it sends no cookies unless the client opts in. Phase 4.5 covers this.
   - CORS gap: `api/server/index.js` line 430 and `api/server/experimental.js` line 15 both use `cors()` with no options. `api/server/middleware/setHeaders.js` line 6 sends `Access-Control-Allow-Origin: *` on SSE responses. `*` is not allowed with credentials, so SSE needs an explicit origin. `node_modules` is empty here, so the default behavior of the `cors` package is **UNVERIFIED** until `npm ci` runs and `node_modules/cors` can be read.
   - Alternative not chosen: a same-origin proxy at `go.askpico.app/api` to `api.askpico.app` would avoid cross-site cookies. It is recorded as an open question.
2. **Data layer.** MongoDB only; no Supabase (`docs/split/supabase-references.md`).
3. **Admin-controlled features.** Hidden features are enforced server-side, not by hiding in the frontend alone (`docs/split/admin-only-features.md`).
4. **Frontend base URL is runtime, not build-time.** `packages/data-provider/src/api-endpoints.ts` lines 7-21 read `<base href>` at runtime. The server rewrites it from `DOMAIN_CLIENT` (`api/server/index.js`, lines 340-351). This plan keeps that model. The old build-time wording is withdrawn.
5. **Admin panel location.** `f:\Developer\Temp\admin-panel`, outside the workspace, deployed at `admin.askpico.app`. Its coupling is UNVERIFIED until its source is readable. Steps to read it without copying code into this repo: add the folder to the workspace (VS Code: File > Add Folder to Workspace) or open it in a second Claude Code session, then re-run the admin coupling search. Do not copy its files into `librechat`.

### Decision log

- **Decision 1 (MongoDB only).** All persistent data for LibreChat and Pico core (users, sessions, billing, quota and usage counters, memory items, presets, feature flags, audit logs) must live in MongoDB. No Supabase. Current gaps: the optional PostgreSQL favorites backend and the RAG pgvector stack. Details and actions: `docs/split/supabase-references.md`. Vector memory is not implemented in code (memory is key-value), and the Atlas Vector Search question is recorded there as UNVERIFIED.
- **Decision 2 (admin-controlled, user-hidden features).** Hidden features keep their on/off state, limits, and configuration in the admin panel. Each feature is classified (user-visible, admin-controlled user-hidden, admin-only data, removed or deferred) in `docs/split/admin-only-features.md`. Enforcement must be server-side. The frontend never receives hidden model names, provider keys, or tier logic.

### Phase 0: Baseline

Goal: record what works today, before any change.

- 0.1 Record repo state.
  - Files: `docs/split/baseline-checklist.md` (new, the checklist file).
  - Commands (read-only): `git status`, `git log -n 5 --oneline`, `git branch --show-current`, `git tag`.
  - Gate: output saved in the checklist. Untracked files are listed.
- 0.2 Install and build baseline. Run once, record results.
  - Commands: `npm ci`, `npm run build:packages`, `npm run frontend`.
  - Pass: all exit 0. Record time and warnings.
  - Fail: any non-zero exit. Record the error and stop.
- 0.3 Lint and typecheck baseline.
  - Commands: `npm run lint`, `npm run typecheck`.
  - Record counts of errors and warnings.
- 0.4 Test baseline.
  - Commands: `npm run test:api`, `npm run test:packages:api`, `npm run test:packages:data-schemas`.
  - Record pass and fail counts.
- 0.5 Runtime baseline (manual or scripted, with `.env` values pointing at a staging DB).
  - Start: `npm run backend` (after `npm run frontend`).
  - Check: `GET /health` 200, `GET /readyz` 200, login (`POST /api/auth/login`), create conversation, stream a chat (`POST /api/agents/chat/...`, SSE), `GET /api/admin/users` as admin, admin panel loads.
  - Record each result pass or fail.
- Diff size: small (docs only).
- Rollback: delete `docs/split/baseline-checklist.md`.

### Phase 1: Boundary definition

Goal: confirm the boundary map and freeze the public contract.

- 1.1 Confirm Boundary map B1-B35 against the code. Mark each item confirmed or changed.
  - Files: `docs/split/IMPLEMENTATION_PLAN.md` (this file, update), `docs/split/contracts.md` (new).
- 1.2 Route auth audit. For each route file under `api/server/routes/`, record the auth middleware used.
  - Files: `docs/split/contracts.md`.
  - Gate: every mount in `api/server/index.js` L472-530 has an auth level recorded.
- 1.3 Freeze the public API contract: list of paths that must not change (`/api/auth/*`, `/api/convos`, `/api/messages`, `/api/agents/chat`, `/api/config`, `/health`, `/readyz`, `/metrics`, cookie names `refreshToken`, `token_provider`, `SESSION_HINT_COOKIE`, and the `<base href>` contract).
  - Files: `docs/split/contracts.md`.
- Diff size: small.
- Pass: every B item has a status; contracts list is signed off by the owner.
- Fail: an unknown route or cookie is found that the map does not cover. Add it before Phase 2.
- Rollback: `git revert` the docs commit.

### Phase 2: Standalone backend runtime

Goal: the backend starts without the frontend build. Frontend serving is optional, default on.

- 2.1 Add an env flag, for example `SERVE_FRONTEND` (default `true`). When `false`, skip reading `index.html` at boot and skip static serving and the SPA fallback.
  - Files: `api/server/index.js` (L337-368 shell, L439-442 static, L536 fallback), `packages/api/src/...` (a new helper in `packages/api/src/app/` to hold the decision, per AGENTS.md's rule that logic belongs in `packages/api`).
  - Config: add the flag to `configSchema` in `packages/data-provider/src/config.ts` only if it belongs in `librechat.yaml`. An env flag is enough for a deploy switch.
  - Diff size: medium.
- 2.2 Make `HOST` and `PORT` defaults correct for containers. Keep current defaults (`localhost`, `3080`) for local dev.
  - Files: `api/server/index.js` L134-138 (no default change; rely on env). Document `HOST=0.0.0.0` and `PORT` in `.env.example`.
  - Diff size: small.
- 2.3 Health endpoint: keep `/health`, `/livez`, `/readyz` as they are. Confirm `/readyz` gating in `packages/api/src/app/readiness.ts` L54-60.
  - Files: none (verification only). Add a test if none exists.
  - Diff size: small.
- 2.4 Add a unit test for the flag (skip static when off, serve when on).
  - Files: `api/server/__tests__/` (new test file) or `packages/api/src/app/*.spec.ts`.
- Test gate:
  - `npm run test:api` passes.
  - `SERVE_FRONTEND=false npm run backend` with `client/dist` absent: process listens and `GET /health` returns 200.
  - `SERVE_FRONTEND=true npm run backend` with `client/dist` present: `GET /` returns `index.html`.
- R1 gate (no frontend build present): in a scratch copy of the repo with `client/dist` removed (do not delete it in the working tree), run `SERVE_FRONTEND=false npm run backend`. Expected: the process listens, `GET /health` returns `OK`, `GET /readyz` returns 200 after startup, `GET /api/config` returns JSON, and `GET /` returns 404 (no SPA fallback). Fail: any boot error, or a 500 on `/`.
- Pass: both runs as above and the R1 gate. Fail: boot error when `SERVE_FRONTEND=false`, or change in default behavior.
- Evidence for R1: `api/server/index.js` lines 337-338 read `index.html` synchronously; line 536 is the SPA fallback. With the flag off, lines 337-368 and 439-442 must be skipped.
- Rollback: `git revert` the phase 2 merge commit.

### Phase 3: Configuration externalization

Goal: every host, domain, port, and URL comes from env, with documented defaults.

- 3.1 `DOMAIN_CLIENT` and `DOMAIN_SERVER` defaults. Replace the `localhost:3080` literal default in `api/server/controllers/UserController.js` L72 with a shared helper that reads env, keeps the same default, and logs when unset.
  - Files: `api/server/controllers/UserController.js` L72; `api/server/services/AuthService.js` L65-68.
  - Diff size: small.
- 3.2 Dev proxy target. Keep `BACKEND_PORT` and `HOST` (`client/vite.config.ts` L39-45); document them.
  - Files: `client/vite.config.ts` (comment-free, no logic change).
  - Diff size: small.
- 3.3 Create `.env.example` entries with a description per variable (repo already has a 72 KB `.env.example`; add a `docs/split/env-reference.md` that lists only the split-relevant variables: `PORT`, `HOST`, `TRUST_PROXY`, `DOMAIN_CLIENT`, `DOMAIN_SERVER`, `MONGO_URI`, `MONGO_MAX_POOL_SIZE`, `SESSION_COOKIE_SECURE`, `SERVE_FRONTEND`, `HTTP_*_TIMEOUT_MS`, `USE_REDIS`, `REDIS_URI`, `METRICS_SECRET`, `CORS_ORIGINS` (new in Phase 4)).
  - Files: `docs/split/env-reference.md` (new), `.env.example` (add comments only if the repo's convention allows; check `AGENTS.md` first, because it forbids comment edits without request).
  - Diff size: medium.
- 3.4 Complete the enumeration of `process.env` usage (the UNVERIFIED part of this plan). Save the full list.
  - Files: `docs/split/env-usage.md` (new).
  - Command (read-only): `Select-String` over `api/` and `packages/api/src/` excluding tests.
- 3.5 Frontend API origin is runtime. No build-time value for the API origin. Do not add a `VITE_` variable for it: Vite inlines `VITE_` values at build time, which contradicts the runtime model (`client/vite.config.ts`, line 76). `DOMAIN_CLIENT` remains the server-side input. With `SERVE_FRONTEND=false` the server no longer rewrites `<base href>`, so `DOMAIN_CLIENT` affects only email and reset links (`api/server/services/AuthService.js`, lines 65-68, 288-290, 550). The split frontend host must supply its own runtime value (decision in `docs/split/open-questions.md`).
- Test gate: `npm run test:api` and `npm run test:packages:api` pass. Lint: `npm run lint` shows no new errors.
- Pass: no new hardcoded host in `api/`. Fail: a new literal URL found in `git diff`.
- Rollback: `git revert` the phase merge.

### Phase 4: CORS, cookies, and origins

Goal: allowed origins and cookie attributes are configurable, and the frontend API origin is resolved at runtime (not build time). Local defaults unchanged.

- 4.1 Replace `cors()` (`api/server/index.js` L430) with a configurable allowlist from `CORS_ORIGINS` (comma-separated). Default (unset) keeps `cors()` as today.
  - Files: `api/server/index.js` L430 (one-line call into a helper); helper in `packages/api/src/app/cors.ts` (new).
  - Config: add `corsOrigins` to `configSchema` only if it should be in `librechat.yaml` (decision, see Open questions).
  - Diff size: small.
- 4.2 Cookie domain and SameSite. Add `COOKIE_DOMAIN` (default unset, host-only as today) and `COOKIE_SAME_SITE` (default `strict`, the current value) and apply them in one helper used by all cookie writers.
  - Files: `packages/api/src/oauth/csrf.ts` L68-72, 117-121, 153-157, 219-225, 268-274. Also `packages/api/src/oauth/state.ts` L87-93 (`sameSite` and `secure` for OAuth state).
  - Diff size: medium. This touches many call sites. Keep one helper.
- 4.3 `SESSION_COOKIE_SECURE` already exists (`packages/api/src/oauth/csrf.ts` L23-26). Document it, add a test for the override.
  - Files: `packages/api/src/oauth/csrf.spec.ts` (new or existing).
- 4.4 Frontend base URL. Keep the runtime `<base href>` model (B13). `DOMAIN_CLIENT` rewrites base href only when the backend serves the frontend (`api/server/index.js`, L340-351). In the split, the frontend host must provide the API origin at runtime, either through a runtime config file loaded before the app (read by `packages/data-provider/src/api-endpoints.ts` L7-21, a code change) or through a same-origin proxy at `go.askpico.app/api` (no code change; open question). No `VITE_` build variable for the API origin.
  - Files: none for the same-origin default. If needed later: `packages/data-provider/src/api-endpoints.ts` L7-21 (behind a feature check).
  - Diff size: small (default) or medium (cross-origin).
- 4.5 Client credentials for the split (B39). Add `credentials: 'include'` to the `fetch` calls in `packages/data-provider/src/request.ts` (`withAuthorization` call sites, lines 463-464, 472, 492) and `withCredentials: true` to the axios defaults or interceptors (`request.ts`, lines 503-509). Evidence: no `withCredentials` or `credentials: 'include'` exists today (grep). Gate: the R3 credentialed-refresh check above.
  - Files: `packages/data-provider/src/request.ts`. Diff size: small. Rollback: revert the commit (same-origin keeps working because `same-origin` is the default).
- 4.6 Audit `import.meta.env` usage for secrets (R6).
  - Files: `client/src/**` (read-only audit), results in `docs/split/bundle-env-audit.md`.
- Test gate:
  - `npm run test:api` passes (CORS and cookie specs).
  - R2 gate (CORS): `curl -i -H "Origin: https://evil.example" https://api.askpico.app/api/config` returns no `Access-Control-Allow-Origin` header. `curl -i -H "Origin: https://go.askpico.app" https://api.askpico.app/api/config` returns `Access-Control-Allow-Origin: https://go.askpico.app` and `Access-Control-Allow-Credentials: true`. Include `https://admin.askpico.app` in the allowlist and check it the same way. Note: CORS does not block the server from answering; the browser blocks the response. Fail: a wildcard origin, or credentials allowed for an unlisted origin.
  - R2 gate (SSE): `setHeaders.js` must not send `*` when credentials are used. Check a streamed chat response from `go.askpico.app` returns the exact origin.
  - R3 gate (cookies across subdomains): a login from `go.askpico.app` (`fetch` with `credentials: 'include'`) returns `Set-Cookie` headers with `Domain=.askpico.app; Secure; HttpOnly; SameSite=Strict` on session cookies. The session-hint cookie has `Domain=.askpico.app` and no `HttpOnly`. In a browser on `go.askpico.app`, `document.cookie` shows the hint. A credentialed refresh from `go.askpico.app` to `api.askpico.app` sends the `refreshToken` cookie. Fail: any cookie without `Domain=.askpico.app`, or a refresh without cookies.
  - Local default check: with `COOKIE_DOMAIN` and `CORS_ORIGINS` unset, `Set-Cookie` and CORS headers equal the Phase 0.5 capture.
  - Manual: a request from an origin not in `CORS_ORIGINS` gets no `Access-Control-Allow-Origin` header.
- Pass: local `npm run backend` with defaults produces identical `Set-Cookie` headers to the baseline capture from Phase 0.5. Fail: any default-cookie diff.
- Rollback: `git revert` the phase merge. Restore `cors()` by reverting L430.

### Phase 4b: Feature policy and admin control

Goal: admin controls hidden features from a MongoDB-backed store, the backend enforces every flag server-side, and the frontend reads only public flags. Based on `docs/split/admin-only-features.md`.

Phase 4b.1 plan: `docs/split/phase-4b1-plan.md`. Status: Planned, not implemented.
Decision: Option 1 (features in configSchema), admin panel control via admin API. Not committed.

Subphases:

- 4b.1 Flag and plan-policy store in MongoDB, read per request.
  - Option A: reuse admin config overrides (`packages/api/src/admin/config.ts`, lines 1177-1197) and the per-request `getAppConfig` path (`api/server/index.js` line 271).
  - Option B: a new `feature_policies` collection in `packages/data-schemas/src/schema/` with methods in `packages/data-schemas/src/methods/`.
  - New keys in `packages/data-provider/src/config.ts` default to today's behavior (AGENTS.md rule).
  - Also replaces the startup-only `rateLimits` path (R23).
  - Files: `packages/data-schemas/src/schema/*.ts`, `packages/data-schemas/src/methods/*.ts`, `packages/data-provider/src/config.ts`, `packages/api/src/app/*.ts`. Diff size: large.
  - Test gate: write a flag through the store, then read it on the next request with no restart. The cache is invalidated on write.
  - Pass: new value visible on the next request. Fail: value visible only after restart.
  - Rollback: `git revert` the phase merge. With Option A, delete the override docs (or add tombstones).
- 4b.2 Server-side enforcement on affected routes.
  - Routes: `/api/memories` (`api/server/routes/memories.js`), `/api/mcp` (`index.js` line 525), `/api/agents` (line 517), `/api/presets` (line 496), `/api/prompts` (line 498), `/api/balance` (line 502), `/api/code-environments` (line 479), file uploads (`api/server/routes/files/files.js` line 872), web search, image generation. Schedules already gated (`packages/api/src/schedules/service.ts` lines 535-540). Feedback already gated (`api/server/middleware/feedback.ts` lines 14-16).
  - One guard in `packages/api/src/middleware/` that returns 403 with a stable code `FEATURE_DISABLED`.
  - Files: each route module above, plus the new guard. Diff size: medium.
  - Test gate (example from the brief): disable `memories` through the admin API. Then `GET /api/memories` and `POST /api/memories` return 403 `FEATURE_DISABLED` even when the frontend still calls them. Re-enable, and both return 200 again.
  - Pass: 403 when disabled, 200 when enabled. Fail: 200 while disabled, or 403 while enabled.
  - Rollback: revert the guard wiring commit. Flags default to enabled, so behavior returns to today's.
- 4b.3 Admin API namespace with role checks.
  - Add `/api/admin/features` as a handler factory in `packages/api/src/admin/features.ts` (new), mirroring `createAdminConfigHandlers` (`packages/api/src/admin/config.ts`, line 2567).
  - Role check: `ACCESS_ADMIN`, same pattern as `api/server/routes/config.js` lines 384-387.
  - One mount line in `api/server/index.js` near lines 476-486.
  - Diff size: medium.
  - Test gate: a non-admin `GET` and `PUT` on `/api/admin/features` return 403. An admin returns 200. An unknown flag name returns 400.
  - Rollback: remove the mount line and the handler file. Stored flags stay in MongoDB but are no longer read.
- 4b.4 Audit log for every flag and policy change.
  - Use `recordAuditEntry` (`api/server/index.js` line 91) from the new handler, with actor, time, old value, and new value.
  - Confirm `packages/api/src/admin/auditLog.ts` stores old and new values (**UNVERIFIED**). If not, add the fields.
  - Diff size: small.
  - Test gate: change one flag. Then `GET /api/admin/audit-log` (line 486) returns an entry with actor, time, old value, and new value.
  - Pass: entry present with all four fields. Fail: any field missing.
  - Rollback: revert the handler change. Existing audit entries are append-only and stay.
- 4b.5 Frontend reads only public flags.
  - Split the config response into a public subset and an admin subset (`api/server/routes/config.js`, around lines 165-168).
  - Filter `/api/models` and `/api/endpoints` so hidden model names and provider keys are never returned.
  - Files: `api/server/routes/config.js`, the models and endpoints route modules (**UNVERIFIED** exact paths). Client change only if it reads admin-only fields.
  - Diff size: medium.
  - Test gate: as a non-admin user, `GET /api/config`, `GET /api/models`, and `GET /api/endpoints` contain no hidden model names, no provider key values, and no admin-only flags (`contextCost` when cost is admin-only). Check the response bodies against the list of hidden names.
  - Pass: no hidden value in any body. Fail: any match.
  - Rollback: revert the filter commit.

### Phase 5: Streaming and timeouts

Goal: SSE works through the split setup.

- 5.1 Verify streaming headers reach the client through Railway. Use `curl -N` against a staging deployment and check `Content-Type`, `X-Accel-Buffering`, and flushing (`api/server/routes/agents/index.js` L309-315).
  - Files: none (verification).
- 5.2 Keepalive. Confirm the keepalive interval (`api/server/routes/agents/index.js` L317-318 comment says default). Make it env-configurable only if Railway idles the connection.
  - Files: the keepalive config in `packages/api` (**UNVERIFIED** location; search needed).
  - Config: add to `configSchema` if it becomes a lever (AGENTS.md rule).
- 5.3 HTTP timeouts. Set `HTTP_REQUEST_TIMEOUT_MS` and `HTTP_KEEP_ALIVE_TIMEOUT_MS` explicitly for Railway. Check `headersTimeout <= requestTimeout` (clamp at `packages/api/src/app/server.ts` L17-32).
  - Files: Railway env only (no code).
- 5.4 Proxy buffering. If Cloudflare sits in front, confirm it does not buffer SSE (general platform behavior, **UNVERIFIED** for this setup).
- Test gate: a streamed chat completes end to end through the split setup. Stream of at least 2 minutes with no drop. First token arrives within the expected time.
- Pass: stream completes with `event:` frames arriving incrementally (time between frames < keepalive). Fail: frames arrive in one burst at the end, or the stream closes before completion.
- Rollback: unset the Railway timeout variables. Revert any code change in 5.2.

### Phase 6: Data and external services

Goal: DB connects from one env variable, optional services degrade, durable state lives outside the container.

- 6.1 `MONGO_URI` from a Railway secret. Confirm TLS options in `api/db/connect.js` L43-68 (**UNVERIFIED** detail, read the `opts` block first).
  - Files: `api/db/connect.js` (only if TLS options must change).
  - Diff size: small.
- 6.2 Optional services: confirm each one degrades (Meilisearch, RAG, Redis, email, OAuth, Firebase, CloudFront). Record in the checklist.
  - Files: none unless a service fails hard. Then a small guard in its module.
- 6.3 Durable state. Decide per path: `uploads/`, `client/public/images/`, `logs/`, `skill/`, `data/`. Choose a Railway volume or object storage (R4, R10).
  - Files: `api/config/paths.js` L5, L11 (if paths must move, make them env-driven with the same default).
  - Diff size: small.
- 6.4 Replica policy. Start with one replica (R5). Record the rule.
  - Files: `docs/split/deploy-railway.md` (created in Phase 8).
- 6.5 Admin DB access (R11). Decide and record.
  - Files: `docs/split/contracts.md`.
- 6.6 Persistent storage for uploads and images (R4). Current paths are hardcoded: uploads at `api/config/paths.js` line 5, generated images at line 11 (`client/public/images`), served by `api/server/routes/static.js` line 9. Image writes are in `api/server/services/Files/Local/images.js`, lines 89-93. Plan: add env overrides `UPLOADS_DIR` and `IMAGE_OUTPUT_DIR` with defaults equal to the current paths, and mount a Railway volume at the chosen directory. Alternative: object storage through the existing file storage strategies (`initializeFileStorage`, `api/server/index.js` line 291; strategies **UNVERIFIED**). Decision: open question.
  - Files: `api/config/paths.js`, `api/server/services/Files/Local/images.js`, `api/server/routes/static.js` (no change expected). Diff size: small.
  - Test gate: upload a file and generate an image, redeploy the service, then download both. Pass: both still served. Fail: 404 or missing bytes after redeploy.
  - Rollback: unset the env overrides (paths return to defaults). Data on the volume is kept.
- Test gate: restart the Railway service. Uploads and images still present (volume). Login still works after restart. `GET /readyz` returns 200 within the startup window.
- Pass: data survives restart. Fail: any file or session lost on restart.
- Rollback: revert `paths.js` change. Detach the volume (no data loss; data stays on the volume).

### Phase 7: Containerization

Goal: a backend-only image that listens on Railway's `PORT`.

- 7.1 Backend-only Dockerfile. New file `Dockerfile.backend` (new, does not replace `Dockerfile`). It runs `npm ci`, builds the packages (`npm run build:packages`), omits `npm run frontend`, sets `SERVE_FRONTEND=false`, `HOST=0.0.0.0`, and `CMD ["npm", "run", "backend"]`.
  - Files: `Dockerfile.backend` (new). Reuses `vendor/code` copy (`Dockerfile` L35).
  - Diff size: medium.
- 7.2 Confirm `PORT` from Railway is honored (`api/server/index.js` L134, 137).
  - Files: none.
- 7.3 Build and run locally with the env file.
  - Commands: `docker build -f Dockerfile.backend -t librechat-backend .` then `docker run --env-file .env -p 3080:3080 librechat-backend`.
- Test gate: `curl http://localhost:3080/health` returns `OK`. `curl http://localhost:3080/readyz` returns 200 after startup.
- Pass: image builds, container stays up, `/readyz` ready. Fail: build error, or container exits (R1).
- Rollback: delete `Dockerfile.backend`. The full image is unchanged.

### Phase 8: Deployment

Goal: deploy to Railway and document it.

- 8.1 Write `docs/split/deploy-railway.md` covering service creation, env variables, volume, custom domain, DNS on Cloudflare (proxied or DNS-only), health check on `/readyz` (R16), and log verification.
  - Files: `docs/split/deploy-railway.md` (new).
- 8.1b R5 constraint (record in `docs/split/deploy-railway.md`): beta runs with Railway replicas = 1. Reasons: `GenerationJobManager` holds stream state in process (`api/server/index.js`, lines 167-203); post-listen init sets singletons (lines 574-618); startup side effects (`seedDatabase` line 261, `indexSync` lines 236-238, `checkMigrations` line 586) run on every boot. Health check: `/readyz` (lines 398-405), not `/health` (R16).
- 8.1c Domain env values for the deploy doc (from the confirmed layout): `DOMAIN_CLIENT=https://go.askpico.app`, `DOMAIN_SERVER=https://api.askpico.app`, `ADMIN_PANEL_URL=https://admin.askpico.app` (`.env.example`, lines 69-74), `CORS_ORIGINS=https://go.askpico.app,https://admin.askpico.app`, `COOKIE_DOMAIN=.askpico.app`, `SESSION_COOKIE_SECURE=true`, `TRUST_PROXY=1`, `HOST=0.0.0.0`, `SERVE_FRONTEND=false`. `DOMAIN_SERVER` also drives the secure-cookie default (`packages/api/src/oauth/csrf.ts`, lines 28-33).
- 8.2 Deploy to staging. Set `DOMAIN_SERVER`, `DOMAIN_CLIENT`, `CORS_ORIGINS`, `COOKIE_DOMAIN`, `TRUST_PROXY`, `HOST`, `SERVE_FRONTEND=false`, `MONGO_URI`, `JWT_SECRET`, `CREDS_KEY`, `CREDS_IV`, and the rest from `docs/split/env-reference.md`.
- 8.3 Verify logs: no `Post-listen initialization failed`, `Server readiness checks passing.` appears (`api/server/index.js` L618).
- Test gate: Phase 9 checklist on staging.
- Pass: staging live with health check green.
- Rollback: Railway "Redeploy previous deployment". DNS back to the old target.

### Phase 9: Final verification

Goal: re-run the Phase 0 checklist against the split setup.

- 9.1 Re-run Phase 0.2-0.5 on the split branch. Record pass or fail for each item.
- 9.2 Compare `Set-Cookie` headers and CORS responses with the Phase 0.5 baseline.
- 9.3 Admin panel loads and admin calls succeed (B30, B31).
- Test gate: every checklist item passes, or each failure has a logged reason.
- Pass: all items pass. Fail: any failed item blocks merge to `main`.
- Rollback: deploy previous Railway release. Revert the integration branch merge.

---

## Estimates

Solo developer with AI assistance. Hours are working hours. Ranges are wide because several items are UNVERIFIED.

| Phase | Estimate | Confidence | Main reason for uncertainty |
| --- | --- | --- | --- |
| 0 Baseline | 4-6 h | High | Install and build time depends on the machine; the repo is large (`npm ci`, `frontend`) |
| 1 Boundary definition | 3-5 h | Medium | Route auth audit covers about 45 route files (UNVERIFIED count) |
| 2 Standalone runtime | 4-6 h | Medium | Static and SPA logic is spread across `index.js`; some middleware order matters |
| 3 Config externalization | 3-5 h | Medium | Full `process.env` enumeration not yet done |
| 4 CORS, cookies, origins | 6-10 h | Low | Cookie changes touch many call sites; cross-site behavior on Railway needs real testing |
| 4b Feature policy and admin control | 10-16 h | Low | Store choice (Option A or B) is open; per-request read path is new; enforcement list not yet confirmed per route |
| 5 Streaming and timeouts | 3-5 h | Medium | Depends on Railway and Cloudflare behavior, not in repo |
| 6 Data and external services | 6-10 h | Low | Volume and object-storage choice; Atlas TLS details UNVERIFIED; admin DB access UNVERIFIED |
| 7 Containerization | 2-4 h | High | Standard Docker work; Bun/npm workspace build quirks possible |
| 8 Deployment | 3-5 h | Medium | Railway and DNS setup has external steps |
| 9 Final verification | 3-4 h | Medium | Depends on how many manual checks are needed |

Total range: about 47-76 working hours (Phases 0-9 plus 4b), which is about 8-13 working days at 6 productive hours per day. This is the sum of the per-phase ranges above, not a separate estimate.

---

## Feature modules (off in beta)

Each feature below becomes its own module with a flag. All are OFF in beta. Enabling a module later is a flag change, not a code change. Entry points and file lists are mapped in Phase 4b.2 and 4b.4 (**UNVERIFIED** until then). Flag defaults follow the registry in `docs/split/phase-4b1-plan.md`.

| ID | Module | Beta | Reason and decision | Ref |
| --- | --- | --- | --- | --- |
| B1 | Agents and marketplace | OFF | Custom assistant store, costly and complex | |
| B2 | MCP | OFF | External tool connections, developer-focused | |
| B5 | Code Interpreter | OFF | Sandbox cost and security risk, highest of the set | |
| B6 | RAG (`rag_api`, pgvector) | OFF | File search has its own scale profile | Q10 |
| B4 | Image generation | OFF | No cost control without a per-user cap | Owner |
| B3 | Plugins and web search | OFF | Each request adds cost | |
| B8 | Vector memory (layer 3) | OFF | Layers 1 and 2 stay in core | Q13 |
| B7 | PostgreSQL favorites backend | OFF | Outside the MongoDB-only path | Q11 |
| B9 | Slack and channels | OFF | Enterprise integration | |
| B10 | SSO (LDAP and SAML) | OFF | Enterprise login | |
| B11 | Social login (Google, GitHub, Discord, Facebook, OpenID) | OFF | Email login only in beta | Q25 |
| B12 | Guest login | OFF | Owner decision. Code path UNVERIFIED; no guest flag in `.env.example`, so a flag with default off is added | Owner |
| B14 | Moderation and reports | OFF | V1 | Q18 |
| B13 | Self-hosting, Helm, and optional Docker parts | OFF | Railway is the only beta deploy target. Helm stays in repo | Q30 |
| B15 | `search/` PostgreSQL and FerretDB PoC | OFF | Not referenced by the split branch. Kept in repo, unchanged | Q12 |

Rules for every module:

- Its frontend entry points sit behind its flag. The component is kept, not deleted.
- Its backend route group returns "not available" when off, not a 500.
- It documents its boundary: files it owns and what it depends on.

## Open questions

Canonical list with a "decided by" column: `docs/split/open-questions.md`. Items marked RESOLVED below are confirmed by the owner's brief (2026-11-28).

1. Which frontend origins are allowed in staging and production (exact list for `CORS_ORIGINS`)? PARTLY RESOLVED: production `https://go.askpico.app` and `https://admin.askpico.app`. Staging origins still open.
2. Will the frontend and API share one registrable domain (for example `app.askpico.app` and `api.askpico.app`)? RESOLVED: `go.askpico.app`, `api.askpico.app`, `admin.askpico.app` under `.askpico.app` (owner brief). Cross-origin credentials design still needs approval (see open-questions.md).
3. Is the admin panel a separate deployment in the first split, or stays on the same host as the backend? RESOLVED: separate, at `admin.askpico.app` (owner brief). Admin source still UNVERIFIED.
4. Does `admin-panel/src/` use `mongoose` directly to read or write the database, or only the backend API? (Blocked from search in this session.)
5. Should the in-repo `client/` keep admin screens, or are admin screens only in `f:\Developer\Temp\admin-panel`?
6. Which database host for staging (separate Atlas cluster, or the same cluster with a different database name)?
7. Keep the existing auth provider (current Passport JWT, LDAP, OpenID, and social login), and which social providers stay enabled?
8. Where do uploads and generated images go: Railway volume, S3, Azure, or Firebase (`initializeFileStorage`, `api/server/index.js` L291)?
9. Is Redis provisioned on Railway for the first split? If not, is one replica acceptable?
10. Is Cloudflare in front of Railway (proxied) or DNS-only? This changes streaming timeouts (R7).
11. Should `COOKIE_DOMAIN` and `CORS_ORIGINS` live in `librechat.yaml` (`configSchema`) or only in env?
12. Which Node version is the target for the backend-only image: the Dockerfile pin `24.22.3` (line 4) or a newer one?
13. Is the `Dockerfile.multi` image used in production? If yes, it needs the same split (**UNVERIFIED**, not read).
14. Should `.env` files be committed in this repo at all? (`.env` at repo root is present; contents not read.)
15. Is the untracked `scripts/mongo-memory.mjs` intended to be kept? It is not part of the split.
16. Which features are admin-controlled and user-hidden in beta? Confirm rows 1-5, 10, 11, 13, 16, 18, 24 in `docs/split/admin-only-features.md` (one answer per row).
17. Which existing role names are the admin role and the plan owner role? (Role names were not read; UNVERIFIED.)
18. What is the audit log retention period: 1 year, 3 years, or indefinite?
19. Is image generation in beta? If yes, what is the per-user monthly cap?
20. Remove the PostgreSQL favorites backend now (recommended) or after beta?
21. D-RAG: remove the RAG service and its pgvector stack for beta, or keep it as a documented exception to the MongoDB-only rule?
22. Remove the `search/` PostgreSQL and FerretDB PoC from this repo?
23. Is vector memory (layer 3) needed in beta? If yes, is an MongoDB Atlas plan with Vector Search available? (UNVERIFIED.)
24. Are coupon management, moderation and reports, and plan management in scope for beta or V1, and who performs moderation?
25. Phase 4b store: Option A (reuse admin config overrides) or Option B (new `feature_policies` collection)?

---

## Evidence index

Files read in full or in part, with the line ranges relied on.

- `f:\Developer\Temp\librechat\package.json` lines 1-335 (full): workspaces 9-13, scripts 14-174, devDependencies 185-223, overrides 224-324.
- `f:\Developer\Temp\librechat\api\server\index.js` lines 1-736 (full read of the header and the key sections; the middle was also grepped for route mounts, cors, static, env): lines 1-138, 134-139, 137-139, 141-206, 208-635 (startServer), 396-536 (routes and middleware), 551-632 (listen and post-listen), 645-706 (process handlers).
- `f:\Developer\Temp\librechat\Dockerfile` lines 1-91 (full).
- `f:\Developer\Temp\librechat\docker-compose.yml` lines 1-100 (full).
- `f:\Developer\Temp\librechat\api\package.json` lines 1-60 (scripts 5-12, name 2, deps 30-60).
- `f:\Developer\Temp\librechat\api\config\paths.js` lines 1-15 (full).
- `f:\Developer\Temp\librechat\packages\api\src\oauth\csrf.ts` lines 14-33 (`shouldUseSecureCookie`). Other cookie lines (68-72, 97-98, 117-121, 153-157, 219-225, 268-274) from grep results of `packages/api/src`.
- `f:\Developer\Temp\librechat\packages\api\src\oauth\state.ts` lines 29-35, 87-93 (grep).
- `f:\Developer\Temp\librechat\packages\api\src\app\server.ts` lines 1-70 (full read of the first part): timeouts 10-64.
- `f:\Developer\Temp\librechat\packages\api\src\app\readiness.ts` lines 54-60 (grep).
- `f:\Developer\Temp\librechat\packages\api\src\security\headers.ts` line 174-177 (grep).
- `f:\Developer\Temp\librechat\packages\api\src\security\csp.ts` lines 197-203 (grep).
- `f:\Developer\Temp\librechat\packages\api\src\cdn\firebase.ts` lines 14-20 (grep).
- `f:\Developer\Temp\librechat\packages\data-provider\src\api-endpoints.ts` lines 1-140 (full read of the top section): 7-23, 56-57, 78, 129, 151, 174.
- `f:\Developer\Temp\librechat\packages\data-provider\src\request.ts` lines 99-127, 246-265, 326-335 (grep).
- `f:\Developer\Temp\librechat\packages\data-provider\src\data-service.ts` lines 266-282, 455-465 (grep).
- `f:\Developer\Temp\librechat\packages\data-schemas\src\schema\balance.ts` lines 1-91 (full read; not central to the split).
- `f:\Developer\Temp\librechat\packages\api\src\memory\config.ts` lines 1-2 (read; not central).
- `f:\Developer\Temp\librechat\client\vite.config.ts` lines 1-753 (full read): 39-45, 55-76, 229-230, 236-241, 565-583 (not central).
- `f:\Developer\Temp\librechat\api\db\connect.js` lines 1-79 (grep only, lines 3-14, 36-41, 43-71, 77-79).
- `f:\Developer\Temp\librechat\api\db\index.js` lines 1-13 (grep only).
- `f:\Developer\Temp\librechat\api\server\services\AuthService.js` lines 1-70 (grep, imports and `domains` 65-68), 288-290, 550, 696-704 (grep).
- `f:\Developer\Temp\librechat\api\server\socialLogins.js` lines 55-62, 84-89, 130-137 (grep).
- `f:\Developer\Temp\librechat\api\server\controllers\UserController.js` lines 69-75 (grep).
- `f:\Developer\Temp\librechat\api\server\utils\staticCache.js` lines 24-30 (grep).
- `f:\Developer\Temp\librechat\api\server\routes\agents\index.js` lines 307-318 (grep).
- `f:\Developer\Temp\librechat\api\strategies\openIdJwtStrategy.js` lines 166-172, 264-306 (grep).
- `f:\Developer\Temp\librechat\api\server\services\Files\Local\images.js` lines 89-94 (grep).
- `f:\Developer\Temp\librechat\api\server\services\Files\Local\crud.js` lines 179-204 (grep).
- `f:\Developer\Temp\librechat\.github\workflows\` (directory listing only).
- `f:\Developer\Temp\librechat\packages\` (directory listing only).
- `f:\Developer\Temp\librechat\` root (directory listing only).
- `f:\Developer\Temp\admin-panel\server.ts` lines 1-154 (full).
- `f:\Developer\Temp\admin-panel\package.json` lines 1-148 (full).
- `f:\Developer\Temp\admin-panel\` root and file listing (directory listing and find_by_name only).
- Git state: `git status --short --branch`, `git log -n 5 --oneline`, `git branch --show-current` (run in `f:\Developer\Temp\librechat`).
- Decision 1 searches (repo-wide, excluding `node_modules`, `dist`, lockfiles, logs): `supabase`, `postgres`, `pgvector`, `vectorSearch`, `atlas`, `embedding`; `packages/data-schemas/package.json` (line 72, 79); `packages/data-schemas/src/postgres/*.ts` (pool.ts L1-31, backend.ts L13-20, favorite.ts L21-31, migrations.ts L4-16, L44-45, import.ts L1-113); `packages/api/src/app/persistence.ts` L1-101; `api/models/index.js` L1-40; `packages/data-schemas/src/schema/memory.ts` L1-51; `packages/data-schemas/src/schema/file.ts` L83-94, L186-190; `docker-compose.yml`, `deploy-compose.yml`, `rag.yml`, `utils/docker/test-compose.yml`, `helm/librechat-rag-api/*`, `search/README.md` L1-215, `search/.env.example` L15-30, `packages/data-schemas/misc/ferretdb/docker-compose.ferretdb.yml` L1-21, `packages/api/src/files/rag.ts`, `packages/api/src/files/text.ts`, `packages/api/src/app/checks.ts` L271-284, `api/server/routes/config.js` L165-172.
- Decision 2 reads: `packages/data-provider/src/config.ts` L3477-3586 (interface schema); `packages/api/src/admin/config.ts` L1113-1197, L2567; `packages/api/src/admin/auditLog.ts` L306; `packages/api/src/admin/context.ts` L10-12; `packages/api/src/admin/users.ts` L136; `packages/api/src/admin/roles.ts` L334, L1356; `packages/api/src/admin/langfuse.ts` L357; `api/server/middleware/feedback.ts` L11-17; `api/server/middleware/terms.ts` L80-84; `packages/api/src/schedules/service.ts` L516-540, L995-998, L1302-1307; `packages/api/src/traces/handlers.ts` L130-133, L240-275; `packages/api/src/traces/limiter.ts` L22-26; `packages/api/src/files/retention.ts` L1-137; `packages/api/src/shared-links/config.ts` L63-68, L110-113; `api/server/routes/config.js` L165-172, L381-387; `api/server/routes/roles.js` L14-19, L100-104; `api/server/routes/memories.js` L16-19, L73-79; `api/server/routes/files/files.js` L54, L817-820, L871-876; `api/server/routes/agents/tools.js` L8-25; `api/server/routes/agents/management.js` L28-57; `api/server/routes/agents/skills.js` L3-28; `api/server/index.js` L91, L271, L333-335, L476-530 (route mounts); `client/src/components/` (directory listing only); `client/src/utils/memory.ts` (existence); root `package.json` L17-19, L43-44, L144-145; `packages/api/src/endpoints/tokenConfig.ts` L40-44; `packages/data-schemas/src/schema/balance.ts` L1-91.

- 2026-11-28 reads (domain and credentials): `packages/api/src/oauth/csrf.ts` L22-33, L68-72, L95-99, L117-121, L153-157; `client/src/Providers/themeCache.ts` L141-146; `packages/data-provider/src/request.ts` L284-288, L337-349, L415-421, L463-509 (partial); `api/server/middleware/setHeaders.js` L1-9; `api/server/experimental.js` L12-18 (grep); `api/server/index.js` L430 (grep); `.env.example` L14-18, L30, L66-67, L69-74, L94, L1007-1017 (names and comments only; no secrets read); `api/server/routes/auth.cross-site.test.js` L1-60 (test mocks only); `api/server/routes/banner.js` L1-18; `api/server/routes/rum.js` L1-40; `api/server/routes/static.js` L1-12; `api/server/routes/endpoints.js` L1-20; `api/server/routes/models.js` L1-8; `api/server/routes/settings.js` L13-56; `api/server/routes/share.js` L55-62, L344-416, L560-766 (grep); `api/server/routes/mcp.js` L69-74, L121-129, L745-1151 (grep); `api/server/routes/` directory listing; `scripts/mongo-memory.mjs` L1-29; `Dockerfile.multi` L1-149; `helm/librechat` and `helm/librechat-rag-api` (directory listing); git shallow state (`git rev-parse --is-shallow-repository`, `git rev-list --count HEAD`, `git log -n 1`). Searches: `document.cookie`, `withCredentials`, `Authorization`, `axios.create`, `Access-Control-Allow|cors`, `requireJwtAuth|optionalJwtAuth|requireAdmin|requireCapability` in routes.

Not read (noted as UNVERIFIED where relevant): `api/server/routes/*.js` (per-route auth), `api/server/services/Config/*`, `packages/api/src/admin/*`, `packages/data-schemas/src/*` (except balance), `packages/data-provider/src/config.ts`, `Dockerfile.multi`, `helm/*`, `deploy-compose.yml`, `.dockerignore`, `.gitignore`, `.env*` contents (intentionally skipped), `admin-panel/src/*` (outside workspace scope).
