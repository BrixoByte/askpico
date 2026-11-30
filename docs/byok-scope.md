# BYOK scope plan (agent tools only)

Status: planning document. This file does not change code.
Replaces: `docs/byok-remove.md`.

## Decision

- **Core LLM keys are server-only.** `OPENAI_API_KEY`, `ANTHROPIC_API_KEY`, `GOOGLE_KEY`, `ASSISTANTS_API_KEY` come from `.env`. Users never enter them. Chat, model selection and title generation always use the server key. BYOK is off for every LLM endpoint.
- **Per-user keys are allowed only for agent tools.** A user can supply the key for an MCP server, an action, or a plugin tool that they attach to an agent. That key is used only inside an agent run.
- **Agents are hidden in beta.** The agent builder, the Tool Library and the agent runtime are behind one switch. Tools are only usable through agents, so they are hidden with agents.
- **Tools are split into two sources:**
  - **Published by the company:** MCP servers, actions and tools that the admin launches for all users. Server-side keys (env or admin config).
  - **Created by the user:** the user adds their own MCP server, action or tool and supplies its key. Stored per user, encrypted, and removable by the user.
- **Native tools** (Subagents, Handoffs, Run Code, Web Search, Artifacts, File Search, Ask User) are not BYOK. They use server configuration only (for example, Web Search needs a configured search provider in `.env`).

## Why

- Admin cost stays on the admin key for LLMs, and user tool cost stays on the user key.
- Core chat stays predictable for every user.
- Companies can publish tools, and users can extend the catalog without admin work.

## Enforcement rules (must be server-side)

1. A per-user tool key is read only from the agent tool execution path (`loadAuthValues` called from agent tool setup). Chat endpoints, title generation, summarization and model listing must not call `getUserPluginAuthValue`. Verify every caller before Phase 2 is marked done.
2. `process.env` value wins over a per-user value (current behavior in `api/server/services/Tools/credentials.js`). Keep this, and show the user in the UI when a server key overrides their key.
3. `userProvide` for LLM endpoints stays `false` (set via `.env`). Phase 2 must not allow a `user_provided` value to re-enable it.
4. Per-user tool keys are never returned to the client after save. The UI shows only "set" or "not set".

## Phase 0: Decisions and safety

- [ ] **D-1** Confirm the list of native tools that stay on server config only.
- [ ] **D-2** Confirm the admin workflow for publishing company tools (who can publish, and where server keys are stored).
- [ ] **D-3** Decide the storage policy for user tool keys: encryption method (existing `CREDS_KEY` / `CREDS_IV` or a separate key), retention, and what happens when a user deletes a tool.
- [ ] **D-4** Back up the beta and production databases before any data change.
- [ ] **D-5** Branch from `dev` (per `AGENTS.md`). One PR per phase.

Exit: decisions recorded in `docs/split/open-questions.md`.

## Phase 1: Core LLM env-only (partly done)

- [x] `.env`: `ANTHROPIC_API_KEY`, `GOOGLE_KEY`, `OPENAI_API_KEY`, `ASSISTANTS_API_KEY` set to empty. No `user_provided` values remain in active lines.
- [ ] **1.1** Put real server keys in `.env` for providers to be used. Do not write `user_provided`.
- [ ] **1.2** Restart the API (`run-backend.ps1`). Note: restart regenerates JWT and encryption secrets, so users must log in again.
- [ ] **1.3** Admin Configuration shows `is set on the server` (not `Users bring keys`) for each provider with a key.
- [ ] **1.4** `d4user@example.com` sees no LLM key popup and no `Set API Key` button in chat.

Exit: no LLM BYOK UI is reachable in the running environment.

## Phase 2: Enforce agent-only use of user tool keys (server)

- [ ] **2.1** List every caller of `getUserPluginAuthValue` and `loadAuthValues` (`api/server/services/PluginService`, `api/server/services/Tools/credentials.js`, `packages/api/src/agents/run.ts`).
- [ ] **2.2** Keep user-key reads only in the agent tool setup path. Remove or guard any other caller.
- [ ] **2.3** Make sure `userProvide` from LLM config cannot enable user keys for LLM endpoints (`packages/api/src/endpoints/*/initialize.ts`).
- [ ] **2.4** Tests: a chat request with a stored user tool key does not use it; an agent run with the same key does.

Exit: `npx tsc --noEmit` passes in `packages/api`; scope tests pass.

## Phase 3: Hide agents in beta (configurable)

