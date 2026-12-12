"""Turn orchestrator: LLM stream -> [expression rewrite] -> sentencer -> safety filter ->
markup -> normalize -> TTS -> encode -> events. One instance per websocket turn.

Cancellation contract: dropping the asyncio task cancels the upstream LLM stream (httpx stream
context closes) and any in-flight synthesis. Per-segment synthesis failure emits a
segment_failure event and never ends the turn. A barge_in (TurnControl) ends the turn with
turn_end reason "interrupted". Logs carry labels, counts and timings only, never text.
"""

from __future__ import annotations

import asyncio
import logging
import time
import uuid
from dataclasses import dataclass

import httpx

from app.config import VoiceConfig
from app.expression import ChunkBuffer, Completer, rewrite_chunk
from app.intent import CHAT, TASK, classify, is_affirmative
from app.lifecycle import ModelUnavailable
from app.pipeline import events as ev
from app.pipeline.markup import SegKind, parse_markup
from app.pipeline.normalize import normalize_text
from app.pipeline.pauses import pause_after
from app.pipeline.sentencer import Sentencer
from app.quota import Quota
from app.safety import screen
from app.llm_client import stream_chat
from app.tts.base import TtsEngine
from app.tts.encode import encode
from app.turn_control import TurnControl

log = logging.getLogger("voice.turn")

TASK_CONFIRM_LINE = "I can make that. Shall I start it?"
TASK_CONFIRMED_NOTE = "The user has confirmed the task. Carry it out."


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
    sentences: int = 0
    filter_blocks: int = 0
    expression_timeouts: int = 0
    first_audio_ms: float | None = None


