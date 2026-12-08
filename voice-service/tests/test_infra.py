import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from app.auth import verify_hs256_jwt
from app.pipeline import events as ev
from app.quota import MemoryUsageStore, Quota, decide
from app.ratelimit import RateLimiter

import base64
import hashlib
import hmac
import json


def make_jwt(payload: dict, secret: str) -> str:
    def b64(data: bytes) -> str:
        return base64.urlsafe_b64encode(data).rstrip(b"=").decode()

    header = b64(json.dumps({"alg": "HS256", "typ": "JWT"}).encode())
    body = b64(json.dumps(payload).encode())
    sig = hmac.new(secret.encode(), f"{header}.{body}".encode(), hashlib.sha256).digest()
    return f"{header}.{body}.{b64(sig)}"


def test_quota_admission_math():
    assert decide(0, 600).allowed
    assert decide(599.9, 600).allowed
    assert not decide(600, 600).allowed
    assert not decide(700, 600).allowed


def test_quota_charge_accumulates():
    store = MemoryUsageStore()
    q = Quota(store, 10)
    assert q.check("u1").allowed
    q.charge("u1", 6)
    assert q.check("u1").allowed
    q.charge("u1", 4)
    assert not q.check("u1").allowed


def test_quota_disabled_always_allows():
    q = Quota(MemoryUsageStore(), 0, enabled=False)
    assert q.check("u1").allowed


def test_jwt_roundtrip():
    token = make_jwt({"id": "user123", "exp": time.time() + 600}, "secret1")
    res = verify_hs256_jwt(token, "secret1")
    assert res.ok and res.user_id == "user123"


def test_jwt_wrong_secret_rejected():
    token = make_jwt({"id": "user123"}, "secret1")
    assert not verify_hs256_jwt(token, "secret2").ok


def test_jwt_expired_rejected():
    token = make_jwt({"id": "user123", "exp": time.time() - 10}, "secret1")
    res = verify_hs256_jwt(token, "secret1")
    assert not res.ok and res.error == "AUTH_EXPIRED"


def test_jwt_malformed():
    assert not verify_hs256_jwt("not-a-jwt", "secret1").ok
    assert not verify_hs256_jwt("", "secret1").ok


def test_jwt_unconfigured_secret():
    token = make_jwt({"id": "user123"}, "x")
    assert not verify_hs256_jwt(token, "").ok


def test_rate_limiter():
    rl = RateLimiter(3)
    assert rl.allow("u")
    assert rl.allow("u")
    assert rl.allow("u")
    assert not rl.allow("u")
    assert rl.allow("other")


def test_failure_event_shape():
    event = ev.segment_failure(7, "SYNTHESIS_TIMEOUT", "visible text", "ur")
    assert event["type"] == "segment_failure"
    assert event["seq"] == 7
    assert event["code"] == "SYNTHESIS_TIMEOUT"
    assert event["text"] == "visible text"
    assert event["lang"] == "ur"


def test_clip_event_carries_no_audio():
    event = ev.clip(3, "laugh")
    assert set(event.keys()) == {"type", "seq", "name"}


def test_audio_event_shape():
    event = ev.audio(2, "en", b"opus-bytes", 1500, 24000, "ogg-opus")
    assert event["type"] == "audio"
    assert event["lang"] == "en"
    assert event["durationMs"] == 1500
    assert event["encoding"] == "ogg-opus"
    assert event["sampleRate"] == 24000
    assert base64.b64decode(event["data"]) == b"opus-bytes"


def test_final_event_shape():
    event = ev.final(9, "conv1", "msg1")
    assert event == {"type": "final", "seq": 9, "conversationId": "conv1", "messageId": "msg1"}


def test_sequencer_monotonic():
    seq = ev.Sequencer()
    assert [seq.next() for _ in range(5)] == [1, 2, 3, 4, 5]
