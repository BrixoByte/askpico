# Open Questions

Fill in the "Decided by" column (name and date). One line per question. Source sections are in `IMPLEMENTATION_PLAN.md` (Open questions, Confirmed decisions) and the companion docs.

## Confirmed in the owner brief (2026-11-28)

| # | Decision | Source | Decided by |
| --- | --- | --- | --- |
| C1 | Frontend `go.askpico.app` (corrected from `chat.askpico.app` by owner, 2026-11-29), API `api.askpico.app`, admin `admin.askpico.app` | `IMPLEMENTATION_PLAN.md`, Confirmed decisions 1 | Owner (brief) |
| C2 | Railway default domains (`*.up.railway.app`) are not used | `IMPLEMENTATION_PLAN.md`, Confirmed decisions 1 | Owner (brief) |
| C3 | MongoDB only; no Supabase | `supabase-references.md`, Decision 1 | Owner (brief) |
| C4 | Admin-controlled features are enforced server-side | `admin-only-features.md`, Decision 2 | Owner (brief) |
| C5 | Frontend base URL is runtime (`<base href>`), not build-time | `IMPLEMENTATION_PLAN.md`, Confirmed decisions 4 | Owner (brief) |
| C6 | Admin panel is at `f:\Developer\Temp\admin-panel` and deployed at `admin.askpico.app` | `IMPLEMENTATION_PLAN.md`, Confirmed decisions 5 | Owner (brief) |
| C7 | Beta ON 107 / OFF 93 recommendation confirmed | `features.md` summary; Day 1 D1-01 | Owner (2026-11-29) |
| C8 | Auth transport: hybrid. Bearer for API calls and streaming; httpOnly refresh and session cookies on `Domain=.askpico.app`, with credentialed CORS for the refresh call. The earlier same-origin proxy recommendation was rejected for SSE | Day 1 D1-03 | Owner (2026-11-29) |
| C9 | SSE streaming path: direct. Browser on `go.askpico.app` streams from `api.askpico.app` with CORS (explicit origin and credentials). No proxy | Day 1 D1-04 | Owner (2026-11-29) |
| C11 | Branch flow: `beta-test` is default; after success testing on `beta-test`, merge into `beta-quick`. Confirmed by owner | Day 1 D1-02 | Owner (2026-11-29) |
| C10 | Beta OFF list frozen per recommendation: beta is core and essential only. An OFF item moves to ON only if Beta must = Y and group is Core. No OFF row currently meets this, so 93 stay OFF | Day 1 D1-06 | Owner (2026-11-29) |

## Open

