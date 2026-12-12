"""FIFO of sentences for the synth worker. Unlike asyncio.Queue it can be peeked, so the worker
can group sentences that are already waiting without waiting for new ones."""

from __future__ import annotations

import asyncio
from collections import deque
from typing import Any


class SentenceQueue:
    def __init__(self) -> None:
        self._items: deque[Any] = deque()
        self._ready = asyncio.Event()

    def put(self, item: Any) -> None:
        self._items.append(item)
        self._ready.set()

    async def get(self) -> Any:
        while not self._items:
            self._ready.clear()
            await self._ready.wait()
        return self._items.popleft()

    def peek(self) -> Any | None:
        return self._items[0] if self._items else None

    def pop(self) -> Any:
        return self._items.popleft()
