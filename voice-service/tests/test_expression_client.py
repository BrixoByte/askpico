import asyncio
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import httpx

from app.config import VoiceConfig
from app.expression_client import build_expression_completer


def full_config(**overrides):
    cfg = VoiceConfig()
    cfg.expression_rewrite = True
    cfg.expression_base_url = "https://provider.example/v1/"
    cfg.expression_model = "small-instruct"
    cfg.expression_api_key = "secret-key"
    for key, value in overrides.items():
        setattr(cfg, key, value)
    return cfg


def test_no_completer_when_flag_off():
    cfg = full_config(expression_rewrite=False)
    assert build_expression_completer(cfg, httpx.AsyncClient()) is None


def test_no_completer_without_provider_settings():
    assert build_expression_completer(full_config(expression_base_url=""), httpx.AsyncClient()) is None
    assert build_expression_completer(full_config(expression_model=""), httpx.AsyncClient()) is None
    assert build_expression_completer(full_config(expression_api_key=""), httpx.AsyncClient()) is None


def test_completer_posts_chat_completion_and_returns_content():
    seen = {}

    def handler(request: httpx.Request) -> httpx.Response:
        seen["url"] = str(request.url)
        seen["auth"] = request.headers.get("authorization")
        seen["body"] = json.loads(request.content)
        return httpx.Response(200, json={"choices": [{"message": {"content": "Rewritten answer."}}]})

    async def scenario():
        client = httpx.AsyncClient(transport=httpx.MockTransport(handler))
        complete = build_expression_completer(full_config(), client)
        out = await complete("PROMPT Draft answer: hi")
        await client.aclose()
        return out

    assert asyncio.run(scenario()) == "Rewritten answer."
    assert seen["url"] == "https://provider.example/v1/chat/completions"
    assert seen["auth"] == "Bearer secret-key"
    assert seen["body"]["model"] == "small-instruct"
    assert seen["body"]["messages"][0]["content"] == "PROMPT Draft answer: hi"


def test_provider_error_raises_so_rewrite_falls_back_to_raw():
    def handler(request: httpx.Request) -> httpx.Response:
        return httpx.Response(500, json={"error": "down"})

    async def scenario():
        client = httpx.AsyncClient(transport=httpx.MockTransport(handler))
        complete = build_expression_completer(full_config(), client)
        try:
            await complete("x")
        except httpx.HTTPStatusError:
            return "raised"
        finally:
            await client.aclose()

    assert asyncio.run(scenario()) == "raised"


def test_expression_key_falls_back_to_openrouter_key(monkeypatch):
    monkeypatch.delenv("EXPRESSION_API_KEY", raising=False)
    monkeypatch.setenv("OPENROUTER_KEY", "or-key")
    cfg = VoiceConfig()
    assert cfg.expression_api_key == "or-key"
    assert cfg.expression_base_url == "https://openrouter.ai/api/v1"
    assert cfg.expression_timeout_ms == 2000


def test_explicit_expression_key_wins_over_openrouter_key(monkeypatch):
    monkeypatch.setenv("EXPRESSION_API_KEY", "own-key")
    monkeypatch.setenv("OPENROUTER_KEY", "or-key")
    assert VoiceConfig().expression_api_key == "own-key"
