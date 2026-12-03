# Post-beta plan (v1 roadmap)

Moved out of `todo.html` on 2026-12-03: `todo.html` is now the beta-launch-only checklist.
Everything below is post-launch work, either deferred by owner decision or part of the
full-beta phases. v2 expansion items live in `v2-backlog.md`.

## Deferred beta items (owner decision: post-launch)

- [ ] **D3-04** Model selector limited to Quick, Smart, Deep (Group A1 tier names) *(Normal)*
  - Note: Blocked: needs owner decision on O-05. Tier routing (MOD-02) and quota code are not in the repo, and a frontend-only label change would still expose real model names.
  - Note: 2026-12-03 owner decision: tier/quota work (O-05) is post-launch. Not a beta launch blocker.
- [ ] **D4-01** Gate Beta OFF modules by config flag with default OFF (agents, MCP, web search, STT/TTS, channels, image gen, social login, LDAP/SAML, vector memory) *(Complex)*
  - Note: Start with the list from D1-06. 2026-11-30 partial, done by hand and not by config flag: `USER.MCP_SERVERS.USE` is off in the DB, and `/api/keys` is admin-only in code (not deployed yet). Agents already return 403 for USER. 2026-11-30 deploy 1a3dd40b (6c7171b): `/api/code-environments` returns 403 for USER and 200 for ADMIN. Still open: the config-flag gating itself. 2026-12-03 progress: Phase 4b.1 foundation landed (`feat(split): phase 4b.1 flag registry and policy store`) — optional strict `features` section in configSchema (admin-overridable through the existing section mechanism), `packages/api/src/features/registry.ts` with 14 beta-off gates, pure resolver `isFeatureEnabled` (override wins, unknown fails closed), 5/5 unit tests pass, tsc clean both workspaces. Remaining for full completion: phases 4b.2-4b.6 wire the resolver into each module gate — post-launch per owner decision, since enforcement is already active and verified.
  - Note: 2026-12-03 owner decision: the config-flag mechanism is deferred post-launch. The enforcement outcome itself is already active and verified — agents 403 for USER, code-environments 403 for USER, MCP servers forbidden for USER, `/api/keys` admin-only, and the D6-08 security pass confirms Beta OFF routes return 404 or disabled.
- [ ] **D4-06** Daily quota status shown without numbers (BIL-04) *(Normal)*
  - Note: Deferred until owner decision O-05. No quota code in the repo yet, so there is nothing to verify.
  - Note: 2026-12-03 owner decision: tier/quota work (O-05) is post-launch. Not a beta launch blocker.
- [ ] **D5-02** Railway service: API (from `Dockerfile.multi` api target) *(Normal)*
  - Note: 2026-12-03 update: service runs the root Dockerfile in production. Split-image migration de-risked but deferred post-launch: docker-smoke CI now boot-tests the api-only target end-to-end (run 47140448102 success) — builds without client/dist, boots standalone against MongoDB, /readyz 200, entrypoint ownership correct after the runtime write-path fix. Cutover steps when ready: switch Railway builder to Dockerfile.multi target api-only, confirm volume env, monitor first boot.
- [ ] **D6-05** Quota: daily status shows, tier caps apply *(Normal)*
  - Note: 2026-12-03 owner decision: tier/quota work (O-05) is post-launch. Not a beta launch blocker.

## Phase A: Beta-Test (full testing)

Branch `beta-test`. Unit, integration, E2E, security, load. About 17 days (WS-6).

- [ ] **A-01** Unit tests for feature gates and admin auth *(Normal)*
- [ ] **A-02** Integration: auth, chat streaming, admin config, quota *(Complex)*
- [ ] **A-03** E2E across frontend, backend, admin *(Complex)*
- [ ] **A-04** Run `npm run static-checks` and `npx tsc --noEmit` per changed workspace *(Minor)*
- [ ] **A-05** Run `npm run lighthouse` for startup and message loading changes (per AGENTS.md) *(Normal)*

## Phase B: Split Front & Back (full split)

Branch `split-front-back`. Full split, not only beta scope. About 14 + 13 days (WS-1, WS-2).

- [ ] **B-01** Move the validated `beta-quick` split into `split-front-back` *(Normal)*
- [ ] **B-02** Confirm every Group B module is OFF in staging *(Normal)*
- [ ] **B-03** Complete Beta-Test sign-off before any publish *(Minor)*

## Phase C: Beta Launch hardening

Branch `beta-launch`. Only tested builds. About 8 days (WS-5).

- [x] **C-01** Mongo Atlas or Railway Mongo production setup *(Minor)*
- [ ] **C-02** Monitoring and alerting basics *(Normal)*
  - Note: 2026-12-03 partial: API Prometheus metrics endpoint live — `/metrics` returns 959 metric lines (process CPU/memory/event-loop plus app metrics) with Bearer auth; `METRICS_SECRET` configured on Railway, unauthorized requests get 401. Railway dashboard covers CPU/memory/restart/deploy observability. Open: alerting — no alertmanager/uptime consumer wired yet; post-launch decide whether Railway notifications suffice or an external uptime ping on /health is wanted.
- [ ] **C-03** Backup schedule (automatic) and restore test *(Normal)*
- [ ] **C-04** Go or no-go gate against roadmap Gate 6 *(Minor)*
