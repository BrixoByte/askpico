# Pico beta onboarding

Welcome to the Pico beta. This note tells you what works, what is switched off, and how to report problems.

## Where things live

| What | Where |
| --- | --- |
| Chat app | https://go.askpico.app |
| Admin panel (admins only) | https://admin.askpico.app |
| API | https://api.askpico.app |

Sign in with the email and password you were given. Registration is closed for the beta — if you need an account, ask the team.

## What works

- Email login, logout, and sessions
- Chat with streaming responses, stop, regenerate, and edit-and-resubmit
- Multiple models through OpenRouter (the default model is free; premium models may be rate-limited)
- Image upload in chat, and images persist across restarts
- Conversation history, search, rename, archive
- Admin configuration changes are audit-logged

## What is off in beta

These features exist in the product but are deliberately disabled for the beta:

- Agents and the agent builder
- MCP servers and tools
- Web search
- Speech-to-text and text-to-speech
- Channels (Slack/Discord/etc.)
- Image generation
- Social login (Google, GitHub, etc.)
- LDAP/SAML
- Vector memory

If you try to reach one of these, you will get a 403/404 or the entry point will be hidden. That is expected, not a bug.

## Known limitations

- Registration is closed — accounts are created by the team
- Wrong-password login currently returns a 404 instead of a 401; your password is still simply wrong
- Model selector tiers (Quick/Smart/Deep) and usage quotas are not in this beta — they land after launch
- Uploads persist, but there is no separate backup copy of the upload volume yet

## How to report a bug

Send the team:

1. What you clicked or typed, step by step
2. What you expected vs what happened
3. The approximate time it happened (include your timezone)
4. A screenshot if the problem is visible
5. The browser and device you used

Please include the conversation URL if the problem is inside a chat. Never share your password or API keys when reporting.

## Service status

- `https://api.askpico.app/health` — API liveness (should say `OK`)
- `https://api.askpico.app/readyz` — API readiness
- `https://admin.askpico.app/health` — admin panel liveness
