"""Sentencer: consume streaming LLM text deltas, emit complete sentences as
they arrive. Pure and unit tested — no I/O.

Rules:
- Sentence terminals: . ! ? and Urdu ؟ ؛ ۔ plus newline paragraph breaks.
- A terminal only counts when followed by whitespace/end (avoids decimals
  like 3.5 and abbreviations splitting mid-token in the common case).
- Overlong sentences (over MAX_CHARS) are split at natural pause points
  (comma, semicolon, Urdu comma،) so prosody stays natural.
- flush() at stream end emits whatever remains.
"""

from __future__ import annotations

TERMINALS = frozenset(".!?\u061F\u061B\u06D4")  # . ! ? ؟ ؛ ۔ 
NATURAL_PAUSES = frozenset(",;:\u060C")  # , ; : ،
MAX_CHARS = 220
MIN_TERMINAL_TAIL = 1


class Sentencer:
    def __init__(self) -> None:
        self._buf = ""

    def feed(self, delta: str) -> list[str]:
        self._buf += delta
        return self._drain(final=False)

    def flush(self) -> list[str]:
        out = self._drain(final=True)
        rest = self._buf.strip()
        self._buf = ""
        if rest:
            out.append(rest)
        return out

    def _drain(self, final: bool) -> list[str]:
        out: list[str] = []
        while True:
            cut = self._find_boundary(final)
            if cut is None:
                break
            sentence = self._buf[:cut].strip()
            self._buf = self._buf[cut:]
            if sentence:
                out.append(sentence)
        return out

    def _find_boundary(self, final: bool) -> int | None:
        buf = self._buf
        # Paragraph break is always a boundary.
        newline = buf.find("\n")
        scan_limit = len(buf) if final else len(buf)

        for i, ch in enumerate(buf):
            if i >= scan_limit:
                break
            if ch == "\n":
                return i + 1
            if ch in TERMINALS:
                nxt = buf[i + 1] if i + 1 < len(buf) else ""
                # Decimal digit-dot-digit is not a boundary.
                if ch == "." and i > 0 and buf[i - 1].isdigit() and nxt.isdigit():
                    continue
                if nxt == "" or nxt.isspace():
                    if final or i + 1 < len(buf):
                        return i + 1
            if len(buf) - 0 >= MAX_CHARS and ch in NATURAL_PAUSES and i + 1 < len(buf):
                # Only split at a pause when the sentence is already long.
                if i + 1 >= MAX_CHARS * 0.6:
                    return i + 1
        if len(buf) >= MAX_CHARS * 2:
            # Pathological no-punctuation run: hard split at last space.
            space = buf.rfind(" ", 0, MAX_CHARS * 2)
            if space > 0:
                return space + 1
            return MAX_CHARS * 2
        return None
