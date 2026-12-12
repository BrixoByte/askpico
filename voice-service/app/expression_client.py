"""OpenAI-compatible chat completion for the expression rewrite.

Any provider that speaks /chat/completions works (OpenAI, OpenRouter, Google's OpenAI
endpoint, Groq, ...). Nothing is assumed by default: the completer exists only when
EXPRESSION_REWRITE is on and EXPRESSION_BASE_URL, EXPRESSION_MODEL and EXPRESSION_API_KEY
are all set. The API key is never logged."""

from __future__ import annotations

import httpx

from app.config import VoiceConfig
from app.expression import Completer


def build_expression_completer(config: VoiceConfig, client: httpx.AsyncClient) -> Completer | None:
    if not (config.expression_rewrite and config.expression_base_url and config.expression_model and config.expression_api_key):
        return None
    url = config.expression_base_url.rstrip("/") + "/chat/completions"
    headers = {"Authorization": f"Bearer {config.expression_api_key}", "Content-Type": "application/json"}

    async def complete(prompt: str) -> str:
        body = {
            "model": config.expression_model,
            "temperature": 0.4,
            "max_tokens": 400,
            "messages": [{"role": "user", "content": prompt}],
        }
        response = await client.post(url, headers=headers, json=body, timeout=config.expression_timeout_ms / 1000 + 1)
        response.raise_for_status()
        return str(response.json()["choices"][0]["message"]["content"])

    return complete
