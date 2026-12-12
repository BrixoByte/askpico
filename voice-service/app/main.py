"""Pico voice TTS service — FastAPI entrypoint.

Endpoints:
  GET  /health  — liveness plus per-language model_status
  WS   /v1/voice — one voice turn per websocket connection

Logs never contain message text: request id, language, segment counts,
durations, RTF-ish timings and error codes only.
"""

from __future__ import annotations

import asyncio
import gc
import json
import logging
import re
import sys

import httpx
from fastapi import FastAPI, WebSocket, WebSocketDisconnect
from fastapi.responses import JSONResponse

from app.auth import verify_hs256_jwt
from app.config import load_config
from app.orchestrator import TurnOrchestrator
from app.turn_control import TurnControl
from app.pipeline import events as ev
from app.quota import MemoryUsageStore, Quota
from app.ratelimit import RateLimiter
from app.lifecycle import LazyEngine
from app.tts.base import ModelStatus
from app.tts.fallback import FallbackTts
from app.tts.gemini_tts import GeminiTtsEngine
from app.tts.kokoro_en import KokoroEnglishEngine
from app.stt.policy import build_stt_engine, stt_language
from app.stt.whisper_stt import WhisperStt

# Mirrors GenerationClient.timeQuestion on the phone: the phone clock is only injected
# into the prompt when the transcript is actually a time/date question.
TIME_QUESTION = re.compile(
    r"(?i)\b(time|date|day|days|today|tomorrow|yesterday|week|weekday|month|year|clock|tarikh|din|waqt|baje|aaj|kal|hafta)\b"
    r"|وقت|تاریخ|دن|بجے|آج|کل"
)
PROMPT_ANCHOR = "Your answers are spoken aloud. "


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
        for key in ("request_id", "lang"):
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
stt_engine: WhisperStt | None = None
quota_store = MemoryUsageStore()
quota = Quota(quota_store, config.quota_audio_seconds_per_day, enabled=config.quota_enabled)
limiter = RateLimiter(config.rate_limit_turns_per_minute)
active_turns = 0
http_client: httpx.AsyncClient | None = None


def build_engines() -> dict:
    kokoro = KokoroEnglishEngine(
        config.english_model_path,
        config.english_voices_path,
        config.english_vocab_path,
        voice=config.english_voice,
        threads=config.model_threads,
    )
    if config.tts_engine != "gemini":
        return {"en": kokoro}
    gemini = GeminiTtsEngine(
        config.gemini_api_key,
        config.gemini_tts_model,
        config.gemini_tts_voice,
        config.gemini_timeout_seconds,
    )
    return {"en": FallbackTts(gemini, kokoro)}


@app.on_event("startup")
async def startup() -> None:
    global engines, http_client, stt_engine
    http_client = httpx.AsyncClient()
    stt_engine = build_stt_engine(config)
    raw = await asyncio.to_thread(build_engines)
    engines = {lang: LazyEngine(eng, lang) for lang, eng in raw.items()}
    if config.lazy_models:
        # Cost control: models load on first use and unload when idle. RAM is only
        # held while voice is actually being used (see lifecycle.py).
        asyncio.create_task(_idle_reaper())
        logging.getLogger("voice").info(
            "lazy_models_enabled",
            extra={"request_id": "startup", "lang": "-"},
        )
    else:
        await asyncio.gather(*(eng.ensure_loaded() for eng in engines.values()))
        statuses = {lang: eng.status().value for lang, eng in engines.items()}
        logging.getLogger("voice").info(
            "models_loaded",
            extra={"request_id": "startup", "lang": json.dumps(statuses)},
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
                    extra={"request_id": "-", "lang": eng.lang},
                )
        if stt_engine is not None:
            try:
                await stt_engine.unload_if_idle(config.idle_unload_seconds)
            except Exception:
                logging.getLogger("voice").warning(
                    "stt_idle_unload_failed",
                    extra={"request_id": "-", "lang": "-"},
                )
        # Break reference cycles so dropped engines actually reach refcount zero;
        # without this, cyclic garbage can keep model memory alive indefinitely.
        gc.collect()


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
            "encoding": config.audio_encoding,
            "auth_disabled": config.auth_disabled,
            "stt": {"enabled": config.stt_server_enabled, "loaded": bool(stt_engine and stt_engine.loaded), "model": config.whisper_model_size},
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
        eng.touch(config.warm_extend_seconds)
        asyncio.create_task(eng.ensure_loaded())
    return JSONResponse({"ok": True})



