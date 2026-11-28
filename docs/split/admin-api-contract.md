# Admin API Contract (Feature Flags)

Status: planned. Not implemented. Exact paths, request bodies, and response schemas are to be confirmed in Phase 4b.5 against the existing admin routes. The existing admin config handlers are in `packages/api/src/admin/config.ts`, which this doc does not yet verify route-by-route.

All routes require the `ADMIN` role (`packages/data-provider/src/roles.ts`, lines 27-36). Non-admin callers get `403`.

## Endpoints (proposed)

- `GET /api/admin/features`: list every flag in the registry with `name`, `value` (effective), `betaDefault`, `override` (set or not), `description`, and `updatedAt`.
- `PATCH /api/admin/features/:name`: set a flag override. Body: `{ "value": boolean, "expectedRevision"?: string }`. Unknown `name` returns `404`.
- `DELETE /api/admin/features/:name`: remove the override, so the beta default applies again. Unknown `name` returns `404`.

Each write records an audit entry (actor, timestamp, old value, new value). Retention 3 years (Q16).

## Public subset (for the frontend)

The frontend reads only public flags. Model names, provider keys, tier logic, and admin numbers never appear in this response. The public subset is defined in Phase 4b.4.

## Open points

- Whether the existing admin config routes (`PUT`, `PATCH /fields`, `POST /changes`) are reused for `features` or a dedicated route is added. Decided in Phase 4b.5.
- Exact revision header or body field, reusing the existing `expectedRevision` pattern if it applies.
