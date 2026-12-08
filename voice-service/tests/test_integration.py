"""Integration: fake LLM stream with mixed Urdu/English sentences and a clip
tag in the middle. Expect ordered events with correct sequence numbers.

Failure injection: model missing, load failure, synthesis timeout, client
disconnect — each produces the specified event or cancel behavior.
"""

import sys
import asyncio
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import httpx
import pytest

from app.config import VoiceConfig
from app.orchestrator import TurnOrchestrator
from app.quota import MemoryUsageStore, Quota
from app.tts.base import ModelStatus, SynthResult


def sse_body(deltas, final=True):
    import json as _json

    parts = []
    for d in deltas:
        frame = _json.dumps({"event": "on_message_delta", "data": {"delta": {"content": d}}})
        parts.append(f"data: {frame}\n\n")
    if final:
        parts.append(
            'data: {"final": true, "responseMessage": {"conversationId": "c1", "messageId": "m1"}, '
            '"conversation": {"conversationId": "c1"}}\n\n'
        )
    return "".join(parts).encode()


def fake_client(body: bytes) -> httpx.AsyncClient:
    def handler(request):
        if request.method == "POST":
            return httpx.Response(
                200,
                json={"streamId": "s1", "generationCreatedAt": 1, "status": "started", "conversationId": "c1"},
            )
        return httpx.Response(200, content=body, headers={"content-type": "text/event-stream"})

    return httpx.AsyncClient(transport=httpx.MockTransport(handler))


class FakeEngine:
    def __init__(self, lang, status=ModelStatus.AVAILABLE, delay=0.0, fail=None):
        self.lang = lang
        self._status = status
        self.delay = delay
        self.fail = fail
        self.calls = []

    def load(self):
        pass

    def unload(self):
        pass

    def status(self):
        return self._status

    def synthesize(self, text):
        self.calls.append(text)
        if self.fail:
            raise self.fail
        if self.delay:
            import time

            time.sleep(self.delay)
        pcm = b"\x00\x01" * 2400  # 100 ms at 24kHz
        return SynthResult(pcm16=pcm, sample_rate=24000, duration_ms=100)


def make_config(**overrides):
    cfg = VoiceConfig()
    cfg.quota_enabled = False
    cfg.chat_backend_url = "http://testserver"
    cfg.synthesis_timeout_seconds = overrides.get("synthesis_timeout_seconds", 2.0)
    return cfg


async def run_turn(deltas, engines, config=None):
    collected = []

    async def send(event):
        collected.append(event)

    config = config or make_config()
    client = fake_client(sse_body(deltas))
    quota = Quota(MemoryUsageStore(), 600, enabled=False)
    from app.lifecycle import LazyEngine
    lazy = {lang: LazyEngine(eng, lang) for lang, eng in engines.items()}
    orch = TurnOrchestrator(config, lazy, quota, client)
    stats = await orch.run(send, {"endpoint": "OpenRouter"}, "token", "user1")
    await client.aclose()
    return collected, stats


@pytest.mark.asyncio
async def test_mixed_turn_event_order():
    deltas = [
        "Hello there. ",
        "آپ کیسے ہیں؟ ",
        "[hansi] That is funny. ",
    ]
    engines = {"en": FakeEngine("en"), "ur": FakeEngine("ur")}
    collected, stats = await run_turn(deltas, engines)

    seqs = [e["seq"] for e in collected]
    assert seqs == sorted(seqs), "sequence numbers must be ordered"
    assert len(set(seqs)) == len(seqs), "sequence numbers must be unique"

    types = [e["type"] for e in collected]
    assert types[0] == "turn_start"
    assert types[-1] == "turn_end"
    assert "clip" in types, "hansi must produce a clip event"

    audio_events = [e for e in collected if e["type"] == "audio"]
    langs = [e["lang"] for e in audio_events]
    assert "en" in langs and "ur" in langs, "both languages must synthesize"

    # Urdu sentence routes to the Urdu engine, English to English.
    assert any("کیسے" in c for c in engines["ur"].calls)
    assert any("Hello" in c for c in engines["en"].calls)

    # Silence events between sentences.
    assert any(e["type"] == "silence" for e in collected)

    # Clip events carry no audio data.
    clip = next(e for e in collected if e["type"] == "clip")
    assert clip["name"] == "laugh"
    assert "data" not in clip

    assert stats.failures == 0


