from decimal import Decimal

import pytest

from parts_extractor.cleaning import (clean_rows, normalise_part_number, normalise_site,
                                      parse_price, parse_quantity)


@pytest.mark.parametrize("raw", ["GT-FLT-3002", " gt flt 3002 ", "gt_flt_3002", "GTFLT3002", "gt-flt-3002"])
def test_part_number_variants_normalise(raw):
    assert normalise_part_number(raw) == "GT-FLT-3002"


@pytest.mark.parametrize("raw", ["", "FLT3002", "GT-FLT-30", "12-345-6789"])
def test_bad_part_numbers_are_rejected(raw):
    with pytest.raises(ValueError):
        normalise_part_number(raw)


@pytest.mark.parametrize("raw,expected", [("10", 10), ("10 pcs", 10), ("4 Nos.", 4), ("3.0", 3), (" 7 units", 7)])
def test_quantity_parsing(raw, expected):
    assert parse_quantity(raw) == expected


@pytest.mark.parametrize("raw", ["0", "-2", "ten", "2.5", ""])
def test_bad_quantities(raw):
    with pytest.raises(ValueError):
        parse_quantity(raw)


@pytest.mark.parametrize("raw,expected", [
    ("1450", "1450.00"), ("Rs. 1,450/-", "1450.00"), ("₹18,500.5", "18500.50"), ("INR 980", "980.00"),
])
def test_price_parsing(raw, expected):
    assert parse_price(raw) == Decimal(expected)


@pytest.mark.parametrize("raw", ["free", "0", "-5", ""])
def test_bad_prices(raw):
    with pytest.raises(ValueError):
        parse_price(raw)


def test_site_aliases():
    assert normalise_site(" MADRAS ") == "Chennai"
    assert normalise_site("baroda") == "Vadodara"
    assert normalise_site("bengaluru") == "Bengaluru"


def test_clean_rows_removes_duplicates_and_reports_rejects():
    rows = [
        {"part_number": "gt flt 3002", "description": " lube  oil filter ", "quantity": "10 pcs",
         "unit_price": "Rs. 1,450/-", "supplier": "acme  parts", "site": "madras"},
        {"part_number": "GT-FLT-3002", "description": "Lube oil filter", "quantity": "10",
         "unit_price": "1450", "supplier": "ACME Parts", "site": "Chennai"},
        {"part_number": "??", "description": "x", "quantity": "1", "unit_price": "1", "supplier": "", "site": "Pune"},
    ]
    report = clean_rows(rows)
    assert report.rows_in == 3
    assert len(report.clean) == 1
    assert report.duplicates == 1
    assert report.rejected[0][0] == 3
    first = report.clean[0]
    assert (first.partNumber, first.quantity, first.unitPrice, first.site) == ("GT-FLT-3002", 10, "1450.00", "Chennai")
    assert first.description == "Lube oil filter"
    assert first.supplier == "Acme Parts"
