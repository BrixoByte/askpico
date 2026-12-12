import asyncio
import json
import logging
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import httpx
import pytest

from app.config import VoiceConfig
from app.lifecycle import LazyEngine
from app.orchestrator import TASK_CONFIRM_LINE, TurnOrchestrator
from app.quota import MemoryUsageStore, Quota
from app.safety import SAFE_LINE
from app.tts.base import ModelStatus, SynthResult


class RecordingEngine:
    lang = "en"

    def __init__(self):
        self.calls = []

    def load(self):
        pass

    def unload(self):
        pass

    def status(self):
        return ModelStatus.AVAILABLE

    def synthesize(self, text):
        self.calls.append(text)
        return SynthResult(pcm16=b"\x00\x01" * 2400, sample_rate=24000, duration_ms=100)


def sse_body(deltas):
    parts = []
    for d in deltas:
        frame = json.dumps({"event": "on_message_delta", "data": {"delta": {"content": d}}})
        parts.append(f"data: {frame}\n\n")
    parts.append('data: {"final": true, "responseMessage": {"conversationId": "c1", "messageId": "m1"}}\n\n')
    return "".join(parts).encode()


def client_for(deltas=None, posted=None):
    def handler(request):
        if request.method == "POST":
            if posted is not None:
                posted.append(request)
            return httpx.Response(200, json={"streamId": "s1", "generationCreatedAt": 1, "status": "started"})
        return httpx.Response(200, content=sse_body(deltas or []), headers={"content-type": "text/event-stream"})

    return httpx.AsyncClient(transport=httpx.MockTransport(handler))


def config(**overrides):
    cfg = VoiceConfig()
    cfg.chat_backend_url = "http://testserver"
    cfg.synthesis_timeout_seconds = 5.0
    for key, value in overrides.items():
        setattr(cfg, key, value)
    return cfg


async def run_turn(deltas, engine, payload_text="ask", cfg=None, expression=None, posted=None):
    events = []

    async def send(event):
        events.append(event)

    lazy = {"en": LazyEngine(engine, "en")}
    await lazy["en"].ensure_loaded()
    client = client_for(deltas, posted)
    orch = TurnOrchestrator(cfg or config(), lazy, Quota(MemoryUsageStore(), 600, enabled=False), client, expression)
    await orch.run(send, {"endpoint": "OpenRouter", "text": payload_text}, "token", "user1")
    await client.aclose()
    return events


def test_blocked_sentence_never_reaches_synthesis(caplog):
    caplog.set_level(logging.INFO, logger="voice.turn")
    engine = RecordingEngine()
    events = asyncio.run(run_turn(["Hello there. ", "That is explicit sex content. ", "Goodbye now."], engine))
    assert SAFE_LINE in engine.calls
    assert not any("explicit sex" in call for call in engine.calls)
    assert any(e["type"] == "turn_end" for e in events)
    assert any(r.getMessage() == "turn_complete" and r.__dict__.get("filter_blocks") == 1 for r in caplog.records)


def test_clean_sentence_passes_unchanged():
    engine = RecordingEngine()
    asyncio.run(run_turn(["The capital is Islamabad. "], engine))
    assert engine.calls == ["The capital is Islamabad."]


def test_task_intent_speaks_confirmation_without_calling_llm():
    engine = RecordingEngine()
    posted = []
    cfg = config(task_intent_enabled=True)
    events = asyncio.run(run_turn([], engine, payload_text="create a pdf of my notes", cfg=cfg, posted=posted))
    assert posted == []
    assert engine.calls == [TASK_CONFIRM_LINE]
    intent = next(e for e in events if e["type"] == "intent")
    assert intent["label"] == "task"
    assert events[-1]["type"] == "turn_end" and events[-1]["reason"] == "complete"


def test_expression_rewrite_removes_markdown_before_synthesis():
    async def model(prompt):
        return "**Sure.** - Islamabad is the capital."

    engine = RecordingEngine()
    cfg = config(expression_rewrite=True)
    asyncio.run(run_turn(["Sure. Islamabad is the capital. "], engine, cfg=cfg, expression=model))
    assert engine.calls
    assert all("*" not in c and "- " not in c for c in engine.calls)
    assert any("Islamabad" in c for c in engine.calls)


def test_expression_timeout_passes_raw_chunk_through(caplog):
    caplog.set_level(logging.INFO, logger="voice.turn")

    async def slow(prompt):
        await asyncio.sleep(2.0)
        return "late"

    engine = RecordingEngine()
    cfg = config(expression_rewrite=True, expression_timeout_ms=50)
    asyncio.run(run_turn(["The capital is Islamabad. ", "It is in the north. "], engine, cfg=cfg, expression=slow))
    assert "The capital is Islamabad." in engine.calls
    assert any(r.getMessage() == "expression_timeout" for r in caplog.records)


def test_expression_flag_off_ignores_completer():
    async def must_not_run(prompt):
        raise AssertionError("expression model called while EXPRESSION_REWRITE is off")

    engine = RecordingEngine()
    asyncio.run(run_turn(["Plain answer here. "], engine, cfg=config(expression_rewrite=False), expression=must_not_run))
    assert engine.calls == ["Plain answer here."]


def test_logs_never_contain_transcript_or_answer_text(caplog):
    caplog.set_level(logging.INFO)
    secret_answer = "Islamabad is the capital of Pakistan"
    secret_question = "tell me my secret plan"
    engine = RecordingEngine()
    asyncio.run(run_turn([f"{secret_answer}. "], engine, payload_text=secret_question))
    for record in caplog.records:
        blob = record.getMessage() + " " + " ".join(str(v) for v in record.__dict__.values())
        assert secret_answer not in blob
        assert secret_question not in blob


def test_task_intent_off_keeps_every_turn_a_chat_turn():
    engine = RecordingEngine()
    posted = []
    events = asyncio.run(run_turn(["Here it is. "], engine, payload_text="create a pdf of my notes", posted=posted))
    assert len(posted) == 1
    assert next(e for e in events if e["type"] == "intent")["label"] == "chat"


def test_audio_event_carries_display_text_of_its_segment():
    events = []

    async def send(event):
        events.append(event)

    engine = RecordingEngine()
    lazy = {"en": LazyEngine(engine, "en")}
    asyncio.run(_run_with_send(send, lazy))
    audio = [e for e in events if e["type"] == "audio"]
    assert [a["text"] for a in audio] == ["Hello there.", "How are you?"]
    assert all("[" not in a["text"] for a in audio)


async def _run_with_send(send, lazy):
    await lazy["en"].ensure_loaded()
    client = client_for(["Hello there. ", "[excited]How are you?[/excited] "])
    orch = TurnOrchestrator(config(), lazy, Quota(MemoryUsageStore(), 600, enabled=False), client)
    await orch.run(send, {"endpoint": "OpenRouter", "text": "hi"}, "token", "user1")
    await client.aclose()
