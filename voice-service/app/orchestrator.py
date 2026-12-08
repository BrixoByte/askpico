"""Turn orchestrator: LLM stream -> sentencer -> markup -> normalize -> route
-> TTS -> encode -> events. One instance per websocket turn.

Cancellation contract: dropping the asyncio task cancels the upstream LLM
stream (httpx stream context closes) and any in-flight synthesis. Per-segment
synthesis failure emits a segment_failure event and never ends the turn.
"""

from __future__ import annotations

import asyncio
import logging
import time
import uuid
from dataclasses import dataclass

import httpx

from app.config import VoiceConfig
from app.llm_client import stream_chat
from app.lifecycle import ModelUnavailable
from app.pipeline import events as ev
from app.pipeline.langroute import route_language
from app.pipeline.markup import SegKind, parse_markup
from app.pipeline.normalize import normalize_text
from app.pipeline.pauses import pause_after
from app.pipeline.sentencer import Sentencer
from app.quota import Quota
from app.tts.base import ModelStatus, TtsEngine
from app.tts.encode import encode

log = logging.getLogger("voice.turn")


def _extract_final_ids(final_json: str) -> tuple[str, str]:
    import json as _json

    try:
        obj = _json.loads(final_json)
    except (ValueError, TypeError):
        return "", ""
    if not isinstance(obj, dict):
        return "", ""
    conv = obj.get("conversationId") or obj.get("conversation_id") or ""
    msg = obj.get("messageId") or obj.get("message_id") or ""
    return str(conv), str(msg)


@dataclass
class TurnStats:
    audio_ms: int = 0
    segments: int = 0
    failures: int = 0
    first_audio_ms: float | None = None


