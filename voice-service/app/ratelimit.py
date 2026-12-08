"""Per-user rate limit: sliding-window turns per minute. In-memory per
process — sufficient for the single-replica staging service; documented as a
limitation if the service ever scales horizontally."""

from __future__ import annotations

import time
from collections import defaultdict, deque


class RateLimiter:
    def __init__(self, turns_per_minute: int) -> None:
        self._limit = turns_per_minute
        self._hits: dict[str, deque] = defaultdict(deque)

    def allow(self, user_id: str, now: float | None = None) -> bool:
        ts = now if now is not None else time.monotonic()
        window = self._hits[user_id]
        while window and ts - window[0] > 60.0:
            window.popleft()
        if len(window) >= self._limit:
            return False
        window.append(ts)
        return True
