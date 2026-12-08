"""Pause insertion between sentences — emitted as silence EVENTS, never text.

Timings are the starting profile from the voice spec; they are config-driven
and language-specific tuning is expected after listening tests.
"""

from __future__ import annotations

QUESTION_TERMINALS = frozenset("?\u061F")  # ? ؟


def pause_after(sentence: str, sentence_pause_ms: int, question_pause_ms: int) -> int:
    stripped = sentence.rstrip()
    if not stripped:
        return sentence_pause_ms
    if stripped[-1] in QUESTION_TERMINALS:
        return question_pause_ms
    return sentence_pause_ms
