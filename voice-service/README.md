# Pico voice TTS service

Server-side voice pipeline for Pico: LLM text in, English speech out,
streamed to the Android app. Runs in the monolith container (see Dockerfile), separate from
the chat backend. CPU only.

**Status: staging/test only. Never deploy to production.** Branch:
`test/voice-server-tts`.

## Pipeline (in order)

1. LLM streaming text deltas — the service owns the chat stream
   (server-to-server POST to the existing `/api/agents/chat`, unchanged
   request shape) so a client disconnect cancels generation immediately.
2. **Sentencer** (`app/pipeline/sentencer.py`) — emits complete sentences as
   they arrive; long sentences split at natural pauses.
3. **Markup parse** (`app/pipeline/markup.py`) — TEXT/TAG split. Fixed tag
   set: paired `whisper excited sad soft serious`; point `breath sigh laugh`;
   `[pause:N]`. Unknown or malformed tags are stripped and logged by name only.
4. **Normalize** (`app/pipeline/normalize.py`) — TEXT segments only: markdown,
   emoji, links, numbers, currency, dates, times, symbols, acronyms.
   English only. Numbers, currency, percent, common abbreviations (e.g. -> for example).
5. **Language** — English only. Urdu is removed; any `lang` in the request resolves to `en`.
6. **TTS per segment** on CPU — models load once at startup and stay warm:
   - English: **Kokoro-82M fp16** (Apache-2.0) + misaki G2P (Apache-2.0,
     espeak fallback disabled)
7. **Encode** — 16-bit PCM by default (`AUDIO_ENCODING=pcm16`, deployed). Ogg/Opus 24 kbps
   is available with `AUDIO_ENCODING=ogg-opus`.
8. **Clip events** — hansi/sans/sigh emit a naming event only; the app plays
   its local clips. No clip audio crosses the network.
9. **Cancel** — client disconnect cancels the upstream LLM stream and any
   in-flight synthesis.
10. **Per-segment failure** — `segment_failure` event with error code + the
    segment text; the turn never dies for one bad segment.

## Wire protocol (websocket `/v1/voice`)

Client connects, sends one JSON text frame:

```json
{"token": "<pico session jwt>", "payload": {"text": "...", "endpoint": "..."}}
```

`payload` is forwarded verbatim to the chat backend — the same body the app
would POST to `/api/agents/chat`.

Server streams JSON text frames, each with a monotonic `seq`:

| type | fields | meaning |
|---|---|---|
| `turn_start` | turnId, encoding, prebufferMs | turn opened (prebufferMs: phone playback prebuffer, 300-500) |
| `intent` | label (`chat`, `task`, `task_confirmed`) | additive: turn intent, never transcript text |
| `text_delta` | delta | relayed LLM text for the transcript |
| `audio` | lang, durationMs, sampleRate, encoding, data (base64 pcm16 or ogg-opus) | play me |
| `silence` | durationMs | pause this long |
| `clip` | name | play the app's local clip (breath/laugh/sigh) |
| `segment_failure` | code, text, lang | show text, keep going |
| `turn_end` | reason, usageAudioMs | turn over |
| `error` | code | fatal: auth/quota/rate-limit/bad-request |

Phone to server, during a turn (additive): `{"type":"barge_in","turnId":...,"playedMs":...}` stops the reply;
the server answers `turn_end` with reason `interrupted` and `usageAudioMs` = audio actually played.
`{"type":"stt_partial","text":...}` is accepted but not used for generation (measure first).

## Auth, quota, limits

- Auth: the existing Pico session JWT (HS256, shared `JWT_SECRET` env).
  **Deviation from the brief:** the brief said "Supabase session token", but
  the Pico backend has no Supabase anywhere (MongoDB-only decision, Passport
  JWT). The voice service verifies the same token the app already uses.
- Quota: audio seconds per user per day (`QUOTA_AUDIO_SECONDS_PER_DAY`,
  default 600), charged as produced, Mongo-backed (`VOICE_MONGO_URI`) with
  in-memory fallback for dev.
- Rate limit: `RATE_LIMIT_TURNS_PER_MINUTE` per user, in-memory sliding
  window (single-replica assumption documented).
- Logs: request id, lang, segment counts, durations, error codes.
  **Never message text.**

## Config

Everything is env-driven; no secrets in the repo. See `app/config.py` for the
full list. Relevant flags: `STT_SERVER_ENABLED` (default false; server STT is dead
for the English device path), `PLAYBACK_PREBUFFER_MS` (default 400, clamped 300-500),
`WARM_EXTEND_SECONDS` (default 1200), `EXPRESSION_REWRITE` (default false),
`EXPRESSION_TIMEOUT_MS` (default 800), `VOICE_DIAG_LOG` (default false).

## Run locally

```bash
python -m venv .venv && .venv/Scripts/pip install -r requirements.txt
.venv/Scripts/python -m spacy download en_core_web_sm
JWT_SECRET=devsecret .venv/Scripts/python -m uvicorn app.main:app --port 8080
curl localhost:8080/health
```

## Tests and measurement

- `python -m pytest tests/ -q` — 67 tests: unit (markup, normalize on TEXT
  only, language router incl. empty/punctuation-only/mixed, sentencer, quota
  math, failure event shape), integration (mixed ur/en stream with a clip
  tag, ordered seqs), failure injection (model missing, synthesis error,
  synthesis timeout, upstream error, client cancel).
- `python -m app.bench.benchmark --clips` — RTF/load/RAM per model on the
  fixed 10-sentence sets; also writes the listening-test clips.
- `LISTENING-TEST.md` — historical Urdu listening test (Urdu is removed; kept for reference only).
  Gate: mean >= 3.5 and no clip rated 1 by more than one listener.

## Known limitations / open blockers

- **espeak-ng legal review** — this pipeline never installs or invokes
  espeak-ng (GPL-3.0). If a future model needs it, deployment to any
  user-serving environment is blocked until the owner closes the review.
- **torch excluded** — misaki is installed as base + spacy + num2words only;
  the `[en]` extra's torch dependency (~2.5 GB) is unused with `trf=False`
  and verified unnecessary by synthesis without torch installed.
- English model fp16 measured RTF 0.26 on a 4-thread dev box; Railway 1-vCPU
  numbers come from the staging benchmark before any traffic decision.

## Owner decision — model unload policy (2026-12-10)

Unload is **idle-based only, never time-of-day based**. Models unload after
`IDLE_UNLOAD_SECONDS` without requests and reload on demand — this is the
intended design and must not change to a night/schedule-based policy, because
users can arrive at any hour (including night) and the models must reload for
them automatically. Do not add cron-based or clock-based unloading.
