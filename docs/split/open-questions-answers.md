# Open Questions: Owner Answers

Answers recorded in `open-questions.md`. Question text is unchanged there.

## Answered in chat (2026-11-28)

The owner accepted the recommendation for these questions: 1-4, 6-14, 16-19, 21-24, 26-28, 30-31. Q5 is partly done: the admin panel is to be read in a second session, which is still pending. The verbatim answer text is not in the repo. Paste it into this file to replace the summary.

| # | Answer | Decided by |
| --- | --- | --- |
| 15 | `ADMIN` is the admin and plan owner role for beta. Plan management stays with `ADMIN`. A separate plan owner role is planned for V1. Evidence: `packages/data-provider/src/roles.ts` lines 27-36 (`SystemRoles`: `ADMIN`, `USER`). | Owner (chat, 2026-11-28) |
| 20 | Answered from repo evidence (CI workflows use Dockerfile.multi api-build target). | Owner (chat, 2026-11-28) |
| 25 | Email login on (`ALLOW_EMAIL_LOGIN=true`). Google off (`ALLOW_SOCIAL_LOGIN=false`). Guest login: OPEN. | Owner (chat, 2026-11-28) |
| 29 | Pending: read in a separate, read-only session outside this workspace. | Pending |

## Still needed from the owner

- Q25 guest login: enable or disable for beta (no guest flag found in `.env.example`; status UNVERIFIED).
