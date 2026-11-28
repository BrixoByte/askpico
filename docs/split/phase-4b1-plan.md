# Phase 4b.1: Flag Registry and Policy Resolver

## Status

Decisions recorded by owner. Implementation not started.

Not implemented. Planned only. Kept for future use.

## Goal

A single flag registry and a policy resolver, with beta defaults, that later phases (4b.2 to 4b.6) use to decide whether a feature is on.

## Findings from the read-only check

- Admin overrides are section-based. `ConfigSection` is a `configSchema` key (`packages/data-schemas/src/admin/capabilities.ts`, line 58).
- Overrides, capabilities, and audit all operate on top-level `librechat.yaml` sections.
- Reusing the existing override store for flags therefore needs a new `features` section in `configSchema`. This changes the `librechat.yaml` contract.
- Unit testing needs `node_modules`. `npm ci` was approved only for Phase 0.

## Decided plan

**Owner decision: Option 1 approved.** Add an optional `features` section to `configSchema`. Flags are managed from the admin panel through the admin API, not by editing `librechat.yaml` by hand.

1. Add an optional `features` section to `configSchema` in `packages/data-provider/src/config.ts`, with booleans and beta defaults. All Group A and B flags are off. Unset means no change.
2. Registry file `packages/api/src/features/registry.ts`. One entry per flag with `name`, `betaDefault`, `owner: 'ADMIN'`, and `description`. Lookup only.
3. Resolver `isFeatureEnabled(appConfig, name)`. Returns the override if set, otherwise `betaDefault`. Pure function. Takes config as input.
4. Unit test `packages/api/src/features/registry.spec.ts` covering: default applies with no override, override wins, unknown flag fails closed.
5. One commit: `feat(split): phase 4b.1 flag registry and policy store`. `.env.example` untouched.

Admin endpoints for flag control are recorded in `docs/split/admin-api-contract.md`.

## Decisions (owner)

- **Option 1 approved:** add the `features` section to `configSchema`, as described above.
- **Admin control:** flags are managed from the admin panel through the admin API. The admin panel is a separate project and calls the backend admin endpoints. Its source is not read in this repo.
- **Approved for later implementation:** `npm ci` and one `npx jest` spec in `packages/api`, when Phase 4b.1 is actually implemented.
- **Commits:** not approved yet. All changes stay uncommitted until the owner says so.
- **Git identity:** not set in this repo. Commits cannot be made until it is.

## Gate (for when implemented)

- Default applies with no override.
- Override wins.
- Unknown flag fails closed.
- With flags unset, existing behavior is unchanged.

## Rollback

`git revert` of the Phase 4b.1 commit. Because `features` is optional and defaults off, reverting does not affect existing config.

## Dependencies

Phase 4b.2 to 4b.6 depend on this phase. Group A and B rows come from `docs/split/admin-only-features.md`.
