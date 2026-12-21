"""Data preparation: turns messy request rows into clean, validated records.

Real requests arrive from spreadsheets, emails and scanned forms, so the same part
can be written many ways ("gt flt 3002", "GT-FLT-3002 ", "gt_flt_3002") and
quantities and prices carry units and currency signs ("10 pcs", "Rs. 1,450/-").
"""
from __future__ import annotations

import re
from dataclasses import dataclass, field, asdict
from decimal import Decimal, InvalidOperation

PART_PATTERN = re.compile(r"^([A-Z]{2})[-\s_]*([A-Z]{2,4})[-\s_]*(\d{4})$")
SITE_ALIASES = {
    "chennai": "Chennai", "madras": "Chennai", "che": "Chennai",
    "pune": "Pune", "pun": "Pune",
    "vadodara": "Vadodara", "baroda": "Vadodara",
    "noida": "Noida",
}


@dataclass
class CleanRequest:
    partNumber: str
    description: str
    quantity: int
    unitPrice: str
    supplier: str
    site: str
    source: str = "csv"

    def to_json(self) -> dict:
        return asdict(self)


@dataclass
class CleaningReport:
    rows_in: int = 0
    clean: list[CleanRequest] = field(default_factory=list)
    duplicates: int = 0
    rejected: list[tuple[int, str]] = field(default_factory=list)
    fixed_fields: int = 0

    def summary(self) -> str:
        return (f"{self.rows_in} rows read, {len(self.clean)} clean, {self.duplicates} duplicates removed, "
                f"{len(self.rejected)} rejected, {self.fixed_fields} fields normalised")


def normalise_part_number(raw: str) -> str:
    text = re.sub(r"\s+", " ", (raw or "").strip().upper())
    match = PART_PATTERN.match(text)
    if not match:
        raise ValueError(f"part number '{raw}' does not look like AA-BBB-1234")
    return "-".join(match.groups())


def parse_quantity(raw) -> int:
    text = str(raw or "").strip().lower()
    match = re.match(r"^(\d+)(?:\.0+)?\s*(pcs|pc|nos|no|units|unit|ea)?\.?$", text)
    if not match:
        raise ValueError(f"quantity '{raw}' is not a whole number")
    value = int(match.group(1))
    if value < 1:
        raise ValueError("quantity must be at least 1")
    return value


def parse_price(raw) -> Decimal:
    text = str(raw or "").strip()
    text = re.sub(r"(?i)^(inr|rs\.?|₹)\s*", "", text)
    text = re.sub(r"/-$", "", text).replace(",", "").strip()
    try:
        value = Decimal(text)
    except InvalidOperation:
        raise ValueError(f"price '{raw}' is not a number") from None
    if value <= 0:
        raise ValueError("price must be above zero")
    return value.quantize(Decimal("0.01"))


def normalise_site(raw: str) -> str:
    key = (raw or "").strip().lower()
    if not key:
        raise ValueError("site is missing")
    return SITE_ALIASES.get(key, key.title())


def clean_rows(rows: list[dict], source: str = "csv") -> CleaningReport:
    """Clean rows with keys part_number, description, quantity, unit_price, supplier, site."""
    report = CleaningReport(rows_in=len(rows))
    seen: set[tuple] = set()
    for index, row in enumerate(rows, start=1):
        try:
            raw = {k: (row.get(k) or "") for k in ("part_number", "description", "quantity", "unit_price", "supplier", "site")}
            part = normalise_part_number(raw["part_number"])
            qty = parse_quantity(raw["quantity"])
            price = parse_price(raw["unit_price"])
            site = normalise_site(raw["site"])
        except ValueError as error:
            report.rejected.append((index, str(error)))
            continue
        report.fixed_fields += sum([
            part != raw["part_number"],
            str(qty) != str(raw["quantity"]).strip(),
            str(price) != str(raw["unit_price"]).strip(),
            site != raw["site"],
        ])
        key = (part, qty, price, site)
        if key in seen:
            report.duplicates += 1
            continue
        seen.add(key)
        report.clean.append(CleanRequest(
            partNumber=part,
            description=" ".join(str(raw["description"]).split()).capitalize(),
            quantity=qty,
            unitPrice=str(price),
            supplier=" ".join(str(raw["supplier"]).split()).title(),
            site=site,
            source=source,
        ))
    return report
