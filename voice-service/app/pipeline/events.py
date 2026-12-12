"""Event shapes streamed to the Android client over the voice websocket.

Every event is a JSON object with a ``type`` field. Ordering is guaranteed by
the ``seq`` field, which increments by 1 for every event in a turn, including
non-audio events. Message text is never part of logs; text only appears in
events where the client needs it (failure fallback display).
"""

from __future__ import annotations

import base64
import itertools
from dataclasses import dataclass, field


@dataclass
class Sequencer:
    """Per-turn sequence counter."""

    _counter: itertools.count = field(default_factory=lambda: itertools.count(1))

    def next(self) -> int:
        return next(self._counter)


def turn_start(seq: int, turn_id: str, sample_rate: int, encoding: str, prebuffer_ms: int = 400) -> dict:
    return {
        "type": "turn_start",
        "seq": seq,
        "turnId": turn_id,
        "sampleRate": sample_rate,
        "encoding": encoding,
        "prebufferMs": prebuffer_ms,
    }


def text_delta(seq: int, delta: str) -> dict:
    """Relayed LLM text so the app can render the transcript in the same stream."""
    return {"type": "text_delta", "seq": seq, "delta": delta}


def audio(seq: int, lang: str, payload: bytes, duration_ms: int, sample_rate: int, encoding: str, text: str = "") -> dict:
    """``text`` is the display text of this segment (tags removed, not normalized) so the phone
    can reveal it while the audio plays. Additive field."""
    return {
        "type": "audio",
        "seq": seq,
        "lang": lang,
        "durationMs": duration_ms,
        "sampleRate": sample_rate,
        "encoding": encoding,
        "data": base64.b64encode(payload).decode("ascii"),
        "text": text,
    }


def final(seq: int, conversation_id: str, message_id: str) -> dict:
    """Sanitized upstream metadata the app needs to attach the transcript to
    the server-persisted conversation. Nothing else is relayed."""
    return {"type": "final", "seq": seq, "conversationId": conversation_id, "messageId": message_id}


def clip(seq: int, name: str) -> dict:
    """Fixed-point clip tags (hansi/laugh, sans/breath, sigh): the app plays its
    own local clip. No clip audio ever crosses the network."""
    return {"type": "clip", "seq": seq, "name": name}


def silence(seq: int, duration_ms: int) -> dict:
    return {"type": "silence", "seq": seq, "durationMs": duration_ms}


def segment_failure(seq: int, code: str, text: str, lang: str) -> dict:
    """A single segment failed to synthesize. The turn continues; the app shows
    the segment text instead of playing audio."""
    return {"type": "segment_failure", "seq": seq, "code": code, "text": text, "lang": lang}


def turn_end(seq: int, reason: str, usage_audio_ms: int) -> dict:
    return {
        "type": "turn_end",
        "seq": seq,
        "reason": reason,
        "usageAudioMs": usage_audio_ms,
    }


def error(seq: int, code: str) -> dict:
    """Turn-level terminal error (auth, quota, rate limit, upstream)."""
    return {"type": "error", "seq": seq, "code": code}


def intent(seq: int, label: str) -> dict:
    """Additive: the turn's intent label ("chat", "task", "task_confirmed"). Never transcript text."""
    return {"type": "intent", "seq": seq, "label": label}
