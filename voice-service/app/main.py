"""Pico voice TTS service — FastAPI entrypoint.

Endpoints:
  GET  /health  — liveness plus per-language model_status
  WS   /v1/voice — one voice turn per websocket connection

Logs never contain message text: request id, language, segment counts,
durations, RTF-ish timings and error codes only.
"""

from __future__ import annotations

import asyncio
import json
import logging
import sys

import httpx
from fastapi import FastAPI, WebSocket, WebSocketDisconnect
from fastapi.responses import JSONResponse

from app.auth import verify_hs256_jwt
from app.config import load_config
from app.orchestrator import TurnOrchestrator
from app.pipeline import events as ev
from app.quota import MemoryUsageStore, Quota
from app.ratelimit import RateLimiter
from app.lifecycle import LazyEngine
from app.tts.base import ModelStatus
from app.tts.kokoro_en import KokoroEnglishEngine
from app.tts.mms_ur import MmsUrduEngine

class _JsonFormatter(logging.Formatter):
    """Whole-record JSON: every ``extra`` field survives, so failure codes like
    the turn-end reason are never silently dropped by a fixed format string."""

    _STD = {
        "name", "msg", "args", "levelname", "levelno", "pathname", "filename",
        "module", "exc_info", "exc_text", "stack_info", "lineno", "funcName",
        "created", "msecs", "relativeCreated", "thread", "threadName",
        "processName", "process", "message", "asctime", "taskName",
    }

    def format(self, record: logging.LogRecord) -> str:
        out = {
            "time": self.formatTime(record),
            "level": record.levelname,
            "msg": record.getMessage(),
        }
        for key, value in record.__dict__.items():
            if key in self._STD:
                continue
            out[key] = value
        for key in ("request_id", "lang", "temporary_model"):
            out.setdefault(key, "-")
        if record.exc_info:
            out["exc"] = self.formatException(record.exc_info)
        return json.dumps(out, ensure_ascii=False, default=str)


logging.basicConfig(level=logging.INFO)
for _handler in logging.getLogger().handlers:
    _handler.setFormatter(_JsonFormatter())
for noisy in ("httpx", "httpcore", "uvicorn.access"):
    logging.getLogger(noisy).setLevel(logging.WARNING)

config = load_config()
app = FastAPI(title="pico-voice-tts", version="0.1.0")

engines = {}
quota_store = MemoryUsageStore()
quota = Quota(quota_store, config.quota_audio_seconds_per_day, enabled=config.quota_enabled)
limiter = RateLimiter(config.rate_limit_turns_per_minute)
active_turns = 0
http_client: httpx.AsyncClient | None = None


def build_engines() -> dict:
    return {
        "en": KokoroEnglishEngine(
            config.english_model_path,
            config.english_voices_path,
            config.english_vocab_path,
            voice=config.english_voice,
            threads=config.model_threads,
        ),
        "ur": MmsUrduEngine(config.urdu_model_path, config.urdu_vocab_path, threads=config.model_threads),
    }


@app.on_event("startup")
async def startup() -> None:
    global engines, http_client
    http_client = httpx.AsyncClient()
    raw = await asyncio.to_thread(build_engines)
    engines = {lang: LazyEngine(eng, lang) for lang, eng in raw.items()}
    if config.lazy_models:
        # Cost control: models load on first use and unload when idle. RAM is only
        # held while voice is actually being used (see lifecycle.py).
        asyncio.create_task(_idle_reaper())
        logging.getLogger("voice").info(
            "lazy_models_enabled",
            extra={"request_id": "startup", "lang": "-", "temporary_model": "-"},
        )
    else:
        await asyncio.gather(*(eng.ensure_loaded() for eng in engines.values()))
        statuses = {lang: eng.status().value for lang, eng in engines.items()}
        logging.getLogger("voice").info(
            "models_loaded",
            extra={"request_id": "startup", "lang": json.dumps(statuses), "temporary_model": config.urdu_model_temporary},
        )


async def _idle_reaper() -> None:
    while True:
        await asyncio.sleep(60)
        for eng in list(engines.values()):
            try:
                await eng.unload_if_idle(config.idle_unload_seconds)
            except Exception:
                logging.getLogger("voice").warning(
                    "idle_unload_failed",
                    extra={"request_id": "-", "lang": eng.lang, "temporary_model": "-"},
                )


