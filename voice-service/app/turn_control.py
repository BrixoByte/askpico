"""Per-turn control shared by the websocket loop and the orchestrator.

The phone sends {"type": "barge_in", "turnId": ..., "playedMs": ...} when the user starts
talking over the reply. The control records how much audio the phone actually played and
wakes the orchestrator, which stops the synth worker and the upstream chat stream.
"""

from __future__ import annotations

import asyncio
from dataclasses import dataclass, field


@dataclass
class TurnControl:
    interrupted: asyncio.Event = field(default_factory=asyncio.Event)
    turn_id: str = ""
    played_ms: int | None = None
    disconnected: bool = False
    partial: str = ""

    def barge_in(self, turn_id: str, played_ms: int | None) -> bool:
        if not self.turn_id or turn_id != self.turn_id:
            return False
        self.played_ms = played_ms if played_ms is None or played_ms >= 0 else 0
        self.interrupted.set()
        return True
