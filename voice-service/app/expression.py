"""Expression layer: rewrites a content-model answer chunk into speech-ready English.

Off by default (EXPRESSION_REWRITE). The model call is injected as an async callable, so the
rules here (chunking, timeout fallback, tag limit, markdown strip, number check) do not depend
on any particular provider. Any failure returns the raw chunk unchanged."""

from __future__ import annotations

import asyncio
import re
from dataclasses import dataclass
from typing import Awaitable, Callable

MAX_SENTENCES = 2
MAX_CHARS = 300
MAX_TAGS = 2
TAG_NAMES = frozenset({"whisper", "excited", "sad", "soft", "serious", "breath", "sigh", "laugh", "pause"})

_TAG = re.compile(r"\[(/?)([A-Za-z]+)(?::\s*\d{1,5})?\]")
_MARKDOWN = re.compile(r"(\*\*|__|`|^#{1,6}\s*|^\s*[-*•]\s+|^\s*\d+[.)]\s+)", re.MULTILINE)
_NUMBER = re.compile(r"\d+(?:[.,]\d+)*")

Completer = Callable[[str], Awaitable[str]]


@dataclass(frozen=True)
class RewriteResult:
    text: str
    status: str  # ok | timeout | error | rejected


class ChunkBuffer:
    """Collects completed sentences and releases them as one rewrite unit."""

    def __init__(self, max_sentences: int = MAX_SENTENCES, max_chars: int = MAX_CHARS) -> None:
        self._max_sentences = max_sentences
        self._max_chars = max_chars
        self._parts: list[str] = []
        self._chars = 0

    def add(self, sentence: str) -> str | None:
        self._parts.append(sentence)
        self._chars += len(sentence) + 1
        if len(self._parts) >= self._max_sentences or self._chars >= self._max_chars:
            return self.flush()
        return None

    def flush(self) -> str | None:
        if not self._parts:
            return None
        chunk = " ".join(self._parts)
        self._parts = []
        self._chars = 0
        return chunk


def clean_rewrite(text: str) -> str:
    out = _MARKDOWN.sub("", text)
    out = re.sub(r"\s[-•*]\s", " ", out).replace("*", "")
    out = re.sub(r"[ \t]+", " ", out)
    return out.replace("\n", " ").strip()


def limit_tags(text: str, max_tags: int = MAX_TAGS) -> str:
    kept = 0

    def keep_or_drop(match: re.Match) -> str:
        nonlocal kept
        name = match.group(2).lower()
        if name not in TAG_NAMES:
            return ""
        if match.group(1):  # closing tags follow their opening tag
            return match.group(0)
        if kept >= max_tags:
            return ""
        kept += 1
        return match.group(0)

    return re.sub(r"\s{2,}", " ", _TAG.sub(keep_or_drop, text)).strip()


def numbers_in(text: str) -> set[str]:
    return set(_NUMBER.findall(text))


def validate(raw: str, rewritten: str) -> str | None:
    """Returns the cleaned rewrite, or None when it must be rejected (empty, or it dropped a number)."""
    cleaned = limit_tags(clean_rewrite(rewritten))
    if not cleaned:
        return None
    if numbers_in(raw) - numbers_in(cleaned):
        return None
    return cleaned


async def rewrite_chunk(raw: str, complete: Completer, prompt: str, timeout_ms: int) -> RewriteResult:
    try:
        output = await asyncio.wait_for(complete(prompt + raw), timeout=timeout_ms / 1000)
    except asyncio.TimeoutError:
        return RewriteResult(raw, "timeout")
    except Exception:
        return RewriteResult(raw, "error")
    cleaned = validate(raw, output)
    if cleaned is None:
        return RewriteResult(raw, "rejected")
    return RewriteResult(cleaned, "ok")
