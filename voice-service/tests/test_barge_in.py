import asyncio
import json
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import httpx
import pytest

from app.config import VoiceConfig
from app.lifecycle import LazyEngine
from app.orchestrator import TurnOrchestrator
from app.quota import MemoryUsageStore, Quota
from app.tts.base import ModelStatus, SynthResult
from app.turn_control import TurnControl


def delta_frame(text: str) -> bytes:
    body = json.dumps({"event": "on_message_delta", "data": {"delta": {"content": text}}})
    return f"data: {body}\n\n".encode()


class HangingStream(httpx.AsyncByteStream):
    """Sends one delta then stalls like a slow upstream. Records when it is closed."""

    def __init__(self, first: bytes) -> None:
        self._first = first
        self.closed = False

    async def __aiter__(self):
        yield self._first
        try:
            await asyncio.sleep(30)
            yield b""
        finally:
            self.closed = True

    async def aclose(self) -> None:
        self.closed = True


class SlowEngine:
    lang = "en"

    def __init__(self, delay: float) -> None:
        self.delay = delay
        self.calls = 0

    def load(self) -> None:
        pass

    def unload(self) -> None:
        pass

    def status(self) -> ModelStatus:
        return ModelStatus.AVAILABLE

    def synthesize(self, text: str, speed=None, style="normal") -> SynthResult:
        self.calls += 1
        time.sleep(self.delay)
        return SynthResult(pcm16=b"\x00\x01" * 2400, sample_rate=24000, duration_ms=100)


def make_client(stream: HangingStream) -> httpx.AsyncClient:
    def handler(request: httpx.Request) -> httpx.Response:
        if request.method == "POST":
            return httpx.Response(
                200, json={"streamId": "s1", "generationCreatedAt": 1, "status": "started", "conversationId": "c1"}
            )
        return httpx.Response(200, stream=stream, headers={"content-type": "text/event-stream"})

    return httpx.AsyncClient(transport=httpx.MockTransport(handler))


def make_config() -> VoiceConfig:
    cfg = VoiceConfig()
    cfg.chat_backend_url = "http://testserver"
    cfg.synthesis_timeout_seconds = 10.0
    return cfg


@pytest.mark.asyncio
async def test_barge_in_stops_synth_and_upstream_within_200ms():
    events = []

    async def send(event):
        events.append(event)

    stream = HangingStream(delta_frame("Hello there. "))
    client = make_client(stream)
    engine = SlowEngine(delay=3.0)
    lazy = {"en": LazyEngine(engine, "en")}
    await lazy["en"].ensure_loaded()
    quota = Quota(MemoryUsageStore(), 600, enabled=False)
    control = TurnControl()
    orch = TurnOrchestrator(make_config(), lazy, quota, client)
    run = asyncio.create_task(orch.run(send, {"endpoint": "OpenRouter"}, "token", "user1", control))

    while not any(e.get("type") == "text_delta" for e in events):
        await asyncio.sleep(0.01)
    await asyncio.sleep(0.3)
    turn_id = next(e["turnId"] for e in events if e.get("type") == "turn_start")

    started = time.monotonic()
    assert control.barge_in(turn_id, played_ms=500) is True
    await asyncio.wait_for(run, timeout=2.0)
    elapsed = time.monotonic() - started

    print(f"barge_in_elapsed_ms={elapsed * 1000:.1f}")
    assert elapsed < 0.2, f"barge-in took {elapsed:.3f}s"
    assert stream.closed is True
    assert not any(e.get("type") == "audio" for e in events)
    last = events[-1]
    assert last["type"] == "turn_end"
    assert last["reason"] == "interrupted"
    assert last["usageAudioMs"] == 0
    await client.aclose()


@pytest.mark.asyncio
async def test_interrupted_turn_reports_only_played_audio():
    events = []

    async def send(event):
        events.append(event)

    stream = HangingStream(delta_frame("Fine. "))
    client = make_client(stream)
    engine = SlowEngine(delay=0.0)
    lazy = {"en": LazyEngine(engine, "en")}
    await lazy["en"].ensure_loaded()
    quota = Quota(MemoryUsageStore(), 600, enabled=False)
    control = TurnControl()
    orch = TurnOrchestrator(make_config(), lazy, quota, client)
    run = asyncio.create_task(orch.run(send, {"endpoint": "OpenRouter"}, "token", "user1", control))

    while not any(e.get("type") == "audio" for e in events):
        await asyncio.sleep(0.01)
    turn_id = next(e["turnId"] for e in events if e.get("type") == "turn_start")
    control.barge_in(turn_id, played_ms=40)
    await asyncio.wait_for(run, timeout=2.0)

    end = events[-1]
    assert end["reason"] == "interrupted"
    assert end["usageAudioMs"] == 40
    await client.aclose()


def test_barge_in_with_wrong_turn_id_is_ignored():
    control = TurnControl(turn_id="abc")
    assert control.barge_in("zzz", played_ms=10) is False
    assert control.interrupted.is_set() is False


def test_barge_in_before_turn_starts_is_ignored():
    assert TurnControl().barge_in("", played_ms=10) is False


class _FakeWs:
    def __init__(self, messages):
        self._messages = list(messages)

    async def receive(self):
        if self._messages:
            return self._messages.pop(0)
        await asyncio.sleep(30)
        return {"type": "websocket.disconnect"}


@pytest.mark.asyncio
async def test_watch_turn_parses_barge_in_and_partials():
    from app.main import _watch_turn

    control = TurnControl(turn_id="t1")
    turn = asyncio.create_task(asyncio.sleep(30))
    ws = _FakeWs(
        [
            {"type": "websocket.receive", "text": json.dumps({"type": "stt_partial", "text": "what is"})},
            {"type": "websocket.receive", "text": json.dumps({"type": "barge_in", "turnId": "t1", "playedMs": 1234})},
            {"type": "websocket.disconnect"},
        ]
    )
    await asyncio.wait_for(_watch_turn(ws, control, turn), timeout=2.0)
    assert control.interrupted.is_set() is True
    assert control.played_ms == 1234
    assert control.partial == "what is"
    assert control.disconnected is True


@pytest.mark.asyncio
async def test_watch_turn_disconnect_cancels_turn():
    from app.main import _watch_turn

    control = TurnControl(turn_id="t1")
    turn = asyncio.create_task(asyncio.sleep(30))
    await asyncio.wait_for(_watch_turn(_FakeWs([{"type": "websocket.disconnect"}]), control, turn), timeout=2.0)
    await asyncio.sleep(0)
    assert turn.cancelled() or turn.done()
    assert control.interrupted.is_set() is False
