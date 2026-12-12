"""Rule-based intent on the final transcript: "chat" (answer in place) or "task" (an action
the phone must confirm first). No model call. Labels only leave this module; the transcript
text is never logged."""

from __future__ import annotations

import re

CHAT = "chat"
TASK = "task"

_TASK_VERBS = r"(?:create|make|convert|generate|build|export|send|write|draft|prepare|compress|save|download|design|produce)"
_TASK_OBJECTS = (
    r"(?:pdf|document|doc|file|image|picture|photo|code|spreadsheet|excel|slide|slides|presentation|report|"
    r"email|mail|message|whatsapp|sms|zip|invoice|video|audio|app|website|page|chart|graph)"
)
_TASK_PATTERN = re.compile(rf"\b{_TASK_VERBS}\b(?:\s+\w+){{0,4}}?\s+{_TASK_OBJECTS}\b")
_POLITE_PREFIX = re.compile(r"^(?:(?:hey|hi|ok|okay)\s+)?(?:pico\s*,?\s*)?(?:can|could|would|will)\s+you\s+(?:please\s+)?|^please\s+")
_QUESTION_START = re.compile(
    r"^(?:how|what|why|when|where|who|which|is|are|was|were|do|does|did|explain|describe|tell me about|define)\b"
)
_AFFIRMATIVE = re.compile(
    r"^(?:(?:yes|yeah|yep|yup|sure|okay|ok|go ahead|do it|please do|go for it|start it|confirm)[\s,.!]*)+$"
)


def classify(text: str) -> str:
    """Returns CHAT or TASK for one final transcript."""
    normalized = " ".join(text.lower().split())
    if not normalized:
        return CHAT
    imperative = _POLITE_PREFIX.sub("", normalized, count=1)
    if _QUESTION_START.match(imperative):
        return CHAT
    return TASK if _TASK_PATTERN.search(imperative) else CHAT


def is_affirmative(text: str) -> bool:
    return bool(_AFFIRMATIVE.match(" ".join(text.lower().split())))
