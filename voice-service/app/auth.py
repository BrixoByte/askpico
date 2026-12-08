"""JWT verification for voice requests — the same session token the Android
app already uses for api.askpico.app. No API keys anywhere.

Deviation note: the owner brief says "Supabase session token", but the Pico
backend has no Supabase anywhere (docs/split/supabase-references.md: MongoDB-
only decision, Passport JWT auth). The voice service verifies the existing
Pico JWT with the shared secret supplied via env.
"""

from __future__ import annotations

import json
import time
import hmac
import hashlib
import base64
from dataclasses import dataclass


def _b64url_decode(data: str) -> bytes:
    pad = "=" * (-len(data) % 4)
    return base64.urlsafe_b64decode(data + pad)


@dataclass
class AuthResult:
    ok: bool
    user_id: str = ""
    error: str = ""


def verify_hs256_jwt(token: str, secret: str, now: float | None = None) -> AuthResult:
    """Minimal HS256 JWT verification — LibreChat session tokens are signed
    with the server JWT secret. No external dependency needed."""
    if not secret:
        return AuthResult(ok=False, error="AUTH_NOT_CONFIGURED")
    parts = token.split(".")
    if len(parts) != 3:
        return AuthResult(ok=False, error="AUTH_MALFORMED")
    signing_input = f"{parts[0]}.{parts[1]}".encode("ascii")
    try:
        signature = _b64url_decode(parts[2])
    except Exception:
        return AuthResult(ok=False, error="AUTH_MALFORMED")
    expected = hmac.new(secret.encode("utf-8"), signing_input, hashlib.sha256).digest()
    if not hmac.compare_digest(signature, expected):
        return AuthResult(ok=False, error="AUTH_BAD_SIGNATURE")
    try:
        payload = json.loads(_b64url_decode(parts[1]))
    except Exception:
        return AuthResult(ok=False, error="AUTH_MALFORMED")
    exp = payload.get("exp")
    if exp is not None and float(exp) < (now if now is not None else time.time()):
        return AuthResult(ok=False, error="AUTH_EXPIRED")
    user_id = str(payload.get("id") or payload.get("sub") or "")
    if not user_id:
        return AuthResult(ok=False, error="AUTH_NO_SUBJECT")
    return AuthResult(ok=True, user_id=user_id)
