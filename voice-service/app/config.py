"""Service configuration. Everything is env-driven; no secrets in the repo.

Model paths, thread counts, provider selection and quota values are config
values per the owner spec. Secrets (JWT secret, Mongo URI) arrive only via
environment variables and are never logged.
"""

from __future__ import annotations

import os
from dataclasses import dataclass, field


def _int(name: str, default: int) -> int:
    raw = os.environ.get(name)
    if raw is None or raw.strip() == "":
        return default
    try:
        return int(raw)
    except ValueError:
        return default


def _float(name: str, default: float) -> float:
    raw = os.environ.get(name)
    if raw is None or raw.strip() == "":
        return default
    try:
        return float(raw)
    except ValueError:
        return default


def _bool(name: str, default: bool) -> bool:
    raw = os.environ.get(name)
    if raw is None:
        return default
    return raw.strip().lower() in ("1", "true", "yes", "on")


# Voice-style prosody: the markup style of a text span becomes a Kokoro speed. One table, here.
# Kokoro has no gain or pitch input, so whisper is expressed by speed only.
STYLE_SPEEDS: dict[str, float] = {
    "normal": 0.93,
    "whisper": 0.9,
    "excited": 1.0,
    "sad": 0.9,
    "soft": 0.95,
    "serious": 0.97,
}
SPEED_MIN = 0.85
SPEED_MAX = 1.15

# Gemini TTS: markup style -> natural-language delivery direction (speech_metadata style).
STYLE_DIRECTIONS: dict[str, str] = {
    "normal": "warm, relaxed and conversational, like a friend on a phone call",
    "whisper": "soft, quiet and intimate, speaking low",
    "excited": "bright, upbeat and happy, with real enthusiasm",
    "sad": "gentle, slow and sympathetic",
    "soft": "calm, caring and reassuring",
    "serious": "calm, clear and serious, with careful emphasis",
}


def clamp_speed(value: float) -> float:
    return max(SPEED_MIN, min(SPEED_MAX, value))


def style_speed(style: str, enabled: bool = True) -> float | None:
    """Kokoro speed for a markup style, or None to keep the engine default (no argument passed)."""
    if not enabled or style not in STYLE_SPEEDS:
        return None
    speed = clamp_speed(STYLE_SPEEDS[style])
    return None if speed == 1.0 else speed


PREBUFFER_MIN_MS = 300
PREBUFFER_MAX_MS = 500


def clamp_prebuffer_ms(value: int) -> int:
    return max(PREBUFFER_MIN_MS, min(PREBUFFER_MAX_MS, value))


