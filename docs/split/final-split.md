# Final split plan: beta deploy

Status date: 2026-12-03. Source of truth for task status: `docs/split/todo.html`. This document turns that checklist into a single deploy plan. It does not replace `IMPLEMENTATION_PLAN.md`, which holds the long-form analysis and risk register.

## 1. Decided architecture

Owner decisions already recorded in `todo.html`:

- **Direct cross-domain, no proxy** (`D1-04`, 2026-11-29). The browser on `go.askpico.app` calls `api.askpico.app` directly with explicit CORS origins and credentials. No same-site proxy. The former Cloudflare Pages `/api/*` proxy was removed on 2026-12-02; the Pages middleware now injects the runtime API-origin meta tags into the shell. Verified on `go.askpico.app` on 2026-12-03: the shell points at `https://api.askpico.app`, browser resource loading calls `https://api.askpico.app/api/config`, `/api/auth/refresh` and `/api/banner` directly, and no Pages `/api/*` proxy is used.
- **Domains** (`D1-05`): frontend `go.askpico.app`, API `api.askpico.app`, admin panel `admin.askpico.app`. The old `chat` subdomain is retired.
- **Beta scope** (`D1-01`): 107 features ON, 93 OFF (owner confirmed 2026-11-29).
- **Branch flow** (`D1-02`): test on `beta-test`, then merge tested work into `beta-quick`.

Target topology:

| Component | Host | Built from | Serves |
| --- | --- | --- | --- |
| API (Express) | `api.askpico.app` (Railway) | `Dockerfile.multi`, target `api-only`, `SERVE_FRONTEND=false` | `/api/*`, `/oauth`, `/health`, `/livez`, `/readyz`, `/metrics`. Returns 404 for `/` |
| Frontend (static SPA) | `go.askpico.app` (Cloudflare Pages project `askpico-beta`) | `client/dist` | Vite SPA. Reads API origin at runtime |
| Admin panel | `admin.askpico.app` (separate repo `f:\Developer\Temp\admin-panel`) | Its own build | Calls `api.askpico.app` admin routes |
| MongoDB | Atlas or Railway | n/a | All persistent data (`MONGO_URI`) |

Note: the monolith image (`api-build` target) remains the fallback. It is not the beta target.

Current implementation note: Railway currently builds the root `Dockerfile` with `SERVE_FRONTEND=false`; the optimized `Dockerfile.multi` `api-only` target is still the follow-up tracked by `D5-02`. Since 2026-12-03 the root image starts through `utils/docker/entrypoint.sh`, which prepares `/app/uploads`, maps `/app/client/public/images` into that volume, and drops the application process to `node` with `su-exec`.

## 2. What is already done

From `todo.html`:

- **Baseline (B-01 to B-08):** install, build, lint, API tests, backend start, email login, one streamed chat, admin route all pass locally.
- **Day 1 (decisions):** complete except `D1-03` (auth approach), which is referenced by `D3-02`.
- **Day 2 (API standalone):** `D2-02` env split, `D2-04` `SERVE_FRONTEND` guard, `D2-07` health endpoints pass locally with `SERVE_FRONTEND=false`.
- **Day 3 (frontend standalone):**
  - `D3-01` runtime `API_ORIGIN` via `<meta name="librechat-api-origin">`. Done.
  - `D3-02` `withCredentials` on login, logout, refresh. Local cross-origin pass. Partial pass on Pages proxy 2026-11-30.
  - `D3-03` SSE uses `apiBaseUrl()`. Local cross-origin stream pass. Not run on live origins.
  - `D3-05` Beta OFF UI entries hidden in `registry.tsx`. Registry spec 44/44. Not checked in browser.
  - `D3-07` login, send, stop, regenerate, edit pass locally. Not run on `go.askpico.app`.
- **Day 4:** `D4-01` partial. `USER.MCP_SERVERS.USE` off in DB, `/api/keys` admin-only in code, agents return 403 for USER.
- **2026-12-03 production cutover:** `go.askpico.app` is attached to the correct Pages project and serves the current Pico shell; `auth.askpico.app` remains on the separate auth project. The admin panel is deployed on Railway at `admin.askpico.app` and points server-side at `https://api.askpico.app`. Railway volume `askpico-newapi-volume` is attached at `/app/uploads` with status Ready. Text and image uploads now persist across redeploys: image output is symlinked into the volume, the entrypoint migrates the root-owned mount to `node` ownership and then drops privileges, and `RAILWAY_RUN_UID` has been removed. Production CORS is hardened to only `https://go.askpico.app` and `https://admin.askpico.app`; `DOMAIN_CLIENT=https://go.askpico.app`.

## 2b. Launch evidence (2026-12-03 production verification)

- **Load smoke (D6-09):** 10 concurrent chats against `api.askpico.app` from a real browser context, generation protocol v2, model `anthropic/claude-haiku-5.5` via OpenRouter. 10/10 admitted (median 1.3s), 10/10 streams completed with correct output — completion min 4.2s, median 4.7s, max 5.2s on one Railway replica. No server errors in Railway logs.
- **Beta OFF enforcement re-verified in production:** as USER, `/api/mcp/servers` 403, `/api/keys` 403, `/api/code-environments` 403, `/api/agents` forbidden with browser-genuine CORS headers.
- **Health (D7-02):** `api/health` + `/readyz` 200, `go` 200, `admin/health` 200. TLS certs valid into 2027 on all three domains.
- **Frontend unit tests fixed:** the fork's `useHasAccess` gate on `useListAgentsInfiniteQuery` broke upstream tests that render without `AuthContext`; both suites now mock the access hook (repo-established pattern) — 17/17 pass locally.
- **`Dockerfile.multi` `api-only` target** now mirrors the classic Dockerfile runtime contract: entrypoint prepares `/app/uploads`, symlinks `/app/client/public/images`, drops to `node` via `su-exec`. Split-image migration itself remains post-launch.

