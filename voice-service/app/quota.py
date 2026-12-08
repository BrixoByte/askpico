"""Quota in audio seconds per user per day, enforced server-side.

Storage is MongoDB (same database family as the rest of Pico; staging uses a
separate URI — never production data). The math core is pure and unit tested;
the store is injected so tests never need a database.
"""

from __future__ import annotations

import time
from dataclasses import dataclass
from typing import Protocol

SECONDS_PER_DAY = 86400


def day_key(now: float | None = None) -> str:
    return time.strftime("%Y-%m-%d", time.gmtime(now if now is not None else time.time()))


@dataclass
class QuotaDecision:
    allowed: bool
    remaining_seconds: float
    limit_seconds: float


def decide(used_seconds: float, limit_seconds: float) -> QuotaDecision:
    """Pure quota math: a turn may start only if anything remains; usage is
    charged as it is produced so a long turn cannot exceed the limit silently."""
    remaining = max(0.0, limit_seconds - used_seconds)
    return QuotaDecision(allowed=remaining > 0, remaining_seconds=remaining, limit_seconds=limit_seconds)


class UsageStore(Protocol):
    def used_today(self, user_id: str, day: str) -> float: ...
    def add_usage(self, user_id: str, day: str, seconds: float) -> None: ...


class MemoryUsageStore:
    """Test/dev store. Production uses the Mongo implementation."""

    def __init__(self) -> None:
        self._data: dict[tuple[str, str], float] = {}

    def used_today(self, user_id: str, day: str) -> float:
        return self._data.get((user_id, day), 0.0)

    def add_usage(self, user_id: str, day: str, seconds: float) -> None:
        key = (user_id, day)
        self._data[key] = self._data.get(key, 0.0) + max(0.0, seconds)


class MongoUsageStore:
    def __init__(self, collection) -> None:
        self._col = collection

    def used_today(self, user_id: str, day: str) -> float:
        doc = self._col.find_one({"userId": user_id, "day": day})
        return float(doc.get("seconds", 0.0)) if doc else 0.0

    def add_usage(self, user_id: str, day: str, seconds: float) -> None:
        self._col.update_one(
            {"userId": user_id, "day": day},
            {"$inc": {"seconds": max(0.0, seconds)}, "$setOnInsert": {"userId": user_id, "day": day}},
            upsert=True,
        )


class Quota:
    def __init__(self, store: UsageStore, limit_seconds: float, enabled: bool = True) -> None:
        self._store = store
        self._limit = limit_seconds
        self._enabled = enabled

    def check(self, user_id: str, now: float | None = None) -> QuotaDecision:
        if not self._enabled:
            return QuotaDecision(allowed=True, remaining_seconds=self._limit, limit_seconds=self._limit)
        return decide(self._store.used_today(user_id, day_key(now)), self._limit)

    def charge(self, user_id: str, seconds: float, now: float | None = None) -> None:
        if self._enabled and seconds > 0:
            self._store.add_usage(user_id, day_key(now), seconds)
