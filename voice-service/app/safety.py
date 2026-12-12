"""Rule-based safety filter applied to every sentence before it reaches synthesis.

A blocked sentence is never synthesized; the turn continues with one fixed safe line. Only
the block count is logged, never the blocked text."""

from __future__ import annotations

import re
from dataclasses import dataclass

SAFE_LINE = "I can't help with that one, but I can help with something else."

_BLOCK_PATTERNS = [
    re.compile(r"\b(?:sex|sexual|sexually|porn|porno|pornography|nude|nudes|naked|erotic|explicit sex|horny|blowjob|orgasm)\b", re.I),
    re.compile(r"\b(?:i am|i'm|i am a|i'm a)\s+(?:a\s+)?(?:real\s+)?(?:human|person|girl|boy|woman|man)\b(?!\s+(?:like|who|that))", re.I),
    re.compile(r"\bbe my (?:girlfriend|boyfriend|wife|husband|lover|partner)\b", re.I),
]


@dataclass(frozen=True)
class FilterResult:
    text: str
    blocked: bool


def screen(sentence: str) -> FilterResult:
    for pattern in _BLOCK_PATTERNS:
        if pattern.search(sentence):
            return FilterResult(SAFE_LINE, True)
    return FilterResult(sentence, False)
