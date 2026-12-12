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

    def synthesize(self, text, speed=None, style="normal"):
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


async def run_turn(deltas, engine, payload_text="ask", cfg=None, posted=None):
    events = []

    async def send(event):
        events.append(event)

    lazy = {"en": LazyEngine(engine, "en")}
    await lazy["en"].ensure_loaded()
    client = client_for(deltas, posted)
    orch = TurnOrchestrator(cfg or config(), lazy, Quota(MemoryUsageStore(), 600, enabled=False), client)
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


def test_no_remote_expression_call_during_a_turn():
    urls = []

    def handler(request):
        urls.append(request.url.path)
        if request.method == "POST":
            return httpx.Response(200, json={"streamId": "s1", "generationCreatedAt": 1, "status": "started"})
        return httpx.Response(200, content=sse_body(["Plain answer here. "]), headers={"content-type": "text/event-stream"})

    async def scenario():
        events = []

        async def send(event):
            events.append(event)

        engine = RecordingEngine()
        lazy = {"en": LazyEngine(engine, "en")}
        await lazy["en"].ensure_loaded()
        client = httpx.AsyncClient(transport=httpx.MockTransport(handler))
        await TurnOrchestrator(config(), lazy, Quota(MemoryUsageStore(), 600, enabled=False), client).run(
            send, {"endpoint": "OpenRouter", "text": "hi"}, "token", "user1"
        )
        await client.aclose()
        return engine.calls

    assert asyncio.run(scenario()) == ["Plain answer here."]
    assert len(urls) == 2  # chat start + chat stream only


def test_pause_tag_is_capped_at_one_second():
    engine = RecordingEngine()
    events = asyncio.run(run_turn(["First part. [pause:5000] Second part. "], engine))
    silences = [e["durationMs"] for e in events if e["type"] == "silence"]
    assert silences and max(silences) == 1000


def test_pause_depends_on_sentence_ending():
    from app.pipeline.pauses import pause_after

    assert pause_after("Done.", 300, 380) == 300
    assert pause_after("Really?", 300, 380) == 380
    assert pause_after("Wow!", 300, 380) == 300


def test_short_sentences_group_but_first_sentence_goes_alone():
    engine = RecordingEngine()
    asyncio.run(run_turn(["It is big. ", "Yes it is. ", "Okay. ", "Fine. "], engine))
    assert engine.calls[0] == "It is big."
    assert all(len(c) < 200 for c in engine.calls)
    assert len(engine.calls) < 4


def test_grouping_never_exceeds_two_members_or_forty_characters():
    from app.orchestrator import take_group
    from app.sentence_queue import SentenceQueue

    q = SentenceQueue()
    for s in ["Short one.", "Short two.", "Short three.", "A much longer sentence that is definitely over forty characters."]:
        q.put(s)
    group = take_group(q.pop(), q)
    assert group == "Short one. Short two."
    assert q.peek() == "Short three."


def test_long_sentence_is_never_grouped():
    from app.orchestrator import take_group
    from app.sentence_queue import SentenceQueue

    q = SentenceQueue()
    q.put("Tiny one.")
    q.put("This second sentence is long enough that it should never be merged into a group.")
    assert take_group("Tiny start.", q) == "Tiny start. Tiny one."
    assert q.peek().startswith("This second sentence")


class StyleRecorder(RecordingEngine):
    def __init__(self):
        super().__init__()
        self.styles = []

    def synthesize(self, text, speed=None, style="normal"):
        self.styles.append(style)
        return super().synthesize(text, speed, style)


def test_markup_style_reaches_the_engine():
    engine = StyleRecorder()
    asyncio.run(run_turn(["[excited]Great news[/excited]. "], engine))
    assert engine.styles == ["excited"]
