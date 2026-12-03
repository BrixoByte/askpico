---
description: Deferred deploy checks from Day 2 to Day 6 (D2-01 Docker build, D2-05/D2-06/D2-08 on Railway, D3-02/D3-03/D3-06/D3-07 cross-domain, D4-04/D4-05 admin link and panel, D5-01 to D5-07 Railway and DNS, D6-06/D6-08/D6-09 production). Run before the beta-test deploy is called done.
---

Pending from `docs/split/todo.html` Day 2. These need Docker or Railway, so they cannot be done locally. Local checks already passed: D2-02, D2-03, D2-04, D2-05 (local), D2-07, D2-08 (local, no-build run).

## 1. D2-01: build the API-only image

Needs Docker installed. Run from the repo root:

```
docker build --target api-only -f Dockerfile.multi -t askpico-api-only .
```

- The build must succeed. Confirm `client/dist` is not in the image:
  `docker run --rm --entrypoint ls askpico-api-only /app/client`
  It must not list `dist`.
- The default target must still be the production image (`api-build`), which keeps `client/dist`. Check with:
  `docker build -f Dockerfile.multi -t askpico-api-prod .` (optional, slow)

## 2. D2-06: Railway uploads volume

Manual step in the Railway dashboard, not in the repo:

- Add a persistent volume to the API service, mount path `/app/uploads`.
- After deploy, upload a file through the app and confirm it survives a redeploy.

Local Compose already mounts `./uploads:/app/uploads` in `docker-compose.yml` and `deploy-compose.yml`.

## 3. D2-05: deploy secrets

Set on the Railway API service (values must be new, not the local test ones):

- `CREDS_KEY` (32 bytes hex), `CREDS_IV` (16 bytes hex), `JWT_SECRET`, `JWT_REFRESH_SECRET`.
- Generate each with:
  `node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"`
  (use 16 bytes for `CREDS_IV`)

Also set:

- `SERVE_FRONTEND=false`
- `CORS_ORIGINS=https://go.askpico.app,https://admin.askpico.app`
- `COOKIE_DOMAIN=.askpico.app`
- `MONGO_URI` for the deploy database

Do not put these values in the repo or in chat.

## 4. D2-08 against the deployed API

Replace `API_URL` with the deployed API base URL:

```
curl -s -o /dev/null -w "%{http_code}\n" API_URL/health
curl -s -o /dev/null -w "%{http_code}\n" API_URL/readyz
curl -s -o /dev/null -w "%{http_code}\n" API_URL/
```

- `/health` and `/readyz` must be 200. `/` must be 404 (frontend not served).
- Login with a real beta account (not the local test one). Expect 200 and a `token`.
- Check CORS from the frontend origin:
  `curl -s -i -H "Origin: https://go.askpico.app" API_URL/api/config | findstr /i "Access-Control"`
  It must show `Access-Control-Allow-Origin: https://go.askpico.app` and `Access-Control-Allow-Credentials: true`.
- Streamed chat needs a real provider key. Without one, skip chat and record it as not verified.

## 5. D3-02, D3-03: cross-domain auth and stream

Run the frontend at `https://go.askpico.app` and the API at `https://api.askpico.app`.

- Log in from the browser. Expect 200, and the refresh cookies must be scoped to `.askpico.app`.
- `/api/user` with the bearer token must return 200.
- Send a message in the chat and confirm it streams from `api.askpico.app` (check the Network tab for the SSE request). Use a real provider key, or record it as not verified.
- Local pass already done on `localhost:3090` to `localhost:3080`; this step is the production domain check.

## 6. D3-06: production security headers

```
curl -s -I https://go.askpico.app | findstr /i "content-security-policy"
```

- The `connect-src` must allow `https://api.askpico.app` (the default `https:` covers it).
- Confirm the app loads with no CSP errors in the browser console.

## 7. D3-07: production browser flow

On `https://go.askpico.app`: login, send, stop mid-stream, regenerate, and edit. The local run already passed; repeat it on the deployed domains.

## 8. D4-04: admin panel link (browser)

Set `ADMIN_PANEL_URL` on the API and check:

- An admin user sees the admin panel link in Settings.
- A plain user does not see it.
- The API omits `adminPanelURL` for plain users (already verified locally).

## 9. D4-05: admin panel points at the API

In the separate `admin-panel` repo, set its API base URL (`VITE_API_BASE_URL`) to `https://api.askpico.app`. Check its login and one admin page against the deployed API. This is a separate session.

## 10. D5-01 to D5-07: Railway services, DNS and volume

- D5-01: MongoDB (Atlas or Railway) exists and the API connects with `MONGO_URI`.
- D5-02, D5-03, D5-04: three Railway services exist: API (from the `api` target of `Dockerfile.multi`), frontend static build, and admin panel. Each has its own secrets set in Railway, none copied from a `.env` file.
- D5-06: Cloudflare DNS for `api.askpico.app`, `go.askpico.app` and `admin.askpico.app`, with the proxy rules. Confirm each resolves over HTTPS.
- D5-07: the upload volume (see section 2) is attached to the API service and writable. Upload a file, redeploy, and confirm it is still there.

## 11. D6-06, D6-08, D6-09: production checks

- D6-06: CORS, cookies or token, and SSE on the production domains. Repeat the section 5 checks in one pass.
- D6-08: on production, `curl -s -i https://api.askpico.app/api/config` shows no secrets. Beta OFF routes return 404 or disabled. CORS and CSP headers match the expected origins.
- D6-09: about 10 concurrent chats on one replica against `api.askpico.app`. Record error counts and latency. Use a real provider key, or record it as not verified.

## 12. Still blocked, not for this workflow

- D4-01: default-OFF gating for agents, MCP and STT/TTS. Waiting on the owner's decision to change the default.
- D4-06 and D6-05: quota display and quota tier caps. Waiting on owner decision O-05.
- D3-04: model selector tiers. Waiting on owner decision O-05.
- Local-only items (D6-01 session expiry, D6-03, D6-04, D6-08 local pass) are not in this workflow. Run them locally before the deploy.

## 13. Update the checklist

After each item passes, check its box in `docs/split/todo.html` and add the evidence to the note: D2-01, D2-05, D2-06, D2-08, D3-02, D3-03, D3-06, D3-07, D4-04, D4-05, D5-01, D5-02, D5-03, D5-04, D5-06, D5-07, D6-06, D6-08, D6-09. Leave a box unchecked if its check did not run.

## Do not

- Commit or push without approval.
- Change the production `api-build` stage.