- [ ] **3.1** Add a config field on `configSchema` (`packages/data-provider/src/config.ts`), for example `interface.agents`, default preserving today's behavior. Set it to hidden for beta through `librechat.yaml`, not by code edits.
- [ ] **3.2** Server: when disabled, agent routes return a clear response and the agent endpoint is not listed.
- [ ] **3.3** Client: hide the agent builder, the Tool Library and the agent sidebar entry when disabled. Keep translated strings.
- [ ] **3.4** Test both states.

Exit: with agents disabled, a normal user sees no agent, tool library or MCP/action entry point.

## Phase 4: Two-source tool model

### Part A: Company-published tools

- [ ] **4.1** Admin can add MCP servers, actions and plugin tools that all users see. Confirm what already exists in the Configuration and MCP sections.
- [ ] **4.2** Keys for published tools come from the server (env or admin-stored secret). Users do not enter them.
- [ ] **4.3** Published tools show as available or needs-admin-setup, never as "enter your key".

### Part B: User-created tools

- [ ] **4.4** User can create an MCP server, action or tool and add its key.
- [ ] **4.5** Key saved encrypted per user (Phase 5), used only in agent runs, never shown back.
- [ ] **4.6** User can edit or delete their own tool. Deleting removes the stored key.
- [ ] **4.7** Limits: max user tools per user, and a timeout per call. Make these configurable (new levers go on `configSchema`).

### Native tools

- [ ] **4.8** Subagents, Handoffs, Run Code, Web Search, Artifacts, File Search, Ask User: no per-user key. Server configuration only. Web Search uses the search provider set in `.env`.

Exit: the Tool Library shows the two sources clearly, and each has the correct key behavior.

## Phase 5: Key storage and data

- [ ] **5.1** Review `packages/data-schemas/src/methods/key.ts` and decide whether to keep it for tool keys only. Remove any LLM-key-only path.
- [ ] **5.2** Encrypt stored tool keys at rest (D-3).
- [ ] **5.3** Account deletion removes that user's tool keys (`packages/api/src/user/erasure.ts`).
- [ ] **5.4** Migration for existing LLM per-user key rows: dry run, backup from D-4, then delete or archive. Record counts.

Exit: no LLM key rows are written or read; tool key rows are encrypted and removed on account deletion.

## Phase 6: Client UI

- [ ] **6.1** Remove LLM key UI: the `SetKeyDialog` entries for LLM providers, and the `Set API Key` button for LLM models.
- [ ] **6.2** Keep tool key UI only for Part B (user-created tools) and for Part A where a user must connect an account.
- [ ] **6.3** Show a note on any user tool: "Used only in agents. Your key is stored encrypted and never shown again."
- [ ] **6.4** Show a note when a server key overrides a user key: "Server key is in use for this tool."
- [ ] **6.5** Localize all new strings. Check accessibility of the dialogs.

Exit: no LLM key screen is reachable; tool key screens follow the rules above.

## Phase 7: Tests and checks

- [ ] **7.1** Update specs for changed code. Do not delete a test to make it pass without a written reason in the PR.
- [ ] **7.2** `npx tsc --noEmit` in each changed workspace (`packages/api`, `packages/data-provider`, `packages/data-schemas`, `client`).
- [ ] **7.3** `npm run sort-imports -- <changed paths>`.
- [ ] **7.4** `npm run static-checks -- --against origin/dev`.
- [ ] **7.5** `npm run lighthouse` (required for startup and config changes).

## Phase 8: Manual verification (beta)

- [ ] **8.1** Admin: Configuration shows server-key status for each LLM provider.
- [ ] **8.2** `d4user@example.com`: no LLM key popup, chat works.
- [ ] **8.3** With agents hidden: no agent, Tool Library or MCP entry point for normal users.
- [ ] **8.4** With agents shown (admin test): published tools work with server keys; a user tool works with its own key only inside an agent run.
- [ ] **8.5** Deleting a user tool removes its key. Deleting an account removes its keys.
- [ ] **8.6** Evidence recorded in `docs/split/todo.html`.

## Rollback

- Phase 1: remove the `.env` values.
- Phase 3: set the agents config field back to visible.
- Phases 2, 4 to 6: revert the PR for that phase.
- Phase 5: restore from the D-4 backup if the migration causes issues.

## Risks

- Server cost from published tools: set limits per tool (Phase 4.7).
- Per-user keys in the DB are secrets: encryption and deletion are required before launch.
- Tool keys shown in screenshots during testing: rotate any real key used in a test.
- Some grep matches are generic names, not BYOK. Verify before removing.

## Open questions

- Which native tools need any setting beyond `.env`?
- Who can publish company tools, and is that an admin-only action?
- Should user tool limits be per user, per plan or global?
