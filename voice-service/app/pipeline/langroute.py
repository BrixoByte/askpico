"""Language router — pure function, unit tested.

Rule (fixed by the owner): ANY Arabic-script character in the segment means
URDU; otherwise ENGLISH. Mixed Urdu with English words stays URDU. Roman Urdu
is not handled anywhere — Latin script is always English.
"""

from __future__ import annotations

# Arabic, Arabic Supplement, Arabic Extended-A/B, Presentation Forms.
ARABIC_SCRIPT_RANGES = (
    (0x0600, 0x06FF),
    (0x0750, 0x077F),
    (0x08A0, 0x08FF),
    (0xFB50, 0xFDFF),
    (0xFE70, 0xFEFF),
)

URDU = "ur"
ENGLISH = "en"


def _is_arabic_script(ch: str) -> bool:
    cp = ord(ch)
    return any(lo <= cp <= hi for lo, hi in ARABIC_SCRIPT_RANGES)


def route_language(text: str) -> str:
    for ch in text:
        if _is_arabic_script(ch):
            return URDU
    return ENGLISH