## 3. Open items (blocking or pending)

- **`D3-04`** model selector tiers: blocked on owner decision `O-05`. Tier routing (MOD-02) and quota code are not in the repo.
- **`D4-01`** Beta OFF gating: done by hand, not by config flag. Code environments still open. The flag registry (`docs/split/phase-4b1-plan.md`) is planned only.
- **Resolved 2026-12-03:** `go.askpico.app` CSP and direct API access are verified; real authenticated SSE is verified with OpenRouter `anthropic/claude-haiku-5.5`; the admin panel is deployed and pointed at `api.askpico.app`; the upload volume is writable, both text and image uploads are verified persistent across an API redeploy, and the runtime UID-0 workaround has been replaced by an entrypoint that drops to `node`; production CORS is hardened. The backend test subdomain `back.askpico.app` was retired, and the API uses the final domain `https://api.askpico.app` with a valid Railway certificate and `serverDomain` verified. `wow.askpico.app` and `askpico-beta.pages.dev` are no longer allowed CORS origins.
- ~~**Baseline record:** `docs/split/baseline.md` does not exist~~ — **resolved.** `docs/split/baseline.md` now exists and records the passing baseline: install, builds, lint, API tests (318 suites, 7430 passed, 0 failed with `MONGOMS_SYSTEM_BINARY` set), backend start, email login, streamed chat (stub and real provider), and admin route checks. `beta-preconditions.md` has been updated to match.

## 4. Deploy sequence

### Step 1: Backend image (`D2-01`)

```
docker build --target api-only -f Dockerfile.multi -t askpico-api-only .
docker run --rm --entrypoint ls askpico-api-only /app/client
```

Pass: build succeeds, and `/app/client` does not list `dist`.

### Step 2: Railway API service (`D5-02`, `D5-01`)

- MongoDB (Atlas or Railway) reachable with `MONGO_URI`.
- API service from the `api-only` target.
- Set secrets in Railway, not in the repo: `CREDS_KEY` (32 bytes hex), `CREDS_IV` (16 bytes hex), `JWT_SECRET`, `JWT_REFRESH_SECRET`. Generate with `node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"`.
- Set: `SERVE_FRONTEND=false`, `CORS_ORIGINS=https://go.askpico.app,https://admin.askpico.app`, `COOKIE_DOMAIN=.askpico.app`, `HOST=0.0.0.0`, `ADMIN_PANEL_URL`.
- Attach a volume at `/app/uploads` (`D2-06`, `D5-07`).

Pass: `/health` and `/readyz` return 200, `/` returns 404.

### Step 3: DNS (`D5-06`)

Cloudflare records for `api.askpico.app`, `go.askpico.app`, `admin.askpico.app`. Each must resolve over HTTPS.

### Step 4: Frontend deploy (`D5-03`)

- Build `client` with the runtime API origin meta tag (`D3-01`). The API origin must not be baked at build time.
- Deploy `client/dist` to `go.askpico.app`.

### Step 5: Admin panel (`D5-04`, `D4-05`)

- Set `VITE_API_BASE_URL=https://api.askpico.app` in its repo.
- Check login and one admin page against the deployed API.

### Step 6: Cross-domain verification (`D3-02`, `D3-03`, `D3-06`, `D3-07`)

Run the checks in `.windsurf/workflows/d2-deploy-verify.md`, sections 4 to 7:

- Login from `https://go.askpico.app`. Refresh cookies scoped to `.askpico.app`.
- `/api/user` with bearer returns 200.
- Chat SSE streams from `api.askpico.app`. Use a real provider key, or record as not verified.
- CSP header on `go.askpico.app` allows `api.askpico.app`. No CSP errors in console.
- Browser flow: login, send, stop, regenerate, edit.

Pass: each check is recorded in `todo.html` with evidence, or left unchecked with a reason.

### Step 7: Production checks (`D6-06`, `D6-08`, `D6-09`)

- CORS, cookies, SSE on production domains (one pass).
- `curl -s -i https://api.askpico.app/api/config` shows no secrets. Beta OFF routes return 404 or disabled.
- About 10 concurrent chats on one replica. Record error count and latency. Use a real key, or record as not verified.

## 5. Gating before beta users

- `D4-01` done by config flag, not by hand. Minimum for beta: backend returns 403 or 404 for every Beta OFF route, not only hides UI.
- Code environments: decide ON or OFF for beta, then gate.
- `D3-04` and `D4-06` / `D6-05` waiting on `O-05`. Beta can launch with these as OFF or as deferred, but that needs owner confirmation.

## 6. Git and rollback

- Commit and push only with owner approval (per `d2-deploy-verify.md`, "Do not").
- Do not change the production `api-build` stage.
- Rollback for the frontend: redeploy the previous static build.
- Rollback for the API: Railway "Redeploy previous deployment". Revert `SERVE_FRONTEND` to keep the API up if frontend serving is needed.
- Restore point: create a tag at the confirmed HEAD (owner approval needed, see `beta-preconditions.md`).

## 7. Definition of done for beta

- All items in `todo.html` Days 2 to 6 that are in beta scope are checked with evidence.
- Items not run are left unchecked with the reason.
- `docs/split/baseline.md` exists (done — records the passing baseline).
- Owner has approved beta scope, branch base, and restore tag.
