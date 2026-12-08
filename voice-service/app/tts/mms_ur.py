"""Urdu TTS — TEMPORARY model: Meta MMS-TTS (facebook/mms-tts-urd-script_arabic)
exported to ONNX, run on CPU with onnxruntime.

License: CC-BY-NC-4.0 — NON-COMMERCIAL. Accepted for testing only, per the
owner decision: this is the temporary stand-in until the trained Pico voice
exists. It must not ship to production users; the license was verified before
this test use. Every Urdu synthesis log line carries temporary_model=true.

No espeak anywhere in this path: MMS tokenizes Arabic-script characters
directly.
"""

from __future__ import annotations

import json
import os
import threading

import numpy as np

from app.tts.base import ModelStatus, SynthResult, duration_ms_of

BLANK_ID = 0  # VITS blank token interleaved between character ids


class MmsUrduEngine:
    lang = "ur"
    temporary = True  # surfaced in health and logs while the Pico voice is absent

    def __init__(self, model_path: str, vocab_path: str, threads: int = 1) -> None:
        self._model_path = model_path
        self._vocab_path = vocab_path
        self._threads = threads
        self._session = None
        self._vocab: dict[str, int] = {}
        self._sample_rate = 16000
        self._status = ModelStatus.MISSING
        self._lock = threading.Lock()

    def load(self) -> None:
        try:
            if not (os.path.exists(self._model_path) and os.path.exists(self._vocab_path)):
                self._status = ModelStatus.MISSING
                return
            import onnxruntime as rt

            opts = rt.SessionOptions()
            opts.intra_op_num_threads = self._threads
            opts.inter_op_num_threads = 1
            self._session = rt.InferenceSession(
                self._model_path, sess_options=opts, providers=["CPUExecutionProvider"]
            )
            with open(self._vocab_path, encoding="utf-8") as fh:
                self._vocab = json.load(fh)
            self._status = ModelStatus.AVAILABLE
        except Exception:
            self._session = None
            self._status = ModelStatus.FAILED

    def status(self) -> ModelStatus:
        return self._status

    def _tokenize(self, text: str) -> list[int]:
        ids: list[int] = []
        unk = self._vocab.get("_", None)
        for ch in text:
            token = self._vocab.get(ch, unk)
            if token is None:
                continue
            ids.append(token)
            ids.append(BLANK_ID)
        if ids:
            ids.append(BLANK_ID)
        return ids

    def unload(self) -> None:
        self._session = None
        self._status = ModelStatus.MISSING

    def synthesize(self, text: str) -> SynthResult:
        if self._session is None:
            raise RuntimeError("model not loaded")
        ids = self._tokenize(text)
        if not ids:
            raise ValueError("no speakable characters")
        input_ids = np.array([ids], dtype=np.int64)
        mask = np.ones_like(input_ids)
        with self._lock:
            waveform = self._session.run(
                ["waveform"], {"input_ids": input_ids, "attention_mask": mask}
            )[0][0]
        pcm = np.clip(waveform, -1.0, 1.0)
        pcm16 = (pcm * 32767.0).astype("<i2").tobytes()
        return SynthResult(
            pcm16=pcm16,
            sample_rate=self._sample_rate,
            duration_ms=duration_ms_of(pcm16, self._sample_rate),
        )
