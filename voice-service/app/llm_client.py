"""Server-to-server client for the existing chat API generation protocol v2.

The real contract (verified against the Android GenerationClient and the
backend): generation is TWO steps —

  1. POST /api/agents/chat/{endpoint} with the turn payload -> JSON start
     response carrying streamId, generationCreatedAt, status, conversationId.
  2. GET  /api/agents/chat/stream/{streamId}?generationCreatedAt=... SSE
     stream of frames: created / on_message_delta / sync / final.

The voice service owns this stream so a client disconnect cancels generation
immediately (spec item 9). Request text is never logged.
"""

from __future__ import annotations

import json
from typing import AsyncIterator

import httpx

PROTOCOL_VERSION = 2
PROTOCOL_HEADER = "X-Pico-Generation-Protocol"
LEGACY_PROTOCOL_HEADER = "X-LibreChat-Generation-Protocol"


def _headers(token: str, accept: str = "application/json") -> dict:
    return {
        "Authorization": f"Bearer {token}",
        "Content-Type": "application/json",
        "Accept": accept,
        PROTOCOL_HEADER: str(PROTOCOL_VERSION),
        LEGACY_PROTOCOL_HEADER: str(PROTOCOL_VERSION),
        # The backend's uaParser middleware rejects non-browser User-Agents unless
        # the native-client header is present (api/server/middleware/uaParser.js).
        "X-Pico-Client": "android",
        "User-Agent": "pico-voice-service/1.0",
    }


def _content_text(content) -> str:
    if isinstance(content, str):
        return content
    if isinstance(content, list):
        parts = []
        for part in content:
            if isinstance(part, dict) and part.get("type") == "text":
                parts.append(str(part.get("text", "")))
        return "".join(parts)
    return ""


def _delta_text(data) -> str:
    if not isinstance(data, dict):
        return ""
    delta = data.get("delta")
    if isinstance(delta, dict):
        return _content_text(delta.get("content"))
    return ""


async def stream_chat(
    client: httpx.AsyncClient,
    base_url: str,
    payload: dict,
    bearer_token: str,
    timeout: float = 60.0,
) -> AsyncIterator[tuple[str, str]]:
    """Yield (kind, value): ("delta", text)* then one terminal
    ("final", json-string with conversationId/messageId) or ("error", code).

    ``base_url`` is the chat backend root (no path); the endpoint name comes
    from the payload itself, exactly as the app sends it.
    """
    endpoint = payload.get("endpoint")
    if not isinstance(endpoint, str) or not endpoint:
        yield ("error", "PAYLOAD_NO_ENDPOINT")
        return

    start_url = base_url.rstrip("/") + "/api/agents/chat/" + endpoint

    # Step 1: start the generation.
    try:
        resp = await client.post(
            start_url,
            json=payload,
            headers=_headers(bearer_token),
            timeout=timeout,
        )
    except httpx.HTTPError:
        yield ("error", "UPSTREAM_UNREACHABLE")
        return
    if resp.status_code != 200:
        yield ("error", f"UPSTREAM_{resp.status_code}")
        return
    try:
        start = resp.json()
    except ValueError:
        yield ("error", "UPSTREAM_BAD_START")
        return

    stream_id = start.get("streamId")
    created_at = start.get("generationCreatedAt")
    if not stream_id or created_at is None:
        yield ("error", "UPSTREAM_NO_STREAM")
        return

    # Step 2: attach to the SSE stream.
    stream_url = (
        base_url.rstrip("/")
        + "/api/agents/chat/stream/"
        + str(stream_id)
        + "?generationCreatedAt="
        + str(created_at)
        + "&generationProtocolVersion="
        + str(PROTOCOL_VERSION)
    )
    try:
        async with client.stream(
            "GET", stream_url, headers=_headers(bearer_token, accept="text/event-stream"), timeout=timeout
        ) as sse:
            if sse.status_code != 200:
                yield ("error", f"UPSTREAM_STREAM_{sse.status_code}")
                return
            event_name = ""
            async for line in sse.aiter_lines():
                if line.startswith("event:"):
                    event_name = line[6:].strip()
                    continue
                if not line.startswith("data:"):
                    continue
                data = line[5:].strip()
                if not data or data == "[DONE]":
                    continue
                frame = _parse_frame(data, event_name)
                if frame is None:
                    continue
                kind, value = frame
                if kind == "delta" and value:
                    yield ("delta", value)
                elif kind == "final":
                    yield ("final", value)
                    return
                elif kind == "error":
                    yield ("error", value)
                    return
    except httpx.HTTPError:
        yield ("error", "UPSTREAM_UNREACHABLE")


def _parse_frame(data: str, event_name: str) -> tuple[str, str] | None:
    """Frame discrimination follows the app contract: final wins, then
    created, on_message_delta, sync, legacy message."""
    try:
        obj = json.loads(data)
    except ValueError:
        return None
    if not isinstance(obj, dict):
        return None

    if event_name == "error":
        return ("error", "UPSTREAM_STREAM_ERROR")

    if obj.get("final") is True:
        response_message = obj.get("responseMessage")
        conversation = obj.get("conversation")
        failed = obj.get("terminalStatus") == "error" or obj.get("error") is not None
        conv_id = ""
        msg_id = ""
        if isinstance(conversation, dict):
            conv_id = str(conversation.get("conversationId", ""))
        if isinstance(response_message, dict):
            conv_id = conv_id or str(response_message.get("conversationId", ""))
            msg_id = str(response_message.get("messageId", ""))
        if failed:
            return ("error", "UPSTREAM_TURN_FAILED")
        return ("final", json.dumps({"conversationId": conv_id, "messageId": msg_id}))

    if obj.get("created") is True:
        return None

    if obj.get("event") == "on_message_delta":
        return ("delta", _delta_text(obj.get("data")))

    if obj.get("sync") is True:
        # Resume path: replay pending deltas only; the voice service always
        # starts fresh turns, so aggregated history is empty in practice.
        pending = obj.get("pendingEvents")
        if isinstance(pending, list):
            text = "".join(
                _delta_text(item.get("data"))
                for item in pending
                if isinstance(item, dict) and item.get("event") == "on_message_delta"
            )
            if text:
                return ("delta", text)
        return None

    if obj.get("message") is True and isinstance(obj.get("text"), str):
        # Legacy cumulative frames are ignored: deltas already carry the text,
        # and mixing cumulative snapshots would double-speak.
        return None

    return None
