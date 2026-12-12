import base64
import io
import json
import logging
import sys
import wave
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import httpx
import pytest

from app.config import STYLE_DIRECTIONS, VoiceConfig
from app.orchestrator import take_group
from app.sentence_queue import SentenceQueue
from app.tts.base import ModelStatus, SynthResult
from app.tts.fallback import FallbackTts
from app.tts.gemini_tts import URL, GeminiTtsEngine, GeminiTtsError, wav_to_pcm16


def make_wav(pcm: bytes, rate: int = 24000, channels: int = 1, width: int = 2) -> bytes:
    buf = io.BytesIO()
    with wave.open(buf, "wb") as w:
        w.setnchannels(channels)
        w.setsampwidth(width)
        w.setframerate(rate)
        w.writeframes(pcm)
    return buf.getvalue()


def reply(pcm: bytes, rate: int = 24000) -> dict:
    audio = base64.b64encode(make_wav(pcm, rate)).decode()
    return {"steps": [{"type": "user_input"}, {"type": "model_output", "content": [{"type": "audio", "data": audio}]}]}


def engine_with(handler, key: str = "test-key") -> GeminiTtsEngine:
    client = httpx.Client(transport=httpx.MockTransport(handler))
    return GeminiTtsEngine(key, "gemini-3.8-flash-lite-tts", "Kore", 6.0, client=client)


def test_returns_pcm_at_24k_with_duration():
    pcm = b"\x01\x00" * 2400
    engine = engine_with(lambda request: httpx.Response(200, json=reply(pcm)))
    result = engine.synthesize("Hello there.", None, "excited")
    assert result.pcm16 == pcm
    assert result.sample_rate == 24000
    assert result.duration_ms == 100


def test_request_carries_model_voice_style_and_header_key():
    seen = {}

    def handler(request: httpx.Request) -> httpx.Response:
        seen["url"] = str(request.url)
        seen["key"] = request.headers.get("x-goog-api-key")
        seen["body"] = json.loads(request.content)
        return httpx.Response(200, json=reply(b"\x00\x00" * 240))

    engine_with(handler).synthesize("Great news!", None, "excited")
    body = seen["body"]
    assert seen["url"] == URL
    assert seen["key"] == "test-key"
    assert body["model"] == "gemini-3.8-flash-lite-tts"
    assert body["generation_config"]["speech_config"][0]["voice"] == "Kore"
    annotation = body["input"][0]["content"][0]["annotations"][0]
    assert annotation == {"type": "speech_metadata", "style": STYLE_DIRECTIONS["excited"]}


def test_unknown_style_uses_normal_direction():
    seen = {}

    def handler(request: httpx.Request) -> httpx.Response:
        seen["body"] = json.loads(request.content)
        return httpx.Response(200, json=reply(b"\x00\x00" * 240))

    engine_with(handler).synthesize("Hi.", None, "sarcastic")
    annotation = seen["body"]["input"][0]["content"][0]["annotations"][0]
    assert annotation["style"] == STYLE_DIRECTIONS["normal"]


def test_missing_key_fails_without_network():
    def handler(request: httpx.Request) -> httpx.Response:
        raise AssertionError("network must not be used without a key")

    engine = engine_with(handler, key="")
    assert engine.status() == ModelStatus.MISSING
    with pytest.raises(GeminiTtsError):
        engine.synthesize("Hi.")


def test_status_available_with_key():
    assert engine_with(lambda r: httpx.Response(200, json={})).status() == ModelStatus.AVAILABLE


def test_http_error_raises():
    engine = engine_with(lambda r: httpx.Response(500, json={"error": "down"}))
    with pytest.raises(httpx.HTTPStatusError):
        engine.synthesize("Hi.")


def test_response_without_audio_raises():
    engine = engine_with(lambda r: httpx.Response(200, json={"steps": [{"type": "model_output", "content": []}]}))
    with pytest.raises(GeminiTtsError):
        engine.synthesize("Hi.")


def test_wrong_sample_rate_is_rejected():
    engine = engine_with(lambda r: httpx.Response(200, json=reply(b"\x00\x00" * 160, rate=16000)))
    with pytest.raises(GeminiTtsError):
        engine.synthesize("Hi.")


def test_stereo_is_rejected():
    with pytest.raises(GeminiTtsError):
        wav_to_pcm16(make_wav(b"\x00\x00" * 480, channels=2))


class Broken:
    lang = "en"

    def load(self):
        pass

    def status(self):
        return ModelStatus.AVAILABLE

    def synthesize(self, text, speed=None, style="normal"):
        raise httpx.ReadTimeout("slow")


class Local:
    lang = "en"

    def __init__(self):
        self.calls = []

    def load(self):
        pass

    def status(self):
        return ModelStatus.AVAILABLE

    def synthesize(self, text, speed=None, style="normal"):
        self.calls.append(text)
        return SynthResult(pcm16=b"\x00\x00" * 240, sample_rate=24000, duration_ms=10)


def test_primary_error_falls_back_and_counts():
    local = Local()
    tts = FallbackTts(Broken(), local)
    result = tts.synthesize("Hello there.", None, "normal")
    assert local.calls == ["Hello there."]
    assert result.duration_ms == 10
    assert tts.fallbacks == 1


def test_primary_success_skips_fallback():
    class Good(Local):
        def synthesize(self, text, speed=None, style="normal"):
            return SynthResult(pcm16=b"\x01\x00" * 240, sample_rate=24000, duration_ms=10)

    local = Local()
    tts = FallbackTts(Good(), local)
    tts.synthesize("Hello there.")
    assert local.calls == []
    assert tts.fallbacks == 0


def test_timeout_falls_back():
    local = Local()
    tts = FallbackTts(Broken(), local)
    tts.synthesize("Slow one.")
    assert local.calls == ["Slow one."]


def test_status_follows_the_local_engine():
    assert FallbackTts(Broken(), Local()).status() == ModelStatus.AVAILABLE


def test_api_key_never_appears_in_logs(caplog):
    caplog.set_level(logging.DEBUG)
    key = "sekrit-key-123"

    def handler(request: httpx.Request) -> httpx.Response:
        raise httpx.ConnectError("network down")

    tts = FallbackTts(engine_with(handler, key=key), Local())
    tts.synthesize("Hello there.", None, "excited")
    assert "tts_fallback" in caplog.text
    assert key not in caplog.text


def test_default_engine_is_kokoro(monkeypatch):
    monkeypatch.delenv("TTS_ENGINE", raising=False)
    assert VoiceConfig().tts_engine == "kokoro"


def test_gemini_engine_is_selected_by_env(monkeypatch):
    monkeypatch.setenv("TTS_ENGINE", "gemini")
    assert VoiceConfig().tts_engine == "gemini"


def test_gemini_grouping_takes_up_to_three_sentences_within_cap():
    q = SentenceQueue()
    for s in ["One short line.", "Two short line.", "Three short line.", "Four short line."]:
        q.put(s)
    assert take_group(q.pop(), q, 3, 300) == "One short line. Two short line. Three short line."
    assert q.peek() == "Four short line."


def test_gemini_grouping_stops_at_character_cap():
    q = SentenceQueue()
    q.put("A" * 34 + ".")
    q.put("B" * 34 + ".")
    assert take_group("Start.", q, 3, 40) == "Start."
    assert q.peek().startswith("A")
