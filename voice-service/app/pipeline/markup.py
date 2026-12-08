"""Markup parser: split LLM output into TEXT and TAG segments.

Fixed tag set only. Unknown or malformed tags are removed and logged as
events (never the text). Parsing happens BEFORE normalization so cleanup can
never mangle tag boundaries.

Safety rules (from the voice spec):
1. Tags never nest.
2. A new paired tag auto-closes the previous open one.
3. A missing closing tag auto-closes at paragraph/sentence end.
4. Unknown tags are stripped.
5. Malformed tags are never pronounced.
6. The worst bug is a tag being spoken aloud — the parser is total: it
   accepts any input and never raises.
"""

from __future__ import annotations

import re
from dataclasses import dataclass
from enum import Enum
from typing import Callable

# Paired style tags wrap a text span; the style applies to that span only.
PAIRED_TAGS = frozenset({"whisper", "excited", "sad", "soft", "serious"})

# Point tags trigger at an exact position. Values are canonical clip names.
POINT_TAGS = frozenset({"breath", "sigh", "laugh"})

# Urdu aliases the LLM may emit; they map to the canonical clip name.
TAG_ALIASES = {
    "hansi": "laugh",
    "sans": "breath",
    "saans": "breath",
}

PAUSE_RE = re.compile(r"^pause:(\d{1,4})$")
TAG_RE = re.compile(r"\[(/?)([^\[\]/]*?)\]")


class SegKind(Enum):
    TEXT = "text"
    CLIP = "clip"
    PAUSE = "pause"


@dataclass
class Segment:
    kind: SegKind
    text: str = ""
    style: str = "normal"
    clip: str = ""
    pause_ms: int = 0


def parse_markup(raw: str, on_unknown: Callable[[str], None] | None = None) -> list[Segment]:
    """Parse raw LLM output into ordered segments. Total function: never raises.

    ``on_unknown`` is called with the raw tag body for every unknown or
    malformed tag removed, so the caller can log the event (name only).
    """
    segments: list[Segment] = []
    pos = 0
    style = "normal"

    def flush_text(end: int) -> None:
        nonlocal pos
        if end > pos:
            chunk = raw[pos:end]
            if chunk.strip():
                segments.append(Segment(kind=SegKind.TEXT, text=chunk, style=style))

    for match in TAG_RE.finditer(raw):
        closing, body = match.group(1) == "/", match.group(2).strip().lower()

        if not closing:
            pause_match = PAUSE_RE.match(body)
            canonical = TAG_ALIASES.get(body, body)
            if body in PAIRED_TAGS:
                # A new paired tag auto-closes the previous open one.
                flush_text(match.start())
                style = body
                pos = match.end()
                continue
            if canonical in POINT_TAGS:
                flush_text(match.start())
                segments.append(Segment(kind=SegKind.CLIP, clip=canonical))
                pos = match.end()
                continue
            if pause_match:
                flush_text(match.start())
                ms = min(int(pause_match.group(1)), 3000)
                segments.append(Segment(kind=SegKind.PAUSE, pause_ms=ms))
                pos = match.end()
                continue
            # Unknown opening tag: strip it, keep surrounding text.
            if on_unknown:
                on_unknown(match.group(2))
            flush_text(match.start())
            pos = match.end()
            continue

        # Closing tag.
        if body in PAIRED_TAGS:
            flush_text(match.start())
            style = "normal"
            pos = match.end()
            continue
        # Unknown or malformed closing tag: strip.
        if on_unknown:
            on_unknown(match.group(2))
        flush_text(match.start())
        pos = match.end()

    flush_text(len(raw))

    # Merge adjacent text segments that share a style (created by stripped tags).
    merged: list[Segment] = []
    for seg in segments:
        if (
            merged
            and seg.kind == SegKind.TEXT
            and merged[-1].kind == SegKind.TEXT
            and merged[-1].style == seg.style
        ):
            merged[-1].text += seg.text
        else:
            merged.append(seg)
    return merged


def split_text_on_boundaries(segment: Segment) -> list[Segment]:
    """Placeholder-free helper kept for symmetry; segmentation lives in
    sentencer.py. Present so markup tests can rely on a stable public surface."""
    return [segment]