class TurnOrchestrator:
    def __init__(
        self,
        config: VoiceConfig,
        engines: dict[str, TtsEngine],
        quota: Quota,
        http: httpx.AsyncClient,
    ) -> None:
        self._config = config
        self._engines = engines
        self._quota = quota
        self._http = http

    async def run(self, send, payload: dict, bearer_token: str, user_id: str) -> TurnStats:
        """``send`` is an async callable taking one event dict. Returns stats
        for the (text-free) request log line."""
        stats = TurnStats()
        turn_id = uuid.uuid4().hex[:12]
        seq = ev.Sequencer()
        started = time.monotonic()
        request_log = {
            "request_id": turn_id,
            "user": user_id,
        }

        await send(ev.turn_start(seq.next(), turn_id, 0, self._config.audio_encoding))

        sentencer = Sentencer()
        pending_pause_ms = 0
        usage_ms = 0
        upstream_error = ""

        async def handle_sentence(sentence: str) -> bool:
            """Process one complete sentence. Returns False if the turn must end."""
            nonlocal pending_pause_ms, usage_ms

            def log_unknown(tag: str) -> None:
                log.info("unknown_tag_stripped", extra={"request_id": turn_id, "tag": tag[:32]})

            for segment in parse_markup(sentence, on_unknown=log_unknown):
                if segment.kind == SegKind.CLIP:
                    await send(ev.clip(seq.next(), segment.clip))
                    continue
                if segment.kind == SegKind.PAUSE:
                    await send(ev.silence(seq.next(), segment.pause_ms))
                    continue

                lang = route_language(segment.text)
                text = normalize_text(segment.text, lang)
                if not text:
                    continue

                if pending_pause_ms:
                    await send(ev.silence(seq.next(), pending_pause_ms))
                    pending_pause_ms = 0

                engine = self._engines.get(lang)
                if engine is None:
                    stats.failures += 1
                    await send(ev.segment_failure(seq.next(), "MODEL_UNAVAILABLE", text, lang))
                    continue

                try:
                    result = await asyncio.wait_for(
                        engine.synthesize(text),
                        timeout=self._config.synthesis_timeout_seconds,
                    )
                except ModelUnavailable:
                    stats.failures += 1
                    await send(ev.segment_failure(seq.next(), "MODEL_UNAVAILABLE", text, lang))
                    continue
                except asyncio.TimeoutError:
                    stats.failures += 1
                    log.info(
                        "synthesis_timeout",
                        extra={"request_id": turn_id, "lang": lang, "temporary_model": self._temp_flag(lang)},
                    )
                    await send(ev.segment_failure(seq.next(), "SYNTHESIS_TIMEOUT", text, lang))
                    continue
                except Exception:
                    stats.failures += 1
                    log.exception(
                        "synthesis_error",
                        extra={"request_id": turn_id, "lang": lang, "temporary_model": self._temp_flag(lang)},
                    )
                    await send(ev.segment_failure(seq.next(), "SYNTHESIS_ERROR", text, lang))
                    continue

                wire = encode(result.pcm16, result.sample_rate, self._config.audio_encoding, self._config.opus_bitrate)
                stats.segments += 1
                stats.audio_ms += result.duration_ms
                usage_ms += result.duration_ms
                if stats.first_audio_ms is None:
                    stats.first_audio_ms = (time.monotonic() - started) * 1000
                await send(ev.audio(seq.next(), lang, wire, result.duration_ms, result.sample_rate, self._config.audio_encoding))

            pending_pause_ms = pause_after(
                sentence, self._config.sentence_pause_ms, self._config.question_pause_ms
            )
            return True

        # Pipelined synthesis: sentence extraction never blocks on TTS. The LLM
        # stream is consumed at network speed while a serial worker synthesizes
        # completed sentences in order, so generation of sentence N+1 overlaps
        # synthesis/playback of sentence N instead of queuing behind it. Without
        # this, per-sentence latency was gen+synth serialized, which produced the
        # audible gap between every pair of sentences.
        sentence_queue: asyncio.Queue = asyncio.Queue()

        async def synth_worker() -> None:
            while True:
                sentence = await sentence_queue.get()
                if sentence is None:
                    return
                await handle_sentence(sentence)

        worker = asyncio.create_task(synth_worker())
        try:
            try:
                async for kind, value in stream_chat(
                    self._http, self._config.chat_backend_url, payload, bearer_token, timeout=self._config.max_turn_seconds + 30
                ):
                    if kind == "delta":
                        await send(ev.text_delta(seq.next(), value))
                        for sentence in sentencer.feed(value):
                            sentence_queue.put_nowait(sentence)
                    elif kind == "final":
                        conv_id, msg_id = _extract_final_ids(value)
                        if conv_id:
                            await send(ev.final(seq.next(), conv_id, msg_id))
                    elif kind == "error":
                        upstream_error = value
                        break
                    if time.monotonic() - started > self._config.max_turn_seconds:
                        upstream_error = "TURN_TOO_LONG"
                        break
            except asyncio.CancelledError:
                log.info("turn_cancelled", extra={**request_log, "segments": stats.segments})
                raise

            for sentence in sentencer.flush():
                sentence_queue.put_nowait(sentence)
            sentence_queue.put_nowait(None)
            await worker
        finally:
            if not worker.done():
                worker.cancel()

        self._quota.charge(user_id, usage_ms / 1000)

        reason = "complete" if not upstream_error else upstream_error.lower()
        await send(ev.turn_end(seq.next(), reason, usage_ms))

        log.info(
            "turn_complete",
            extra={
                **request_log,
                "segments": stats.segments,
                "failures": stats.failures,
                "audio_ms": stats.audio_ms,
                "first_audio_ms": round(stats.first_audio_ms or 0, 1),
                "reason": reason,
            },
        )
        return stats

    def _temp_flag(self, lang: str) -> bool:
        # Every Urdu log line carries the temporary-model flag while the
        # owner's trained Pico voice does not exist yet.
        return bool(lang == "ur" and self._config.urdu_model_temporary)
