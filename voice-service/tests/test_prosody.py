import asyncio
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import pytest

from app import config as cfg_module
from app.config import SPEED_MAX, SPEED_MIN, clamp_speed, style_speed
from app.lifecycle import LazyEngine
from app.tts.base import ModelStatus, SynthResult


@pytest.mark.parametrize(
    "style,expected",
    [("normal", 0.93), ("whisper", 0.9), ("excited", None), ("sad", 0.9), ("soft", 0.95), ("serious", 0.97)],
)
def test_each_style_maps_to_expected_speed(style, expected):
    assert style_speed(style) == expected


def test_unknown_style_uses_engine_default():
    assert style_speed("sarcastic") is None


def test_prosody_disabled_uses_engine_default():
    assert style_speed("excited", enabled=False) is None


@pytest.mark.parametrize("value,expected", [(0.5, SPEED_MIN), (0.85, 0.85), (1.0, 1.0), (1.15, 1.15), (1.5, SPEED_MAX)])
def test_speed_is_clamped_to_range(value, expected):
    assert clamp_speed(value) == expected


def test_out_of_range_table_value_is_clamped(monkeypatch):
    monkeypatch.setitem(cfg_module.STYLE_SPEEDS, "excited", 2.0)
    assert style_speed("excited") == SPEED_MAX


class SpeedEngine:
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
        self.calls.append((text, speed))
        return SynthResult(pcm16=b"\x00\x01" * 2400, sample_rate=24000, duration_ms=100)


class TextOnlyEngine(SpeedEngine):
    def synthesize(self, text, speed=None, style="normal"):
        self.calls.append((text, None))
        return SynthResult(pcm16=b"\x00\x01" * 2400, sample_rate=24000, duration_ms=100)


def test_lazy_engine_text_only_call_still_works():
    async def scenario():
        engine = TextOnlyEngine()
        lazy = LazyEngine(engine, "en")
        await lazy.ensure_loaded()
        await lazy.synthesize("Hello there.")
        return engine.calls

    assert asyncio.run(scenario()) == [("Hello there.", None)]


def test_lazy_engine_passes_speed_when_given():
    async def scenario():
        engine = SpeedEngine()
        lazy = LazyEngine(engine, "en")
        await lazy.ensure_loaded()
        await lazy.synthesize("Wow!", 1.08)
        return engine.calls

    assert asyncio.run(scenario()) == [("Wow!", 1.08)]