@app.on_event("shutdown")
async def shutdown() -> None:
    if http_client is not None:
        await http_client.aclose()


@app.get("/health")
async def health() -> JSONResponse:
    return JSONResponse(
        {
            "ok": True,
            "model_status": {lang: (eng.status().value if eng.loaded else "unloaded") for lang, eng in engines.items()},
            "urdu_model_temporary": config.urdu_model_temporary,
            "encoding": config.audio_encoding,
            "auth_disabled": config.auth_disabled,
        }
    )


@app.post("/v1/voice/warm")
async def warm(request_body: dict | None = None) -> JSONResponse:
    """Predictive warm-up: the app pings this when the user presses the mic, so the
    models load in parallel with speech recognition instead of after it."""
    token = (request_body or {}).get("token", "")
    if not config.auth_disabled:
        auth = verify_hs256_jwt(token, config.jwt_secret)
        if not auth.ok:
            return JSONResponse({"ok": False, "code": auth.error}, status_code=401)
    for eng in engines.values():
        asyncio.create_task(eng.ensure_loaded())
    return JSONResponse({"ok": True})


@app.websocket("/v1/voice")
async def voice_ws(ws: WebSocket) -> None:
    await ws.accept()
    seq = ev.Sequencer()

    async def send(event: dict) -> None:
        await ws.send_text(json.dumps(event, ensure_ascii=False))

    try:
        raw = await asyncio.wait_for(ws.receive_text(), timeout=10)
    except (asyncio.TimeoutError, WebSocketDisconnect):
        await ws.close()
        return

    try:
        request = json.loads(raw)
    except json.JSONDecodeError:
        await send(ev.error(seq.next(), "BAD_REQUEST"))
        await ws.close()
        return

    token = str(request.get("token", ""))
    if config.auth_disabled:
        # Dev-only LAN testing: identity is a fixed dev user. The upstream chat backend
        # still validates the real token, so end-to-end auth is still exercised.
        class _DevAuth:
            ok = True
            user_id = "dev-local"

        auth = _DevAuth()
    else:
        auth = verify_hs256_jwt(token, config.jwt_secret)
    if not auth.ok:
        await send(ev.error(seq.next(), auth.error))
        await ws.close()
        return

    if not limiter.allow(auth.user_id):
        await send(ev.error(seq.next(), "RATE_LIMITED"))
        await ws.close()
        return

    decision = quota.check(auth.user_id)
    if not decision.allowed:
        await send(ev.error(seq.next(), "QUOTA_EXCEEDED"))
        await ws.close()
        return

    global active_turns
    if active_turns >= config.max_concurrent_turns:
        # Admission control: refuse fast instead of queueing into overload. The app
        # plays its prerecorded busy clip; chat and other users are unaffected.
        await send(ev.error(seq.next(), "BUSY"))
        await ws.close()
        return
    active_turns += 1

    payload = request.get("payload")
    if not isinstance(payload, dict):
        await send(ev.error(seq.next(), "BAD_REQUEST"))
        await ws.close()
        return

    orchestrator = TurnOrchestrator(config, engines, quota, http_client)
    turn = asyncio.create_task(orchestrator.run(send, payload, token, auth.user_id))

    disconnect = asyncio.create_task(ws.receive_text())
    done, pending = await asyncio.wait({turn, disconnect}, return_when=asyncio.FIRST_COMPLETED)
    active_turns -= 1

    if disconnect in done:
        # Client disconnected or sent a cancel: stop the LLM stream and any
        # pending synthesis immediately (spec item 9).
        turn.cancel()
        try:
            await turn
        except asyncio.CancelledError:
            pass
    else:
        disconnect.cancel()
        try:
            await disconnect
        except asyncio.CancelledError:
            pass
        try:
            await turn
        except Exception:
            logging.getLogger("voice").exception(
                "turn_crashed", extra={"request_id": "-", "lang": "-", "temporary_model": "-"}
            )
            try:
                await send(ev.error(seq.next(), "INTERNAL"))
            except Exception:
                pass

    try:
        await ws.close()
    except Exception:
        pass
