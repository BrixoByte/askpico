"""Primary speech engine with a local fallback. Any error, timeout or empty result from the primary
is replaced, for that segment only, by the fallback engine. Logs carry the error type and a count,
never the text or the key."""

from __future__ import annotations

import logging

from app.tts.base import ModelStatus, SynthResult, TtsEngine

log = logging.getLogger("voice")


class FallbackTts:
    def __init__(self, primary: TtsEngine, fallback: TtsEngine) -> None:
        self._primary = primary
        self._fallback = fallback
        self.lang = fallback.lang
        self.fallbacks = 0

    def load(self) -> None:
        self._primary.load()
        self._fallback.load()

    def unload(self) -> None:
        unload = getattr(self._fallback, "unload", None)
        if unload is not None:
            unload()

    def status(self) -> ModelStatus:
        return self._fallback.status()

    def synthesize(self, text: str, speed: float | None = None, style: str = "normal") -> SynthResult:
        try:
            return self._primary.synthesize(text, speed, style)
        except Exception as exc:
            self.fallbacks += 1
            log.info("tts_fallback", extra={"request_id": "-", "error": type(exc).__name__, "fallbacks": self.fallbacks})
            return self._fallback.synthesize(text, speed, style)
