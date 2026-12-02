# Beta preconditions

Originally checked on branch `beta-quick` (HEAD `cd22d3b`), re-checked 2026-12-02.
Original result: STOP at precondition 1. **Updated result: preconditions 1–4 and 6 pass; 5 remains pending owner approval.**

| # | Precondition | Result | Evidence |
| --- | --- | --- | --- |
| 1 | `docs/split/baseline.md` exists and records passing install, build, lint, API tests, login, one streamed chat, admin load | **PASS** (2026-12-02) | File exists. Records: install PASS, builds PASS, lint PASS, API tests PASS (318 suites, 7430 passed, 0 failed with `MONGOMS_SYSTEM_BINARY` set), backend start PASS, email login PASS, streamed chat PASS (stub and real OpenRouter provider), admin route PASS. |
| 2 | `docs/split/features.md` exists (Group and Beta status) | PASS | File exists. Beta column ON 107, OFF 93, DECIDE 0. Owner confirmed 2026-11-29 (recorded in `final-split.md` and `todo.html`). |
| 3 | `admin-only-features.md` and `admin-api-contract.md` exist | PASS | Both files exist. |
| 4 | `npm-license-commercial.md` exists | PASS | File exists. UNKNOWN: 1 (`github-slugger`). Open item, not a blocker for the lean branch. |
| 5 | Owner approved beta scope and removal manifest | **PENDING** | Phase 1 manifest not created. Owner approval not given. |
| 6 | `.env` is not in git. Only `.env.example` tracked | PASS | `git ls-files` shows no `.env`. Tracked example files: `.env.example`, `api/test/.env.test.example`, `search/.env.example`. |

## Other findings

- **Branch name:** plan says branch from `split/backend-standalone`. That branch was deleted and replaced by `beta-quick` (same content, `581ba17`). Owner must confirm `beta-quick` as the base.
- **Tag:** `split-baseline` exists. Its target commit was not verified in this pass.
- **Archive tag:** `archive/full-librechat-2026-11-28` does not exist yet. Needs owner approval (plan Phase 0, step 2).

## Owner actions needed before Phase 0

1. ~~Create `docs/split/baseline.md`~~ — done, see precondition 1.
2. Confirm `beta-quick` as the base instead of `split/backend-standalone`.
3. Approve creating tag `archive/full-librechat-2026-11-28` at the confirmed HEAD SHA.
4. Approve creating branch `beta/lean` from that base.

Not touched: `main`, `split-baseline`, `archive/*`, `.env`, `f:\Developer\Temp\admin-panel`.
