"""English TTS — Kokoro-82M (Apache-2.0 weights) on CPU via onnxruntime.

Phonemization: misaki[en] G2P (Apache-2.0) with NO espeak fallback — espeak-ng
is GPL-3.0 and the owner's legal review is open, so this pipeline never
installs or invokes it. Out-of-dictionary words fall back to misaki's own
letter rules; quality impact is measured in the benchmark report.

kokoro-onnx the package is NOT used because it hard-depends on
espeakng-loader/phonemizer; inference here is plain onnxruntime.
"""

from __future__ import annotations

import json
import os
import threading

import numpy as np

from app.tts.base import ModelStatus, SynthResult, duration_ms_of

SAMPLE_RATE = 24000
MAX_STYLE_INDEX = 509  # voices arrays are [510, 1, 256], indexed by token count
# fp16 Kokoro garbles the first word when synthesis starts on the very first frame ("How" -> lost).
# A lead-in fixes the onset; its silence is trimmed so the reply does not start late.
LEAD_IN = "... "
LEAD_PAD_SAMPLES = SAMPLE_RATE * 60 // 1000
VOICED_THRESHOLD = 0.01


def trim_lead_in(audio: np.ndarray) -> np.ndarray:
    flat = np.ravel(audio)
    voiced = np.flatnonzero(np.abs(flat) > VOICED_THRESHOLD)
    return flat[max(0, voiced[0] - LEAD_PAD_SAMPLES):] if voiced.size else flat


class KokoroEnglishEngine:
    lang = "en"
    temporary = False

    def __init__(
        self,
        model_path: str,
        voices_path: str,
        vocab_path: str,
        voice: str = "af_heart",
        speed: float = 1.0,
        threads: int = 1,
    ) -> None:
        self._model_path = model_path
        self._voices_path = voices_path
        self._vocab_path = vocab_path
        self._voice_name = voice
        self._speed = speed
        self._threads = threads
        self._session = None
        self._voice: np.ndarray | None = None
        self._vocab: dict[str, int] = {}
        self._g2p = None
        self._status = ModelStatus.MISSING
        self._lock = threading.Lock()

    def load(self) -> None:
        try:
            if not (
                os.path.exists(self._model_path)
                and os.path.exists(self._voices_path)
                and os.path.exists(self._vocab_path)
            ):
                self._status = ModelStatus.MISSING
                return
            import onnxruntime as rt
            from misaki import en as misaki_en

            opts = rt.SessionOptions()
            opts.intra_op_num_threads = self._threads
            opts.inter_op_num_threads = 1
            self._session = rt.InferenceSession(
                self._model_path, sess_options=opts, providers=["CPUExecutionProvider"]
            )
            voices = np.load(self._voices_path)
            if self._voice_name not in voices.files:
                self._status = ModelStatus.FAILED
                return
            self._voice = voices[self._voice_name]
            with open(self._vocab_path, encoding="utf-8") as fh:
                self._vocab = json.load(fh)["model"]["vocab"]
            # trf=False: no transformer; fallback=None: never espeak.
            self._g2p = misaki_en.G2P(trf=False, british=False, fallback=None)
            self._status = ModelStatus.AVAILABLE
        except Exception:
            self._session = None
            self._status = ModelStatus.FAILED

    def status(self) -> ModelStatus:
        return self._status

    def _tokenize(self, phonemes: str) -> list[int]:
        return [self._vocab[ch] for ch in phonemes if ch in self._vocab]

    def unload(self) -> None:
        # Drop every heavy reference, not just the ONNX session: the misaki/spacy
        # G2P pipeline and the voice style tensor are the larger half of this
        # engine's RSS, and keeping them alive made idle unload cosmetic.
        self._session = None
        self._voice = None
        self._g2p = None
        self._status = ModelStatus.MISSING

    def synthesize(self, text: str, speed: float | None = None, style: str = "normal") -> SynthResult:
        if self._session is None or self._g2p is None or self._voice is None:
            raise RuntimeError("model not loaded")
        phonemes, _tokens = self._g2p(LEAD_IN + text)
        ids = self._tokenize(phonemes)
        if not ids:
            raise ValueError("no speakable phonemes")
        if len(ids) > MAX_STYLE_INDEX:
            raise ValueError("segment too long for style table")
        tokens = np.array([ids], dtype=np.int64)
        style = self._voice[len(ids)].astype(np.float32)
        speed_value = self._speed if speed is None else speed
        speed_input = np.array([speed_value], dtype=np.float32)
        with self._lock:
            audio = self._session.run(
                ["audio"],
                {"tokens": tokens, "style": style, "speed": speed_input},
            )[0]
        pcm = np.clip(trim_lead_in(audio), -1.0, 1.0)
        pcm16 = (pcm * 32767.0).astype("<i2").tobytes()
        return SynthResult(
            pcm16=pcm16,
            sample_rate=SAMPLE_RATE,
            duration_ms=duration_ms_of(pcm16, SAMPLE_RATE),
        )