| # | Question | Why it matters | Decided by |
| --- | --- | --- | --- |
| 1 | Cross-origin design: cookies with `Domain=.askpico.app` plus credentialed CORS, or a same-origin proxy at `go.askpico.app/api` to `api.askpico.app`? | Decides Phase 4 (R2, R3). The proxy avoids cross-site cookies entirely. | Owner (chat, 2026-11-28) |
| 2 | Runtime API origin: a runtime config file read by `api-endpoints.ts` (code change), or the proxy in question 1? | Decides Phase 3.5 and 4.4. | Owner (2026-11-29): runtime `API_ORIGIN` injected into the served shell as a `librechat-api-origin` meta tag; `api-endpoints.ts` reads it and falls back to the page base href. |
| 3 | Staging origins for `CORS_ORIGINS`, in addition to `go.askpico.app` and `admin.askpico.app`? | Phase 4 gate. | Owner (chat, 2026-11-28) |
| 4 | Does the admin panel call `api.askpico.app` from the browser? If yes, it needs CORS with credentials. | Phase 4 and `admin-only-features.md`. | Owner (chat, 2026-11-28) |
| 5 | How to read the admin panel source: add `f:\Developer\Temp\admin-panel` to the workspace, or open it in a second session? | Needed to resolve UNVERIFIED admin coupling (B31, R11). | Owner (chat, 2026-11-28); action pending: read admin panel in a second session |
| 6 | Persistent storage for uploads and images: Railway volume (`UPLOADS_DIR`, `IMAGE_OUTPUT_DIR`) or object storage (which provider)? | Phase 6.6 and R4. | Owner (chat, 2026-11-28) |
| 7 | Is Redis provisioned on Railway for beta? | R5, R14, and `USE_REDIS` defaults (UNVERIFIED). | Owner (chat, 2026-11-28) |
| 8 | Beta runs with Railway replicas = 1 (recommended)? | R5 and Phase 8.1b. | Owner (chat, 2026-11-28) |
| 9 | Is Cloudflare in front of Railway (proxied) or DNS-only? | Streaming timeouts (R7) and Phase 5. | Owner (chat, 2026-11-28) |
| 10 | Keep RAG (external `rag_api` with pgvector) for beta, or remove it? | Decision D-RAG in `supabase-references.md`. | Owner (chat, 2026-11-28) |
| 11 | Remove the PostgreSQL favorites backend now (recommended) or after beta? | `supabase-references.md`, P1-P12. | Owner (chat, 2026-11-28) |
| 12 | Remove the `search/` PostgreSQL and FerretDB PoC from this repo? | `supabase-references.md`, S1-S4. | Owner (chat, 2026-11-28) |
| 13 | Is vector memory (layer 3) needed in beta? If yes, is an Atlas plan with Vector Search available (UNVERIFIED)? | Memory design; `supabase-references.md`. | Owner (chat, 2026-11-28) |
| 14 | Which features are admin-controlled and user-hidden in beta? Confirm rows 1-5, 10, 11, 13, 16, 18, 24 of `admin-only-features.md`. | Phase 4b scope. | Owner (chat, 2026-11-28) |
| 15 | Which existing role names are the admin role and the plan owner role? | Phase 4b.3 role checks (role names not read). | Owner (chat, 2026-11-28). Answer: `ADMIN` is the admin and plan owner role for beta. Evidence: `packages/data-provider/src/roles.ts` lines 27-36. |
| 16 | Audit log retention period: 1 year, 3 years, or indefinite? | Phase 4b.4. | Owner (chat, 2026-11-28) |
| 17 | Is image generation in beta? If yes, what per-user monthly cap? | Cost control (`admin-only-features.md`, row 13). | Owner (chat, 2026-11-28) |
| 18 | Are coupon management, moderation and reports, and plan management in scope for beta or V1? Who performs moderation? | `admin-only-features.md`, rows 19, 21. | Owner (chat, 2026-11-28) |
| 19 | Phase 4b store: Option A (reuse admin config overrides) or Option B (new `feature_policies` collection)? | Phase 4b.1. | Owner (chat, 2026-11-28) |
| 20 | Is `Dockerfile.multi` used in production? | Phase 7 and R1 (same `client/dist` dependency). | Owner (chat, 2026-11-28); answered from repo evidence (CI workflows use Dockerfile.multi api-build target) |
| 21 | Target Node version for the backend image (`24.22.3` pinned in `Dockerfile` line 4, or newer)? | Phase 7.1. | Owner (chat, 2026-11-28) |
| 22 | Should `.env` files stay out of git? (`.env` exists at repo root; contents not read.) | Secrets handling. | Owner (chat, 2026-11-28) |
| 23 | `scripts/mongo-memory.mjs` (untracked): keep it local and uncommitted, remove it, or keep it as a dev helper in the repo? (Recommended: keep it out of the split branch.) | Git hygiene for the split branch. | Owner (chat, 2026-11-28) |
| 24 | Create the restore tag `split-baseline` at `4700c44` now? (State change; needs your approval.) | Rollback plan. Shallow clone: only `4700c44` is reachable. | Owner (chat, 2026-11-28) |
| 25 | Which auth provider and social providers stay enabled? | Phase 1 contract and R18. | Owner (chat, 2026-11-28). Answer: email login on (`ALLOW_EMAIL_LOGIN=true`), Google off (`ALLOW_SOCIAL_LOGIN=false`). Guest login: OPEN (no guest flag in `.env.example`; UNVERIFIED). |
| 26 | Production values for `DOMAIN_SERVER` and `DOMAIN_CLIENT` (email and reset links), and `ADMIN_PANEL_URL`? (Proposed: `https://api.askpico.app`, `https://go.askpico.app`, `https://admin.askpico.app`.) | `AuthService.js` lines 65-68, 288-290, 550; `.env.example` lines 69-74. | Owner (chat, 2026-11-28) |
| 27 | Should `COOKIE_DOMAIN` and `CORS_ORIGINS` live in `librechat.yaml` (`configSchema`) or only in env? | Phase 4.1 and 4.2 design. | Owner (chat, 2026-11-28) |
| 28 | Staging database: separate Atlas cluster, or the same cluster with a different database name? | Phase 6 and R8. | Owner (chat, 2026-11-28) |
| 29 | Admin DB access: does `admin-panel` use `mongoose` directly, or only the backend API? | B31, R11. | Pending: read in a separate, read-only session outside this workspace |
| 30 | Is the Helm chart (`helm/librechat`) in scope for the split, or Railway only? | Phase 8 and the helm inventory. | Owner (chat, 2026-11-28) |
| 31 | Approve the partial per-route auth map (`IMPLEMENTATION_PLAN.md`, Backend deep dive), and specify who completes the rest? | Phase 1.2 gate. | Owner (chat, 2026-11-28) |

Count of open questions: 31. Confirmed in brief: 6.
