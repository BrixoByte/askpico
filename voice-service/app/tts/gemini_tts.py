"""Gemini TTS adapter (Gemini API interactions endpoint, unary request, WAV reply).

Remote, so it can fail or stall. FallbackTts wraps it and falls back to Kokoro for that segment.
The API key is sent only in the request header; it never reaches a log line or an exception text.
"""

from __future__ import annotations

import base64
import io
import wave

import httpx

from app.config import STYLE_DIRECTIONS
from app.tts.base import ModelStatus, SynthResult, duration_ms_of

SAMPLE_RATE = 24000
URL = "https://generativelanguage.googleapis.com/v1beta/interactions"


class GeminiTtsError(Exception):
    pass


def wav_to_pcm16(raw: bytes) -> bytes:
    with wave.open(io.BytesIO(raw), "rb") as wav:
        if wav.getnchannels() != 1 or wav.getsampwidth() != 2 or wav.getframerate() != SAMPLE_RATE:
            raise GeminiTtsError("unexpected audio format")
        return wav.readframes(wav.getnframes())


def audio_data(payload: dict) -> str:
    chunks = [
        part["data"]
        for step in payload.get("steps", [])
        if step.get("type") == "model_output"
        for part in step.get("content", [])
        if part.get("type") == "audio"
    ]
    if not chunks:
        raise GeminiTtsError("no audio in response")
    return chunks[-1]


class GeminiTtsEngine:
    lang = "en"

    def __init__(self, api_key: str, model: str, voice: str, timeout_seconds: float, client: httpx.Client | None = None) -> None:
        self._api_key = api_key
        self._model = model
        self._voice = voice
        self._client = client or httpx.Client(timeout=timeout_seconds)

    def load(self) -> None:
        pass

    def status(self) -> ModelStatus:
        return ModelStatus.AVAILABLE if self._api_key else ModelStatus.MISSING

    def synthesize(self, text: str, speed: float | None = None, style: str = "normal") -> SynthResult:
        if not self._api_key:
            raise GeminiTtsError("no api key")
        direction = STYLE_DIRECTIONS.get(style, STYLE_DIRECTIONS["normal"])
        body = {
            "model": self._model,
            "input": [{
                "type": "user_input",
                "content": [{
                    "type": "text",
                    "text": text,
                    "annotations": [{"type": "speech_metadata", "style": direction}],
                }],
            }],
            "response_format": {"type": "audio"},
            "generation_config": {"speech_config": [{"voice": self._voice}]},
        }
        response = self._client.post(URL, headers={"x-goog-api-key": self._api_key}, json=body)
        response.raise_for_status()
        pcm16 = wav_to_pcm16(base64.b64decode(audio_data(response.json())))
        return SynthResult(pcm16=pcm16, sample_rate=SAMPLE_RATE, duration_ms=duration_ms_of(pcm16, SAMPLE_RATE))
