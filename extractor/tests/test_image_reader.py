import base64
import json

import pytest

from parts_extractor.image_reader import build_payload, parse_response, read_image


def test_payload_sends_image_and_asks_for_json():
    payload = build_payload(b"\x89PNG", "image/png")
    parts = payload["contents"][0]["parts"]
    assert "Return JSON only" in parts[0]["text"]
    assert parts[1]["inline_data"]["mime_type"] == "image/png"
    assert base64.b64decode(parts[1]["inline_data"]["data"]) == b"\x89PNG"
    assert payload["generationConfig"]["responseMimeType"] == "application/json"


def _response(obj):
    return {"candidates": [{"content": {"parts": [{"text": json.dumps(obj)}]}}]}


def test_parse_response_returns_rows():
    rows = parse_response(_response({"rows": [{"part_number": "GT-FLT-3002"}, "junk"]}))
    assert rows == [{"part_number": "GT-FLT-3002"}]


@pytest.mark.parametrize("bad", [{}, {"candidates": []}, _response({"items": []}), _response([1, 2])])
def test_parse_response_rejects_bad_output(bad):
    with pytest.raises(ValueError):
        parse_response(bad)


def test_read_image_needs_key(tmp_path, monkeypatch):
    monkeypatch.delenv("GEMINI_API_KEY", raising=False)
    image = tmp_path / "invoice.png"
    image.write_bytes(b"\x89PNG")
    with pytest.raises(RuntimeError):
        read_image(str(image))
