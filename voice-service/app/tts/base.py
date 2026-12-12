"""TTS engine interface. Each language has one engine; models load once at
process start and stay warm. Only the two needed models are kept in memory.
"""

from __future__ import annotations

from dataclasses import dataclass
from enum import Enum
from typing import Protocol


class ModelStatus(Enum):
    AVAILABLE = "available"
    MISSING = "missing"
    FAILED = "failed"


@dataclass
class SynthResult:
    pcm16: bytes  # signed 16-bit little-endian mono PCM
    sample_rate: int
    duration_ms: int


class TtsEngine(Protocol):
    lang: str

    def load(self) -> None: ...
    def status(self) -> ModelStatus: ...
    def synthesize(self, text: str, speed: float | None = None, style: str = "normal") -> SynthResult: ...


def duration_ms_of(pcm16: bytes, sample_rate: int) -> int:
    samples = len(pcm16) // 2
    return int(samples * 1000 / sample_rate)