async def _stt_session(ws: WebSocket, send, seq: ev.Sequencer, stt_cfg: dict) -> str | None:
    """Streaming-STT phase of a voice session: binary PCM16 frames arrive while the
    user holds the mic; partial transcripts stream back; on ``stt_end`` the final
    decode runs and the transcript is returned for direct injection into the LLM
    turn (no client round-trip). Returns None when no turn should follow."""
    lang = stt_language(stt_cfg.get("lang"))
    sample_rate = 16000  # fixed contract: the app captures 16 kHz mono pcm16
    max_bytes = 2 * sample_rate * config.stt_max_seconds
    buf = bytearray()

    await send({"type": "stt_ready", "seq": seq.next()})

    stop_partials = asyncio.Event()
    decode_lock = asyncio.Lock()
    state = {"decoded_len": 0}

    async def partials() -> None:
        while not stop_partials.is_set():
            await asyncio.sleep(1.6)
            if stop_partials.is_set():
                return
            if len(buf) - state["decoded_len"] < int(32000 * 1.2):  # need >= ~1.2 s of new audio
                continue
            if decode_lock.locked():
                continue  # a slower device decode is still running; freshness beats cadence
            snapshot = bytes(buf)
            async with decode_lock:
                state["decoded_len"] = len(buf)
                try:
                    text, ms = await stt_engine.decode(snapshot, sample_rate, lang, final=False)
                except Exception:
                    logging.getLogger("voice").warning(
                        "stt_partial_failed",
                        extra={"request_id": "-", "lang": lang or "-"},
                    )
                    continue
            if text and not stop_partials.is_set():
                try:
                    await send({"type": "stt_partial", "seq": seq.next(), "text": text, "decode_ms": round(ms, 1)})
                except Exception:
                    return

    partial_task = asyncio.create_task(partials())
    ended = False
    while True:
        try:
            msg = await ws.receive()
        except WebSocketDisconnect:
            break
        except Exception:
            break
        if msg.get("type") == "websocket.disconnect":
            break
        data = msg.get("bytes")
        if data:
            if len(buf) < max_bytes:
                buf.extend(data)
                if len(buf) >= max_bytes:
                    ended = True  # length cap reached: treat as release
                    break
        elif msg.get("text"):
            try:
                frame = json.loads(msg["text"])
            except json.JSONDecodeError:
                continue
            if frame.get("type") == "stt_end":
                ended = True
                break

    stop_partials.set()
    partial_task.cancel()
    try:
        await partial_task
    except asyncio.CancelledError:
        pass

    if not ended or not buf:
        return None  # disconnected mid-hold or silence: no generation should follow

    try:
        text, ms = await stt_engine.decode(bytes(buf), sample_rate, lang, final=True)
    except Exception:
        logging.getLogger("voice").exception(
            "stt_final_failed",
            extra={"request_id": "-", "lang": lang or "-"},
        )
        await send(ev.error(seq.next(), "STT_FAILED"))
        return None

    logging.getLogger("voice").info(
        "stt_final",
        extra={
            "request_id": "-",
            "lang": lang or "-",
            "audio_ms": len(buf) // 32,
            "decode_ms": round(ms, 1),
            "chars": len(text),
        },
    )
    if not text:
        await send(ev.error(seq.next(), "NO_SPEECH"))
        return None
    await send({"type": "stt_final", "seq": seq.next(), "text": text, "decode_ms": round(ms, 1)})
    return text


async def _watch_turn(ws: WebSocket, control: TurnControl, turn: asyncio.Task) -> None:
    """Reads client frames while a turn runs. barge_in stops playback-side work with
    turn_end "interrupted"; any disconnect cancels the turn (spec item 9)."""
    while True:
        try:
            msg = await ws.receive()
        except Exception:
            break
        if msg.get("type") == "websocket.disconnect":
            break
        text = msg.get("text")
        if not text:
            continue
        try:
            frame = json.loads(text)
        except json.JSONDecodeError:
            continue
        if not isinstance(frame, dict):
            continue
        if frame.get("type") == "barge_in":
            played = frame.get("playedMs")
            control.barge_in(
                str(frame.get("turnId", "")),
                int(played) if isinstance(played, (int, float)) and not isinstance(played, bool) else None,
            )
        elif frame.get("type") == "stt_partial" and isinstance(frame.get("text"), str):
            control.partial = frame["text"][:500]
    control.disconnected = True
    turn.cancel()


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

    stt_cfg = request.get("stt")
    if isinstance(stt_cfg, dict):
        if stt_engine is None:
            await send(ev.error(seq.next(), "STT_DISABLED"))
            await ws.close()
            active_turns -= 1
            return
        transcript = await _stt_session(ws, send, seq, stt_cfg)
        if transcript is None:
            active_turns -= 1
            try:
                await ws.close()
            except Exception:
                pass
            return
        # Direct injection: the transcript becomes the user message without a
        # client round-trip. The app ships "__TRANSCRIPT__" placeholders.
        payload["text"] = transcript
        prefix = payload.get("promptPrefix")
        clock = stt_cfg.get("clock")
        if isinstance(prefix, str) and isinstance(clock, str) and clock and TIME_QUESTION.search(transcript):
            # The phone clock is injected only for time questions, decided on the real transcript.
            prefix = prefix.replace(PROMPT_ANCHOR, PROMPT_ANCHOR + clock, 1)
            payload["promptPrefix"] = prefix

    for eng in engines.values():
        eng.touch(config.warm_extend_seconds)
    control = TurnControl()
    orchestrator = TurnOrchestrator(config, engines, quota, http_client)
    turn = asyncio.create_task(orchestrator.run(send, payload, token, auth.user_id, control, task_pending=bool(request.get("pendingTask"))))
    watcher = asyncio.create_task(_watch_turn(ws, control, turn))

    try:
        await turn
    except asyncio.CancelledError:
        pass
    except Exception:
        logging.getLogger("voice").exception(
            "turn_crashed", extra={"request_id": "-", "lang": "-"}
        )
        try:
            await send(ev.error(seq.next(), "INTERNAL"))
        except Exception:
            pass
    finally:
        active_turns -= 1
        watcher.cancel()

    try:
        await ws.close()
    except Exception:
        pass
