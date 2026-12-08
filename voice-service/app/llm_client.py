"""Server-to-server client for the existing chat API. The voice service owns
the LLM stream so a client disconnect can cancel it immediately (spec item 9).

The chat API behavior is unchanged: same POST body the Android app would send,
same SSE stream. This client parses the stream and yields text deltas plus the
final metadata. Request text is never logged.
"""

from __future__ import annotations

import json
from dataclasses import dataclass, field
from typing import AsyncIterator

import httpx


@dataclass
class LlmStreamResult:
    deltas: list[str] = field(default_factory=list)
    final: dict = field(default_factory=dict)
    error: str = ""


async def stream_chat(
    client: httpx.AsyncClient,
    url: str,
    payload: dict,
    bearer_token: str,
    timeout: float = 60.0,
) -> AsyncIterator[tuple[str, str]]:
    """Yield (kind, value) pairs: ("delta", text) then exactly one terminal
    ("final", json-string) or ("error", code). Cancellation by the caller
    (closing the stream/task) aborts the upstream request immediately."""
    headers = {
        "Authorization": f"Bearer {bearer_token}",
        "Content-Type": "application/json",
        "Accept": "text/event-stream",
    }
    try:
        async with client.stream("POST", url, json=payload, headers=headers, timeout=timeout) as resp:
            if resp.status_code != 200:
                yield ("error", f"UPSTREAM_{resp.status_code}")
                return
            event_name = ""
            async for line in resp.aiter_lines():
                if line.startswith("event:"):
                    event_name = line[6:].strip()
                    continue
                if not line.startswith("data:"):
                    continue
                data = line[5:].strip()
                if not data or data == "[DONE]":
                    continue
                try:
                    obj = json.loads(data)
                except json.JSONDecodeError:
                    continue
                delta = _extract_delta(obj)
                if delta:
                    yield ("delta", delta)
                if _is_final(obj, event_name):
                    yield ("final", data)
    except httpx.HTTPError:
        yield ("error", "UPSTREAM_UNREACHABLE")


def _extract_delta(obj: dict) -> str:
    # LibreChat agents SSE shapes: {"delta": {"content": ...}} or
    # {"text": ...} partials. Only additive text is yielded.
    if not isinstance(obj, dict):
        return ""
    delta = obj.get("delta")
    if isinstance(delta, dict):
        content = delta.get("content")
        if isinstance(content, str):
            return content
        if isinstance(content, list):
            parts = [p.get("text", "") for p in content if isinstance(p, dict) and p.get("type") == "text"]
            return "".join(parts)
    if isinstance(obj.get("text"), str) and obj.get("final") is not True:
        return obj["text"]
    return ""


def _is_final(obj: dict, event_name: str) -> bool:
    if event_name in ("final", "end", "done"):
        return True
    return bool(isinstance(obj, dict) and obj.get("final") is True)
