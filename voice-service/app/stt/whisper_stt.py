"""Server-side streaming STT: faster-whisper on CPU, lazy-loaded and idle-unloaded
with the same cost-control lifecycle as the TTS models.

The phone streams raw PCM16 (16 kHz mono) during the hold; decoding happens here.
Partials run greedy (beam 1, no VAD) for speed; the final decode uses the VAD filter
and a wider beam for accuracy. The model object is only resident while voice is in
use — RAM cost control is the whole reason this module exists (see finance notes).
"""

from __future__ import annotations

import asyncio
import logging
import time

import numpy as np

log = logging.getLogger("voice.stt")


class WhisperStt:
    """One lazy faster-whisper model. decode() is thread-blocking; callers use
    asyncio.to_thread. Concurrency inside ctranslate2 is handled by its own threads."""

    def __init__(self, model_size: str, cache_dir: str, threads: int, beam_final: int) -> None:
        self._size = model_size
        self._cache = cache_dir
        self._threads = threads
        self._beam_final = beam_final
        self._model = None
        self._lock = asyncio.Lock()
        self.last_used = 0.0  # monotonic; 0 means never used — never unloaded before first load

    @property
    def loaded(self) -> bool:
        return self._model is not None

    async def ensure_loaded(self) -> None:
        async with self._lock:
            if self._model is not None:
                return
            started = time.monotonic()

            def _load():
                from faster_whisper import WhisperModel

                return WhisperModel(
                    self._size,
                    device="cpu",
                    compute_type="int8",
                    cpu_threads=self._threads,
                    download_root=self._cache or None,
                )

            self._model = await asyncio.to_thread(_load)
            log.info(
                "stt_model_loaded",
                extra={"request_id": "-", "lang": "-", "temporary_model": "-", "load_ms": int((time.monotonic() - started) * 1000)},
            )

    async def unload_if_idle(self, idle_seconds: float) -> None:
        if self._model is None or self.last_used == 0.0:
            return
        if time.monotonic() - self.last_used < idle_seconds:
            return
        async with self._lock:
            if self._model is None or time.monotonic() - self.last_used < idle_seconds:
                return
            self._model = None  # refcount drop frees the ctranslate2 weights
            log.info("stt_idle_unload", extra={"request_id": "-", "lang": "-", "temporary_model": "-"})

    async def decode(self, pcm16: bytes, sample_rate: int, lang: str | None, final: bool) -> tuple[str, float]:
        """Decode one utterance buffer. Returns (text, decode_ms). Never raises for
        missing audio; model errors propagate to the caller's failure mapping."""
        if not pcm16:
            return "", 0.0
        await self.ensure_loaded()
        audio = np.frombuffer(pcm16, dtype=np.int16).astype(np.float32) / 32768.0
        started = time.monotonic()

        def _run() -> str:
            kwargs = dict(
                language=lang if lang in ("ur", "en") else None,
                beam_size=self._beam_final if final else 1,
                vad_filter=final,  # partials decode raw; the final pass trims silence/noise
                condition_on_previous_text=False,
            )
            segments, _info = self._model.transcribe(audio, **kwargs)
            return " ".join(seg.text.strip() for seg in segments).strip()

        text = await asyncio.to_thread(_run)
        self.last_used = time.monotonic()
        return text, (time.monotonic() - started) * 1000