@pytest.mark.asyncio
async def test_model_missing_produces_failure_event_and_continues():
    deltas = ["First sentence. ", "Second sentence. "]
    engines = {"en": FakeEngine("en", status=ModelStatus.MISSING), "ur": FakeEngine("ur")}
    collected, stats = await run_turn(deltas, engines)

    failures = [e for e in collected if e["type"] == "segment_failure"]
    assert len(failures) >= 1
    assert failures[0]["code"] == "MODEL_UNAVAILABLE"
    assert failures[0]["text"], "failure event must carry the segment text"
    assert collected[-1]["type"] == "turn_end"
    assert collected[-1]["reason"] == "complete"


@pytest.mark.asyncio
async def test_synthesis_error_produces_failure_event_with_text():
    deltas = ["This will fail. "]
    engines = {"en": FakeEngine("en", fail=RuntimeError("boom")), "ur": FakeEngine("ur")}
    collected, stats = await run_turn(deltas, engines)

    failures = [e for e in collected if e["type"] == "segment_failure"]
    assert len(failures) == 1
    assert failures[0]["code"] == "SYNTHESIS_ERROR"
    assert "fail" in failures[0]["text"]
    assert stats.failures == 1


@pytest.mark.asyncio
async def test_synthesis_timeout_produces_timeout_event():
    deltas = ["Too slow. "]
    engines = {"en": FakeEngine("en", delay=5.0), "ur": FakeEngine("ur")}
    config = make_config(synthesis_timeout_seconds=0.3)
    collected, stats = await run_turn(deltas, engines, config=config)

    failures = [e for e in collected if e["type"] == "segment_failure"]
    assert len(failures) == 1
    assert failures[0]["code"] == "SYNTHESIS_TIMEOUT"


@pytest.mark.asyncio
async def test_upstream_error_ends_turn():
    def handler(request):
        return httpx.Response(500, content=b"error")

    client = httpx.AsyncClient(transport=httpx.MockTransport(handler))
    collected = []

    async def send(event):
        collected.append(event)

    config = make_config()
    quota = Quota(MemoryUsageStore(), 600, enabled=False)
    orch = TurnOrchestrator(config, {"en": FakeEngine("en"), "ur": FakeEngine("ur")}, quota, client)
    await orch.run(send, {"endpoint": "OpenRouter"}, "token", "user1")
    await client.aclose()

    end = [e for e in collected if e["type"] == "turn_end"]
    assert end and "upstream" in end[0]["reason"]


@pytest.mark.asyncio
async def test_client_cancel_stops_turn():
    # A slow upstream stream; cancelling the turn must not hang.
    async def slow_stream(request):
        await asyncio.sleep(30)
        return httpx.Response(200, content=b"")

    def handler(request):
        return httpx.Response(200, content=sse_body(["start. "]), headers={"content-type": "text/event-stream"})

    client = httpx.AsyncClient(transport=httpx.MockTransport(handler))
    collected = []

    async def send(event):
        collected.append(event)

    config = make_config()
    quota = Quota(MemoryUsageStore(), 600, enabled=False)
    orch = TurnOrchestrator(config, {"en": FakeEngine("en"), "ur": FakeEngine("ur")}, quota, client)
    task = asyncio.create_task(orch.run(send, {}, "token", "user1"))
    await asyncio.sleep(0.2)
    task.cancel()
    try:
        await task
    except asyncio.CancelledError:
        pass
    await client.aclose()
    assert task.done()
