# Supabase, Postgres, pgvector, and Vector Search References

Decision 1: all persistent data for LibreChat and Pico core must live in MongoDB. No Supabase migration is proposed here. Status: confirmed by the owner (brief, 2026-11-28).

Label mapping required by the owner: class (a) and class (b) mean **remove or replace**; class (c) means **irrelevant**.

Classification:

- **(a) Must be removed or replaced**: contradicts the MongoDB-only decision, and is shipped or wired today.
- **(b) Planned, not yet implemented**: a plan or infra stub that must not ship under the decision.
- **(c) Irrelevant**: test-only, comments, or unrelated matches.

Search scope: the whole repo at `f:\Developer\Temp\librechat`, excluding `node_modules`, `dist`, lockfiles, and log files. Searches used the terms `supabase`, `postgres`, `postgresql`, `pgvector`, `pg`, `vectorSearch`, `atlas`, `knnBeta`, `embedding`, `vector`, and `RAG_API_URL`.

## Supabase

- **No occurrences in code, config, compose, Helm, or docs** (except this plan's own Open question, which is being removed; see `IMPLEMENTATION_PLAN.md`). Classification: (c), none found.
- Supabase Auth: not referenced. The current auth is Passport JWT, LDAP, OpenID, and social login (`api/server/index.js`, lines 454-465).

## Postgres in the runtime code path

These are the items that conflict with the decision.

| # | File | Line(s) | What it is | Class | Action |
| --- | --- | --- | --- | --- | --- |
| P1 | `packages/data-schemas/package.json` | 72, 79 | `pg` runtime dependency and `@types/pg` dev dependency | (a) | Remove after P2 to P5 are removed. |
| P2 | `packages/data-schemas/src/postgres/pool.ts` | 1-2, 30-31 | `pg.Pool` creation (`createPostgresDatabase`) | (a) | Remove the `postgres/` folder. |
| P3 | `packages/data-schemas/src/postgres/backend.ts` | 13-20 | `createPostgresFavoriteBackend` | (a) | Remove with P2. |
| P4 | `packages/data-schemas/src/postgres/favorite.ts` | 21-31, 49-117 | Postgres tool-favorites methods (`tool_favorites`, erasure, readiness tables) | (a) | Remove. Mongo implementation is `packages/data-schemas/src/methods/favorite.ts` (verified in `schema/favorite.ts`). |
| P5 | `packages/data-schemas/src/postgres/migrations.ts` | 4-16, 44-45, 49 | Postgres DDL and a hard PostgreSQL 16 version check | (a) | Remove. |
| P6 | `packages/data-schemas/src/postgres/import.ts` | 1-113, 115-227 | Mongo-to-Postgres favorites import | (a) | Remove. |
| P7 | `packages/data-provider/src/config.ts` | 4865-4867 | `persistenceConfigSchema`: `favorites: z.enum(['mongo', 'postgres']).default('mongo')` | (a) | Change enum to `['mongo']` (or drop the field). Default already `mongo`. |
| P8 | `packages/api/src/app/persistence.ts` | 15-76 | `createFavoriteRuntime`: Postgres branch reads `persistence.postgres.connectionStringEnv` | (a) | Keep only the Mongo branch, or delete the runtime and call Mongo methods directly. |
| P9 | `api/models/index.js` | 5, 21-25 | Imports `createPostgresFavoriteBackend` and wires it into the favorites runtime | (a) | Replace with `createToolFavoriteMethods(mongoose)`. |
| P10 | `api/models/index.js` | 46 | `initializeFavorites` delegates to the runtime | (a) | Keep the function, simplify it to a no-op or Mongo-only init. |
| P11 | `api/server/index.js` | 269-270 | `initializeFavorites(await loadCustomConfig(...))` and `closeFavorites` shutdown | (a) (behavior change only) | Keep as a Mongo no-op or remove after P8. |
| P12 | `packages/data-schemas/src/index.ts` (**UNVERIFIED** exact export lines) | n/a | Exports `createPostgresFavoriteBackend`, `PostgresOptions` | (a) | Remove exports after P2 to P6. |

Note: the Postgres branch is **opt-in**. The default is `mongo` (P7). It is still shipped code, so the decision needs an explicit removal.

## Postgres in deployment files (RAG and pgvector)

The main backend never connects to Postgres directly. File embeddings go through the external `rag_api` service over HTTP (`RAG_API_URL`), and that service's pgvector database is the vector store. These are external infrastructure, but they are still Postgres.

| # | File | Line(s) | What it is | Class | Action |
| --- | --- | --- | --- | --- | --- |
| R1 | `docker-compose.yml` | 75-84 | `vectordb` service, `pgvector/pgvector:0.8.0-pg15-trixie` | (a) | Remove if RAG is removed for beta. If RAG is kept, see Decision point below. |
| R2 | `docker-compose.yml` | 85-96 | `rag_api` service, `DB_HOST=vectordb` (line 89), `env_file: .env` | (a) | Same as R1. |
| R3 | `deploy-compose.yml` | 94-102 | `vectordb` (same image and credentials) | (a) | Same as R1. |
| R4 | `rag.yml` | 4-22 | `vectordb` on host port `5433` and `rag_api` with Postgres env (lines 17-22) | (a) | Same as R1. |
| R5 | `helm/librechat-rag-api/Chart.yaml` | 29-33 | Bitnami `postgresql` chart as a dependency | (a) | Same as R1. |
| R6 | `helm/librechat-rag-api/values.yaml` | 17-35 | `postgresql` values, `database: librechat-vectordb`, pg16 | (a) | Same as R1. |
| R7 | `helm/librechat-rag-api/templates/configmap.yaml` | 6-8 | `POSTGRES_DB`, `POSTGRES_USER`, `DB_HOST` | (a) | Same as R1. |
| R8 | `helm/librechat-rag-api/templates/rag-deployment.yaml` | 58-64 | `POSTGRES_PASSWORD` from secret | (a) | Same as R1. |
| R9 | `helm/librechat-rag-api/templates/vectordb-secret.yaml` | 1-12 | Random Postgres passwords | (a) | Same as R1. |
| R10 | `utils/docker/test-compose.yml` | 43-63 | Test stack with `vectordb` and `rag_api` | (c) test-only | Keep as test infra. Not used by runtime. |
| R11 | `scripts/images.test.mjs` | 74-85 | Image name strings for `pgvector/pgvector` | (c) | None. |

Backend code that calls RAG (not Postgres, shown for context):

| # | File | Line(s) | Note |
| --- | --- | --- | --- |
| C1 | `packages/api/src/files/rag.ts` | 53-57, 100-106 | Deletes and queries vectors via `RAG_API_URL` |
| C2 | `packages/api/src/files/text.ts` | 83-86, 103, 123 | Text extraction via RAG when configured |
| C3 | `packages/api/src/app/checks.ts` | 271-284 | RAG health check at startup |
| C4 | `api/server/routes/config.js` | 168 | `ragEnabled: Boolean(process.env.RAG_API_URL?.trim())` |
| C5 | `api/server/routes/files/files.js` | 874, `images.js` 144, `api/server/services/Files/process.js` 1087 | `ragConfigured` flag |

Decision point D-RAG: Keep RAG (with the external pgvector service) or remove it for beta. Removing RAG removes R1 to R9 and C1 to C5 behavior. Keeping RAG keeps a Postgres dependency outside the backend, which must be explicitly approved as an exception to the MongoDB-only rule.

## Chat search PoC (planned, not in the runtime)

| # | File | Line(s) | What it is | Class | Action |
| --- | --- | --- | --- | --- | --- |
| S1 | `search/README.md` | 1-8, 98 | Track 1 search PoC: PostgreSQL 17 + pgvector (`chat_search_db`), FerretDB, ClickHouse | (b) planned | Remove from the active track. It contradicts the MongoDB-only decision. |
| S2 | `search/README.md` | 118-121, 146-164 | FerretDB and `chat_search_*` roles, `vector` and `pg_trgm` extensions | (b) | Same as S1. |
| S3 | `search/.env.example` | 15-30 | Credentials for FerretDB and `chat_search_db` | (b) | Same as S1. Also contains credential placeholders. Do not copy into `.env`. |
| S4 | `search/` (folder) | n/a | Four-service PoC compose stack | (b) | Remove or move out of the repo. |

Note: `search/README.md` references `PLAN.md` ("PostgreSQL search schema"). That file was **not found in this repo** during this session (**UNVERIFIED** whether it exists in another worktree).

## FerretDB (Postgres-backed, Mongo wire protocol)

FerretDB is not MongoDB. It stores data in PostgreSQL and speaks the Mongo wire protocol.

| # | File | Line(s) | What it is | Class | Action |
| --- | --- | --- | --- | --- | --- |
| F1 | `packages/data-schemas/misc/ferretdb/docker-compose.ferretdb.yml` | 1-21 | FerretDB differential-test harness (`ferretdb-postgres`, `ferretdb` on 27020) | (c) test-only | Keep as a conformance harness. Do not use FerretDB as the production Mongo. |
| F2 | `packages/data-schemas/src/tenant/harness.ts` | 5-9 | Comment: harness works on mongodb-memory-server or FerretDB, PostgreSQL engine has its own harness | (c) | None. |
| F3 | `packages/data-schemas/src/utils/retry.ts` | 22-25 | Comment about FerretDB/DocumentDB deadlocks | (c) | None. |

## Vector search: is Atlas or MongoDB-native vector search supported?

Result: **not implemented in this code**.

- Memory items are key-value text, not embeddings. `packages/data-schemas/src/schema/memory.ts`, lines 10-46, define `userId`, `key`, `value`, `agentId`, `tokenCount`, `updated_at`, and `tenantId`. There is no vector or embedding field.
- No `$vectorSearch`, `knnBeta`, or Atlas Search usage was found in `packages/api/src`, `packages/data-schemas/src`, or `api/` (grep results). **Confirmed by search.**
- File embeddings are not stored in MongoDB. The main backend only records bookkeeping fields such as `embedded`, `embeddingOwnersComplete`, and `metadata.embeddedEntities` (`packages/data-schemas/src/schema/file.ts`, lines 83-94 and 186-190). The vectors themselves live in the external RAG API (pgvector), reached via `RAG_API_URL`.

What would be needed for MongoDB-native vector memory (describe only):

1. A new embedding field on the memory schema (`packages/data-schemas/src/schema/memory.ts`), plus an embedding provider in `packages/api`.
2. An Atlas Vector Search index on the memory collection, with the user, tenant, and agent fields as filters. **UNVERIFIED** from the code: whether the target Atlas tier and plan support `$vectorSearch`, and whether the local dev and CI stack (FerretDB, mongodb-memory-server) supports it. Vector search is not available on mongodb-memory-server, so tests would need a stub or an Atlas test cluster.
3. A backfill job for existing memory rows, and a retention rule for the vector copy.
4. A decision on whether memory layer 3 (vector recall) is in beta. The Pico plan places it in V1 (`IMPLEMENTATION_PLAN.md`, Beta/V1 scope).

Recommendation: keep memory layers 1 and 2 as key-value (current code). Treat vector memory as a V1 item behind a feature flag (Phase 4b), and confirm the Atlas plan before any design work.

## Other MongoDB-only checks (for Decision 1)

Pico core data must be in MongoDB. Checked in code:

| Data | Evidence | Status |
| --- | --- | --- |
| Users, sessions | Passport and session stores; `express-session` uses `getLogStores` (`api/server/socialLogins.js`, lines 55-57) | UNVERIFIED store for non-OpenID sessions (cache, possibly Redis or memory). |
| Billing and quota records | `packages/data-schemas/src/schema/balance.ts`, lines 5-88 (`tokenCredits`, `reservations`, `pendingRefill`) | Mongo. Confirmed. |
| Transactions | `packages/data-schemas/src/methods/transaction.ts` (matches found) | Mongo (**UNVERIFIED** full read). |
| Memory items | `packages/data-schemas/src/schema/memory.ts`, lines 10-46 | Mongo. Confirmed. |
| Presets | `api/server/index.js` line 496 (`/api/presets`) | UNVERIFIED storage schema. |
| Feature flags and admin config overrides | `packages/api/src/admin/config.ts`, lines 1177-1197 (`overrides`, `tombstones`, revision) | Storage collection **UNVERIFIED**; admin config is reached via `/api/admin/config` (`api/server/index.js` line 477). |
| Audit log | `packages/api/src/admin/auditLog.ts`, line 306; `packages/data-schemas/src/methods/auditLog.ts` (exists) | Mongo likely; **UNVERIFIED** collection name and whether it stores old and new values. |
| Favorites | Mongo default, Postgres optional (P1 to P12) | Mongo default; Postgres path must be removed. |

## Summary of actions

- Remove the Postgres favorites backend (P1 to P12).
- Decide D-RAG: remove RAG and its pgvector stack for beta, or keep it as a documented exception.
- Remove the `search/` PoC from the active repo track (S1 to S4).
- Keep FerretDB only as a test harness (F1 to F3).
- Keep memory as key-value. Vector memory is not implemented, and any future design needs an Atlas plan check.
