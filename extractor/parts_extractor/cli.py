"""Command line: clean a CSV or read an image, then send the clean requests to the API.

    python -m parts_extractor.cli data/sample_requests_messy.csv
    python -m parts_extractor.cli invoice.png --dry-run
"""
from __future__ import annotations

import argparse
import csv
import json
import os
import sys
import urllib.request

from .cleaning import clean_rows


def load_rows(path: str) -> tuple[list[dict], str]:
    if path.lower().endswith(".csv"):
        with open(path, newline="", encoding="utf-8") as handle:
            return list(csv.DictReader(handle)), "csv"
    from .image_reader import read_image
    return read_image(path), "image"


def send(requests: list[dict], api_url: str) -> list[dict]:
    request = urllib.request.Request(
        api_url.rstrip("/") + "/api/requests/batch",
        data=json.dumps(requests).encode(),
        headers={"Content-Type": "application/json"},
    )
    with urllib.request.urlopen(request, timeout=30) as response:
        return json.load(response)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("path", help="a .csv file or an image (.png, .jpg)")
    parser.add_argument("--api", default=os.environ.get("PARTS_API_URL", "http://localhost:8080"))
    parser.add_argument("--dry-run", action="store_true", help="clean and print, do not send")
    args = parser.parse_args(argv)

    rows, source = load_rows(args.path)
    report = clean_rows(rows, source=source)
    print(report.summary())
    for line, reason in report.rejected:
        print(f"  row {line} rejected: {reason}")
    payload = [r.to_json() for r in report.clean]
    if args.dry_run:
        print(json.dumps(payload, indent=2))
        return 0
    created = send(payload, args.api)
    held = [r for r in created if r["status"] == "NEEDS_REVIEW"]
    print(f"Sent {len(created)} requests: {len(created) - len(held)} auto-approved, {len(held)} held for review")
    return 0


if __name__ == "__main__":
    sys.exit(main())
