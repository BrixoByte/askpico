# Safety Rules

Source: the "Safety rules" section of the split prompt v2. These rules apply in full to every split step.

1. **Never delete a file, folder, route, feature, or dependency in this work.** Move it behind a flag, a config switch, or an env variable. Deletion is only allowed in a separate, later commit that the owner approves by name.
2. **Never run destructive git commands:** no `git reset --hard`, no `git push --force`, no `git clean`, no `git checkout --` on files with changes, no branch deletion, no history rewrite.
3. **Never edit `.env` files or commit secrets.** Only `.env.example` may change.
4. **Work only on a new branch** `split/backend-standalone` created from tag `split-baseline`. Create that tag only if it does not exist yet, and confirm the commit it points to.
5. **One feature or one phase at a time.** Commit after each subphase with a message that names the subphase ID. Each commit must be revertible on its own with `git revert <sha>`.
6. **Stop and report** if a test gate fails, if a change touches more than the files listed for that subphase, or if you are unsure. Do not fix forward silently.
7. **Default behavior must not change** for local development or the existing same-origin setup until the owner flips an env flag.
8. Keep changes small so upstream merges stay possible. Do not reformat unrelated files.
