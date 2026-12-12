"""STT policy: server STT is opt-in and English-only. Kept free of web-framework imports so
it can be unit tested without FastAPI."""

from __future__ import annotations

from app.stt.whisper_stt import WhisperStt


def build_stt_engine(cfg) -> WhisperStt | None:
    """Server STT is opt-in (STT_SERVER_ENABLED). When off, no whisper object exists at all."""
    if not cfg.stt_server_enabled:
        return None
    return WhisperStt(cfg.whisper_model_size, cfg.whisper_cache_dir, cfg.whisper_threads, cfg.whisper_beam)


def stt_language(raw: object) -> str:
    """English-only product: every requested STT language resolves to English."""
    return "en"