class TurnOrchestrator:
    def __init__(
        self,
        config: VoiceConfig,
        engines: dict[str, TtsEngine],
        quota: Quota,
        http: httpx.AsyncClient,
        expression: Completer | None = None,
    ) -> None:
        self._config = config
        self._engines = engines
        self._quota = quota
        self._http = http
        self._expression = expression if config.expression_rewrite else None

    async def run(
        self,
        send,
        payload: dict,
        bearer_token: str,
        user_id: str,
        control: TurnControl | None = None,
        task_pending: bool = False,
    ) -> TurnStats:
        """``send`` is an async callable taking one event dict. Returns stats
        for the (text-free) request log line."""
        control = control or TurnControl()
        stats = TurnStats()
        turn_id = uuid.uuid4().hex[:12]
        control.turn_id = turn_id
        seq = ev.Sequencer()
        started = time.monotonic()
        request_log = {
            "request_id": turn_id,
            "user": user_id,
        }

        user_text = payload.get("text") if isinstance(payload.get("text"), str) else ""
        if not self._config.task_intent_enabled:
            label = CHAT
        elif task_pending and is_affirmative(user_text):
            label = "task_confirmed"
            payload = {**payload, "promptPrefix": f"{payload.get('promptPrefix') or ''} {TASK_CONFIRMED_NOTE}".strip()}
        else:
            label = TASK if classify(user_text) == TASK else CHAT
        log.info("intent", extra={**request_log, "intent": label})

        await send(ev.turn_start(seq.next(), turn_id, 0, self._config.audio_encoding, self._config.playback_prebuffer_ms))
        await send(ev.intent(seq.next(), label))

        sentencer = Sentencer()
        chunks = ChunkBuffer()
        pending_pause_ms = 0
        usage_ms = 0
        upstream_error = ""
        sentence_queue: asyncio.Queue = asyncio.Queue()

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

                lang = "en"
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
                        extra={"request_id": turn_id, "lang": lang},
                    )
                    await send(ev.segment_failure(seq.next(), "SYNTHESIS_TIMEOUT", text, lang))
                    continue
                except Exception:
                    stats.failures += 1
                    log.exception(
                        "synthesis_error",
                        extra={"request_id": turn_id, "lang": lang},
                    )
                    await send(ev.segment_failure(seq.next(), "SYNTHESIS_ERROR", text, lang))
                    continue

                wire = encode(result.pcm16, result.sample_rate, self._config.audio_encoding, self._config.opus_bitrate)
                stats.segments += 1
                stats.audio_ms += result.duration_ms
                usage_ms += result.duration_ms
                if stats.first_audio_ms is None:
                    stats.first_audio_ms = (time.monotonic() - started) * 1000
                await send(ev.audio(seq.next(), lang, wire, result.duration_ms, result.sample_rate, self._config.audio_encoding, segment.text.strip()))

            pending_pause_ms = pause_after(
                sentence, self._config.sentence_pause_ms, self._config.question_pause_ms
            )
            return True

        def enqueue(sentence: str) -> None:
            verdict = screen(sentence)
            if verdict.blocked:
                stats.filter_blocks += 1
                log.info("safety_block", extra={"request_id": turn_id})
            stats.sentences += 1
            sentence_queue.put_nowait(verdict.text)

        async def enqueue_rewritten(chunk: str) -> None:
            if self._expression is None:
                for sentence in _split(chunk):
                    enqueue(sentence)
                return
            result = await rewrite_chunk(chunk, self._expression, _expression_prompt(self._config), self._config.expression_timeout_ms)
            if result.status == "timeout":
                stats.expression_timeouts += 1
                log.info("expression_timeout", extra={"request_id": turn_id})
            for sentence in _split(result.text):
                enqueue(sentence)

        def _split(text: str) -> list[str]:
            splitter = Sentencer()
            out = splitter.feed(text)
            tail = splitter.flush()
            return out + tail

        async def synth_worker() -> None:
            while True:
                sentence = await sentence_queue.get()
                if sentence is None:
                    return
                await handle_sentence(sentence)

        async def produce() -> None:
            nonlocal upstream_error
            async for kind, value in stream_chat(
                self._http, self._config.chat_backend_url, payload, bearer_token, timeout=self._config.max_turn_seconds + 30
            ):
                if kind == "delta":
                    await send(ev.text_delta(seq.next(), value))
                    for sentence in sentencer.feed(value):
                        if self._expression is None:
                            enqueue(sentence)
                            continue
                        ready = chunks.add(sentence)
                        if ready is not None:
                            await enqueue_rewritten(ready)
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

        async def finish() -> None:
            await producer
            for sentence in sentencer.flush():
                if self._expression is None:
                    enqueue(sentence)
                else:
                    ready = chunks.add(sentence)
                    if ready is not None:
                        await enqueue_rewritten(ready)
            rest = chunks.flush()
            if rest is not None:
                await enqueue_rewritten(rest)
            sentence_queue.put_nowait(None)
            await worker

        if label == TASK:
            # Task intent: no LLM call. Speak one confirmation line; the phone asks again on yes.
            sentence_queue.put_nowait(TASK_CONFIRM_LINE)
            producer = asyncio.create_task(asyncio.sleep(0))
        else:
            producer = asyncio.create_task(produce())
        worker = asyncio.create_task(synth_worker())
        main = asyncio.create_task(finish())
        stop_wait = asyncio.create_task(control.interrupted.wait())
        interrupted = False
        try:
            await asyncio.wait({main, stop_wait}, return_when=asyncio.FIRST_COMPLETED)
            interrupted = not main.done()
        except asyncio.CancelledError:
            log.info("turn_cancelled", extra={**request_log, "segments": stats.segments})
            raise
        finally:
            stop_wait.cancel()
            if not main.done():
                for task in (main, producer, worker):
                    task.cancel()
                await asyncio.gather(main, producer, worker, return_exceptions=True)

        if interrupted:
            spoken_ms = usage_ms if control.played_ms is None else min(control.played_ms, usage_ms)
            self._quota.charge(user_id, spoken_ms / 1000)
            await send(ev.turn_end(seq.next(), "interrupted", spoken_ms))
            _log_turn(request_log, label, stats, "interrupted", spoken_ms)
            return stats

        main.result()
        reason = "complete" if not upstream_error else upstream_error.lower()
        self._quota.charge(user_id, usage_ms / 1000)
        await send(ev.turn_end(seq.next(), reason, usage_ms))
        _log_turn(request_log, label, stats, reason, usage_ms)
        return stats


def _log_turn(request_log: dict, label: str, stats: TurnStats, reason: str, usage_ms: int) -> None:
    log.info(
        "turn_complete",
        extra={
            **request_log,
            "intent": label,
            "sentences": stats.sentences,
            "segments": stats.segments,
            "failures": stats.failures,
            "filter_blocks": stats.filter_blocks,
            "expression_timeouts": stats.expression_timeouts,
            "audio_ms": usage_ms,
            "first_audio_ms": round(stats.first_audio_ms or 0, 1),
            "reason": reason,
        },
    )


_PROMPT_CACHE: dict[str, str] = {}


def _expression_prompt(config: VoiceConfig) -> str:
    path = config.expression_prompt_path
    if path not in _PROMPT_CACHE:
        from pathlib import Path

        root = Path(__file__).resolve().parents[1]
        candidate = Path(path) if Path(path).is_absolute() else root / path
        _PROMPT_CACHE[path] = candidate.read_text(encoding="utf-8")
    return _PROMPT_CACHE[path]