@dataclass
class VoiceConfig:
    # Auth — the existing Pico backend JWT (NOT Supabase; the repo has no
    # Supabase. Deviation from the brief, documented in the report).
    jwt_secret: str = field(default_factory=lambda: os.environ.get("JWT_SECRET", ""))
    # DEV-ONLY escape hatch for LAN smoke tests where the production signing secret is
    # unavailable. Never set on staging/production; health reports it loudly.
    auth_disabled: bool = field(default_factory=lambda: _bool("VOICE_AUTH_DISABLED", False))
    lazy_models: bool = field(default_factory=lambda: _bool("LAZY_MODELS", True))
    idle_unload_seconds: float = field(default_factory=lambda: float(os.environ.get("IDLE_UNLOAD_SECONDS", "1200")))
    max_concurrent_turns: int = field(default_factory=lambda: int(os.environ.get("MAX_CONCURRENT_TURNS", "12")))
    # In the merged monolith the python process sits next to the Node backend:
    # generation never leaves the container.
    llm_base_url: str = field(default_factory=lambda: os.environ.get("LLM_BASE_URL", ""))
    jwt_issuer: str = field(default_factory=lambda: os.environ.get("JWT_ISSUER", ""))

    # Chat backend the voice service proxies the LLM stream through.
    chat_backend_url: str = field(
        default_factory=lambda: os.environ.get("CHAT_BACKEND_URL", "http://127.0.0.1:3080")
    )
    chat_agents_path: str = field(
        default_factory=lambda: os.environ.get("CHAT_AGENTS_PATH", "/api/agents/chat")
    )

    # Quota / rate limit.
    mongo_uri: str = field(default_factory=lambda: os.environ.get("VOICE_MONGO_URI", ""))
    quota_audio_seconds_per_day: int = field(
        default_factory=lambda: _int("QUOTA_AUDIO_SECONDS_PER_DAY", 600)
    )
    rate_limit_turns_per_minute: int = field(
        default_factory=lambda: _int("RATE_LIMIT_TURNS_PER_MINUTE", 10)
    )
    quota_enabled: bool = field(default_factory=lambda: _bool("QUOTA_ENABLED", True))

    # Models. English-only pipeline — Kokoro is the single TTS engine.
    english_model_path: str = field(
        default_factory=lambda: os.environ.get("ENGLISH_MODEL_PATH", "models/kokoro/kokoro-v1.0.fp16.onnx")
    )
    english_voices_path: str = field(
        default_factory=lambda: os.environ.get("ENGLISH_VOICES_PATH", "models/kokoro/voices-v1.0.bin")
    )
    english_vocab_path: str = field(
        default_factory=lambda: os.environ.get("ENGLISH_VOCAB_PATH", "models/kokoro/tokenizer.json")
    )
    english_voice: str = field(default_factory=lambda: os.environ.get("ENGLISH_VOICE", "af_heart"))
    # Speech engine: "kokoro" (local, default) or "gemini" (Gemini TTS, falls back to Kokoro on any error).
    tts_engine: str = field(default_factory=lambda: os.environ.get("TTS_ENGINE", "kokoro"))
    gemini_tts_model: str = field(default_factory=lambda: os.environ.get("GEMINI_TTS_MODEL", "gemini-3.8-flash-lite-tts"))
    gemini_tts_voice: str = field(default_factory=lambda: os.environ.get("GEMINI_TTS_VOICE", "Kore"))
    # Secret: read from the environment only, sent only in the request header, never logged.
    gemini_api_key: str = field(default_factory=lambda: os.environ.get("GEMINI_API_KEY", ""))
    gemini_timeout_seconds: float = field(default_factory=lambda: _float("GEMINI_TIMEOUT_SECONDS", 6.0))
    gemini_group_chars: int = field(default_factory=lambda: _int("GEMINI_GROUP_CHARS", 300))
    model_threads: int = field(default_factory=lambda: _int("MODEL_THREADS", 2))

    # Server-side STT (faster-whisper). Dead for the English-only device path; off by
    # default so no whisper model is ever constructed unless explicitly enabled.
    stt_server_enabled: bool = field(default_factory=lambda: _bool("STT_SERVER_ENABLED", False))
    whisper_model_size: str = field(default_factory=lambda: os.environ.get("WHISPER_MODEL_SIZE", "small"))
    whisper_cache_dir: str = field(default_factory=lambda: os.environ.get("WHISPER_CACHE_DIR", "models/whisper"))
    whisper_threads: int = field(default_factory=lambda: _int("WHISPER_THREADS", 4))
    whisper_beam: int = field(default_factory=lambda: _int("WHISPER_BEAM", 1))
    stt_max_seconds: int = field(default_factory=lambda: _int("STT_MAX_SECONDS", 60))

    # Encoding: "ogg-opus" (default, compact) or "pcm16" fallback.
    audio_encoding: str = field(default_factory=lambda: os.environ.get("AUDIO_ENCODING", "pcm16"))
    opus_bitrate: int = field(default_factory=lambda: _int("OPUS_BITRATE", 24000))

    # Pipeline behavior.
    synthesis_timeout_seconds: float = field(
        default_factory=lambda: _float("SYNTHESIS_TIMEOUT_SECONDS", 15.0)
    )
    sentence_pause_ms: int = field(default_factory=lambda: _int("SENTENCE_PAUSE_MS", 300))
    question_pause_ms: int = field(default_factory=lambda: _int("QUESTION_PAUSE_MS", 380))
    pause_tag_max_ms: int = field(default_factory=lambda: _int("PAUSE_TAG_MAX_MS", 1000))
    group_short_sentences: bool = field(default_factory=lambda: _bool("GROUP_SHORT_SENTENCES", True))
    max_turn_seconds: int = field(default_factory=lambda: _int("MAX_TURN_SECONDS", 120))

    # Playback prebuffer advertised to the phone in turn_start; clamped to 300-500 ms.
    playback_prebuffer_ms: int = field(default_factory=lambda: clamp_prebuffer_ms(_int("PLAYBACK_PREBUFFER_MS", 400)))
    # Keep models loaded this long after a warm ping or turn (on top of the idle timer).
    warm_extend_seconds: float = field(default_factory=lambda: _float("WARM_EXTEND_SECONDS", 1200.0))

    # Expression layer (content answer -> spoken English). Off until reviewed.
    expression_rewrite: bool = field(default_factory=lambda: _bool("EXPRESSION_REWRITE", False))
    expression_timeout_ms: int = field(default_factory=lambda: _int("EXPRESSION_TIMEOUT_MS", 2000))
    expression_model: str = field(default_factory=lambda: os.environ.get("EXPRESSION_MODEL", "google/gemma-3-4b-it"))
    expression_base_url: str = field(default_factory=lambda: os.environ.get("EXPRESSION_BASE_URL", "https://openrouter.ai/api/v1"))
    # Same OpenRouter key the chat backend already uses; no new secret needed.
    expression_api_key: str = field(default_factory=lambda: os.environ.get("EXPRESSION_API_KEY") or os.environ.get("OPENROUTER_KEY", ""))
    expression_prompt_path: str = field(
        default_factory=lambda: os.environ.get("EXPRESSION_PROMPT_PATH", "app/prompts/expression_rewrite.txt")
    )

    # Per-turn diagnostics (timings and counts only). Off in production.
    voice_diag_log: bool = field(default_factory=lambda: _bool("VOICE_DIAG_LOG", False))
    style_prosody: bool = field(default_factory=lambda: _bool("STYLE_PROSODY", True))
    # Task intent (confirm-then-act). Off: every turn is a chat turn, as before.
    task_intent_enabled: bool = field(default_factory=lambda: _bool("TASK_INTENT_ENABLED", False))

    port: int = field(default_factory=lambda: _int("PORT", 8080))


def load_config() -> VoiceConfig:
    return VoiceConfig()
