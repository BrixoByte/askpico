"""Encode PCM segments to the wire format.

Default: Ogg/Opus at a compact bitrate (config, default 24 kbps) — chosen
because Android decodes it natively (ExoPlayer/MediaCodec) and a 5 s segment
is ~15 KB. Fallback: signed 16-bit PCM when Opus is unavailable, clearly
reported in the turn_start encoding field.
"""

from __future__ import annotations

import io

import numpy as np
import soundfile as sf

OPUS_AVAILABLE: bool
try:
    info = sf.check_format("OGG", "PCM_16")
    # libsndfile >= 1.1 supports writing Opus into Ogg; probe cheaply.
    OPUS_AVAILABLE = "OPUS" in sf.available_subtypes("OGG")
except Exception:  # pragma: no cover - environment probe
    OPUS_AVAILABLE = False


def encode_ogg_opus(pcm16: bytes, sample_rate: int, bitrate: int = 24000) -> bytes:
    samples = np.frombuffer(pcm16, dtype=np.int16).astype(np.float32) / 32768.0
    buf = io.BytesIO()
    sf.write(buf, samples, sample_rate, format="OGG", subtype="OPUS")
    return buf.getvalue()


def encode(pcm16: bytes, sample_rate: int, encoding: str, bitrate: int = 24000) -> bytes:
    if encoding == "ogg-opus":
        if not OPUS_AVAILABLE:
            raise RuntimeError("opus encoding unavailable in this libsndfile build")
        return encode_ogg_opus(pcm16, sample_rate, bitrate)
    if encoding == "pcm16":
        return pcm16
    raise ValueError(f"unknown encoding: {encoding}")
