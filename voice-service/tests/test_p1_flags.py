import asyncio
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import pytest

from app.config import PREBUFFER_MAX_MS, PREBUFFER_MIN_MS, VoiceConfig, clamp_prebuffer_ms, load_config
from app.lifecycle import LazyEngine
from app.stt.policy import build_stt_engine, stt_language
from app.tts.base import ModelStatus


def test_stt_server_is_off_by_default(monkeypatch):
    monkeypatch.delenv("STT_SERVER_ENABLED", raising=False)
    assert VoiceConfig().stt_server_enabled is False
    assert build_stt_engine(VoiceConfig()) is None


def test_stt_server_on_builds_lazy_engine_without_loading_model(monkeypatch):
    monkeypatch.setenv("STT_SERVER_ENABLED", "true")
    engine = build_stt_engine(VoiceConfig())
    assert engine is not None
    assert engine.loaded is False


@pytest.mark.parametrize("raw", ["ur", "ur-PK", "en", "", None, "fr"])
def test_every_stt_language_resolves_to_english(raw):
    assert stt_language(raw) == "en"


def test_prebuffer_default_and_clamp(monkeypatch):
    monkeypatch.delenv("PLAYBACK_PREBUFFER_MS", raising=False)
    assert load_config().playback_prebuffer_ms == 400
    monkeypatch.setenv("PLAYBACK_PREBUFFER_MS", "2500")
    assert load_config().playback_prebuffer_ms == PREBUFFER_MAX_MS == 500
    monkeypatch.setenv("PLAYBACK_PREBUFFER_MS", "10")
    assert load_config().playback_prebuffer_ms == PREBUFFER_MIN_MS == 300


@pytest.mark.parametrize("value,expected", [(0, 300), (299, 300), (300, 300), (450, 450), (500, 500), (501, 500), (2500, 500)])
def test_clamp_prebuffer_ms(value, expected):
    assert clamp_prebuffer_ms(value) == expected


class _Engine:
    def __init__(self):
        self._status = ModelStatus.AVAILABLE
        self.unloaded = False

    def load(self):
        pass

    def status(self):
        return self._status

    def unload(self):
        self.unloaded = True
        self._status = ModelStatus.MISSING


def test_warm_extension_keeps_model_loaded_past_idle_timeout():
    async def scenario():
        lazy = LazyEngine(_Engine(), "en")
        await lazy.ensure_loaded()
        lazy.touch(extend_seconds=3600)
        assert await lazy.unload_if_idle(idle_seconds=0.0) is False
        assert lazy.loaded is True

    asyncio.run(scenario())


def test_idle_unload_still_happens_without_warm_extension():
    async def scenario():
        lazy = LazyEngine(_Engine(), "en")
        await lazy.ensure_loaded()
        lazy.touch(extend_seconds=0.0)
        assert await lazy.unload_if_idle(idle_seconds=0.0) is True
        assert lazy.loaded is False

    asyncio.run(scenario())
