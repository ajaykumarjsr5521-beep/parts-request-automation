# Parts Request Automation Platform

Automates the spare-parts request process for an energy services team: requests arrive as messy spreadsheets or photographed forms and invoices, get cleaned, checked against an approved catalog, and are either approved automatically or sent to a planner with the reasons listed. A dashboard shows where every request stands.

```
 CSV file ─┐
           ├─► Python extractor ──► Java Spring Boot API ──► H2 / SQL database
 Image ────┘   (Gemini reads images,   (automation rules,          │
                data cleaning)          REST API)                  ▼
                                                     React.js dashboard (charts + review queue)
```

## Parts

| Folder | Stack | What it does |
|---|---|---|
| `backend/` | Java 21, Spring Boot 3, Spring Data JPA, H2, JUnit 5 | REST API. Applies the automation rules, stores requests, serves dashboard figures. |
| `extractor/` | Python 3, Gemini API (multimodal LLM), Pytest | Reads line items from an image of a request or invoice, cleans CSV or image data, sends it to the API. |
| `dashboard/` | React 18, Vite, Recharts, Vitest | Charts for status, spend by site and top parts, and a review queue to approve or reject held requests. |

## How it works

1. **Read.** A CSV goes straight in. An image (`.png`, `.jpg`) is sent to Gemini with a prompt that asks for JSON line items only, copied as printed. The model only reads; it decides nothing.
2. **Clean** (`extractor/parts_extractor/cleaning.py`). Part numbers like `gt flt 3002` or `gt_flt_3002` become `GT-FLT-3002`; `10 pcs` becomes `10`; `Rs. 1,450/-` becomes `1450.00`; `madras` becomes `Chennai`. Exact duplicates are dropped, and rows that can't be fixed are rejected with a reason.
3. **Decide** (`backend/.../service/AutomationRules.java`). A request is auto-approved only if the part is in `catalog.csv`, the unit price is within 10% of the catalog price, the quantity is within the part's limit, and the total is at most ₹50,000. Otherwise it waits for review and every failed rule is listed. Limits are set in `application.properties`.
4. **Review.** A planner approves or rejects held requests in the dashboard. Rejecting needs a comment, and a request can only be reviewed once.
5. **Report.** `GET /api/dashboard/summary` returns counts by status, the share handled automatically, spend by site and the most requested parts.

## API

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/requests` | Create one request (rules run at once) |
| POST | `/api/requests/batch` | Create many (used by the extractor) |
| GET | `/api/requests?status=NEEDS_REVIEW` | List requests, optionally by status |
| PATCH | `/api/requests/{id}/review` | Approve or reject a held request |
| GET | `/api/dashboard/summary` | Dashboard figures |

## Run it

Needs Java 21 with Maven, Python 3.10+, and Node 20+.

```bash
# 1. API on http://localhost:8080
cd backend && mvn spring-boot:run

# 2. Load the sample data (clean it, then send it)
cd extractor
python -m parts_extractor.cli ../data/sample_requests_messy.csv

# Read an image instead (needs a Gemini API key)
export GEMINI_API_KEY=your-key
python -m parts_extractor.cli path/to/invoice.png --dry-run

# 3. Dashboard on http://localhost:5173
cd dashboard && npm install && npm run dev
```

## Tests

```bash
cd backend && mvn test                     # JUnit: rules and REST API
cd extractor && python -m pytest -q        # Pytest: cleaning and image reading
cd dashboard && npm test                   # Vitest: chart data helpers
```

GitHub Actions runs all three on every push.

## Sample run

`data/sample_requests_messy.csv` is made-up sample data with typical mistakes. Loading it into a fresh API gives:

```
16 rows read, 12 clean, 2 duplicates removed, 2 rejected, 25 fields normalised
  row 11 rejected: part number 'GT-FLT-30' does not look like AA-BBB-1234
  row 12 rejected: quantity must be at least 1
Sent 12 requests: 9 auto-approved, 3 held for review
```

## What's next

- Replace H2 with PostgreSQL for a persistent database.
- Sign-in and roles for planners.
- Read a whole invoice PDF page by page.
- Export dashboard data for Power BI.
