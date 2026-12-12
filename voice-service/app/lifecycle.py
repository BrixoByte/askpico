"""Lazy model lifecycle: load on demand, unload after idle — cost control.

Railway bills RAM continuously, so holding ~1 GB of TTS models overnight for a
beta with occasional voice use is wasted money. Models load when a voice turn
(or warm-up ping) needs them and unload after `idle_seconds` without use.
Threading: engine load/synthesize are blocking ONNX calls, so all work happens
via asyncio.to_thread; a per-engine asyncio.Lock prevents double loads.
"""

from __future__ import annotations

import asyncio
import logging
import time

from app.tts.base import ModelStatus, TtsEngine

log = logging.getLogger("voice")


class ModelUnavailable(Exception):
    pass


class LazyEngine:
    def __init__(self, engine: TtsEngine, lang: str) -> None:
        self._engine = engine
        self.lang = lang
        self._lock = asyncio.Lock()
        self._loaded = False
        self._last_used = 0.0
        self._keep_until = 0.0

    def touch(self, extend_seconds: float = 0.0) -> None:
        """Marks use now. A warm ping or turn can also pin the model for extend_seconds."""
        now = time.monotonic()
        self._last_used = now
        self._keep_until = max(self._keep_until, now + extend_seconds)

    def status(self) -> ModelStatus:
        if not self._loaded:
            return ModelStatus.MISSING  # reported as "unloaded" via health wrapper
        return self._engine.status()

    @property
    def loaded(self) -> bool:
        return self._loaded

    @property
    def last_used(self) -> float:
        return self._last_used

    async def ensure_loaded(self) -> None:
        if self._loaded:
            return
        async with self._lock:
            if self._loaded:
                return
            started = time.monotonic()
            await asyncio.to_thread(self._engine.load)
            self._loaded = self._engine.status() == ModelStatus.AVAILABLE
            # A fresh load counts as use: otherwise _last_used stays 0.0 for a
            # warm-pinged but never-synthesized model and the reaper unloads it
            # at the first tick, since monotonic() - 0 always exceeds idle_seconds.
            self._last_used = time.monotonic()
            log.info(
                "model_lazy_load",
                extra={
                    "request_id": "-",
                    "lang": self.lang,
                    "temporary_model": "-",
                    "load_ms": int((time.monotonic() - started) * 1000),
                },
            )

    async def synthesize(self, text: str, speed: float | None = None):
        await self.ensure_loaded()
        if self._engine.status() != ModelStatus.AVAILABLE:
            raise ModelUnavailable(self.lang)
        if speed is None:
            result = await asyncio.to_thread(self._engine.synthesize, text)
        else:
            result = await asyncio.to_thread(self._engine.synthesize, text, speed)
        self._last_used = time.monotonic()
        return result

    def _idle_for(self, idle_seconds: float) -> bool:
        now = time.monotonic()
        return now - self._last_used < idle_seconds or now < self._keep_until

    async def unload_if_idle(self, idle_seconds: float) -> bool:
        if not self._loaded or self._idle_for(idle_seconds):
            return False
        async with self._lock:
            if not self._loaded or self._idle_for(idle_seconds):
                return False
            unload = getattr(self._engine, "unload", None)
            if unload is None:
                return False
            await asyncio.to_thread(unload)
            self._loaded = False
            log.info(
                "model_idle_unload",
                extra={"request_id": "-", "lang": self.lang, "temporary_model": "-"},
            )
            return True
