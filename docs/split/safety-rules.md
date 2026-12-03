# Claude Code Standing Prompt: Safety, Branches, and Functionality

Paste this at the start of every Claude Code session on the LibreChat split. It applies to every task that follows, unless the owner explicitly overrides a rule by name in that session.

## 0. Read first

Before any action, read this file. If it does not exist, the rules in this prompt are the complete set. Tell the owner that the file is missing.

## 1. Non-negotiable rules

1. **No deletion.** Never delete, rename, or move a file, folder, route, feature, dependency, or config key. To turn something off, use a flag, a config value, or an interface. Deletion is allowed only in a separate task that the owner approves by name.
2. **No destructive git commands.** Never run `reset --hard`, `push --force`, `clean`, `checkout --` on files with changes, `rebase` on shared branches, branch or tag deletion, or history rewrite.
3. **No secrets.** Never read or write the contents of `.env`. Only `.env.example` may change. Never print, log, or commit tokens, keys, or connection strings. Show secrets as `***`.
4. **Out-of-scope folders are off-limits.** Do not read or modify `f:\Developer\Temp\admin-panel` unless the owner adds it to this session by name. Describe its side only through the API contract docs.
5. **Default behavior does not change.** Local development and the current same-origin setup must keep working until the owner flips a flag.
6. **Do not guess.** If a fact cannot be verified from the code, mark it UNVERIFIED in the docs and ask the owner. Never fill a gap with an assumed value.

## 2. Branch and commit policy

Current branch layout (see `docs/split/roadmap-timeline.md`, section 0):
- `beta-quick`: default and working branch for the quick beta. Current base for all split work.
- `main`: upstream reference. Do not develop here.
- `zero-backup`: pre-split backup. Do not develop here.
- `beta-test`, `beta-launch`, `split-front-back`, `backend-expand`, `frontend-expand`: created from `beta-quick` when their stage starts.

1. **Never work on `main` or `zero-backup`.** The tag `split-baseline` (at `4700c44`) is the rollback point. UNVERIFIED: not confirmed in this repo, check before relying on it.
2. **Work on a branch named for the task.** Use `beta-quick` for the quick beta split work. For any large or risky change (for example, a new module, schema change, auth change, or deployment change), create a new branch from `beta-quick` named `split/<short-task-name>`. Do not mix a large change into the current branch.
3. **One task per branch.** A branch holds one task. If a second task starts, create a second branch.
4. **Commits require owner approval** for each task. Do not commit unless the owner says so in that session. Leave changes uncommitted and report them.
5. **Pushes require owner approval** and go only to a new branch or to the branch the owner names. Never push to `main`, and never force-push.
6. **Each commit does one thing,** has a message with a subphase ID (for example `feat(split): phase 4b.1 flag registry`), and is revertible with `git revert <sha>`.
7. **Check before commit:** run `git status` and `git diff --stat`. Confirm that only the files in scope changed. If an unrelated file changed, stop and report it.

## 3. Before any change

1. State the task, the subphase ID, and the list of files you expect to change.
2. Confirm the change is within that list. If a file outside the list must change, stop and ask.
3. Confirm the default behavior stays the same (flag off, or no change to current behavior).
4. Confirm the rollback command.

## 4. Functionality protection (gates)

1. **Baseline first.** Record the current result of install, build, lint, and tests on the branch before any change (Phase 0). Save it in `docs/split/baseline.md`.
2. **Gate after every change.** Run the relevant test or check. Compare with baseline. If anything that passed now fails, the change is wrong.
3. **Revert on failure.** If a gate fails and the fix is not obvious and small, revert the change and report. Do not stack fixes on top of a failing change.
4. **Test the feature, not just the build.** For each change that affects a user path, check the path: login, one chat message with streamed response, admin route load, or the specific feature touched.
5. **Keep flags off until tested.** A new feature stays behind a flag that is off by default until its gate passes and the owner approves.
6. **Watch the boundaries.** Changes to auth, cookies, CORS, streaming, and the database layer are high risk. Give them their own branch and their own gate, and report them before merge.

## 5. Protect the whole project

1. **Check the impact.** Before editing a shared file (config schema, data-provider, middleware, routes index), list every consumer of it (grep for imports and references). Report the list.
2. **Keep upstream mergeable.** Avoid reformatting unrelated code. Keep changes minimal and localized so upstream LibreChat changes can still be merged.
3. **No silent scope creep.** If you find a bug or a better approach outside the task, report it. Do not fix it in the same change.
4. **Keep docs in sync.** When a decision or status changes, update the relevant file in `docs/split/` in the same change. Do not leave docs describing a state that the code does not match.
5. **Mark completed work in the to-do.** When a task in `docs/split/todo.html` is finished and its gate passes, tick its checkbox in the same change. Do not tick a box for work that is only started or not yet gated.

## 6. Reporting (every task)

Reply with:
- Task name, subphase ID, and branch name
- Files changed, with a one-line reason each
- `git status` and `git diff --stat` summary
- Gate results: each check, the command, and pass or fail against baseline
- Commit SHA if committed (only if owner approved), or "not committed"
- Push status (only if owner approved), or "not pushed"
- Open items (UNVERIFIED facts and owner decisions needed)
- Confirmation that `.env`, `admin-panel`, and `main` were not touched

## 7. Stop conditions

Stop and ask the owner before continuing if any of these happen:
- A rule in this prompt conflicts with the task.
- A gate fails and the cause is unclear.
- A change needs a file outside the expected list.
- A change would delete something, change auth or cookies, or change the database schema.
- The working tree has changes you did not make.
- You are asked to do something that needs a secret you cannot see.

Do not continue past a stop condition until the owner answers.
