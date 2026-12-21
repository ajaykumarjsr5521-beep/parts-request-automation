"""Reads a parts request or invoice from an image with a multimodal LLM (Gemini).

The model only reads; it does not decide anything. Its output goes through the same
cleaning rules as CSV data, and the Java API applies the approval rules.
"""
from __future__ import annotations

import base64
import json
import mimetypes
import os
import urllib.request

API_URL = "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent"

PROMPT = """Read this spare-parts request or invoice image.
Return JSON only: {"rows": [{"part_number": "", "description": "", "quantity": "",
"unit_price": "", "supplier": "", "site": ""}]}
Copy values exactly as printed, one row per line item. Use "" for anything you cannot read.
Do not guess missing values."""


def build_payload(image_bytes: bytes, mime_type: str) -> dict:
    return {
        "contents": [{"parts": [
            {"text": PROMPT},
            {"inline_data": {"mime_type": mime_type, "data": base64.b64encode(image_bytes).decode()}},
        ]}],
        "generationConfig": {"responseMimeType": "application/json", "temperature": 0},
    }


def parse_response(response: dict) -> list[dict]:
    """Pull the rows out of a Gemini generateContent response."""
    try:
        text = response["candidates"][0]["content"]["parts"][0]["text"]
    except (KeyError, IndexError) as error:
        raise ValueError("model returned no text") from error
    data = json.loads(text)
    rows = data.get("rows") if isinstance(data, dict) else None
    if not isinstance(rows, list):
        raise ValueError("model output has no 'rows' list")
    return [row for row in rows if isinstance(row, dict)]


def read_image(path: str, api_key: str | None = None, model: str | None = None, timeout: int = 120) -> list[dict]:
    api_key = api_key or os.environ.get("GEMINI_API_KEY")
    if not api_key:
        raise RuntimeError("Set GEMINI_API_KEY to read images")
    model = model or os.environ.get("GEMINI_MODEL", "gemini-2.5-flash")
    mime_type = mimetypes.guess_type(path)[0] or "image/png"
    with open(path, "rb") as handle:
        payload = build_payload(handle.read(), mime_type)
    request = urllib.request.Request(
        API_URL.format(model=model),
        data=json.dumps(payload).encode(),
        headers={"Content-Type": "application/json", "x-goog-api-key": api_key},
    )
    with urllib.request.urlopen(request, timeout=timeout) as response:
        return parse_response(json.load(response))
