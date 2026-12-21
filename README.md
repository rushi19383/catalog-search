# Product search (Spring Boot + React)

A small product search API and search page, built for the CodeWalnut take-home. It implements
the **search** part of the SearchHub catalog spec only. Login, JWT, admin hide/unhide and deployment
are out of scope as the brief asked, so the search endpoint is public here.

```
React + Bootstrap (Vite, :5173) ──/api proxy──▶ Spring Boot (:8080) ──▶ MongoDB 7 (catalog.products)
```

## Run it

Prerequisites: Java 21, Maven 3.9+, Node 20+, Docker.

```bash
# 1. MongoDB
docker compose up -d mongo

# 2. API (seeds 50,000 generated rows + 7 fixtures on first start, ~1 s)
cd backend
mvn spring-boot:run
# -> http://localhost:8080/api/products/search?q=alpha&category=TOOLS&page=0&size=2

# 3. UI (new terminal)
cd frontend
npm install
npm run dev
# -> http://localhost:5173
```

Config via env vars: `MONGODB_URI` (default `mongodb://localhost:27017/catalog`), `PORT` (8080),
`CATALOG_SEED_ENABLED` (true). The UI proxies `/api` to `API_URL` (default `http://localhost:8080`).

## Tests

```bash
cd backend && mvn test     # 36 tests: unit + API tests against real Mongo (Testcontainers, needs Docker)
cd frontend && npm test    # 7 component tests (Vitest + Testing Library)
```

| Spec check | Where it is proven |
|---|---|
| A3 `" ALPHA "` + TOOLS → FIX-001, 002, 003 in order, never FIX-004 | `ProductSearchApiTest.a3_*` |
| A4 `A+B` → only FIX-005; `.*` → zero results | `ProductSearchApiTest.a4_*`, `SearchCriteriaTest` |
| A5 OFFICE + alpha → FIX-007; category `TO` → 400 | `ProductSearchApiTest.a5_*` |
| A6 size=2 paging, total=3, totalPages=2, page 2 empty | `ProductSearchApiTest.a6_*` |
| A7 bad page/size/q → 400, no matches → total 0 / totalPages 0 | `ProductSearchApiTest.a7_*`, `SearchCriteriaTest` |
| A8 Mongo does filter + sort + limit through an index | `ProductSearchApiTest.a8_*` (asserts IXSCAN, no COLLSCAN, no in-memory SORT) |
| UI: debounce, latest query wins, page resets on filter change, empty/error states | `SearchPage.test.tsx` |

## API

`GET /api/products/search?q=&category=&page=0&size=20`

| Param | Rule |
|---|---|
| `q` | trimmed, lower-cased (`Locale.ROOT`), literal **prefix** of the name, max 80 chars; blank = all |
| `category` | blank = all, else exactly `TOOLS`, `OFFICE` or `ELECTRONICS` (case-sensitive) |
| `page` | 0–1000 |
| `size` | 1–100 |

```json
{ "items": [{"id":"FIX-001","name":"Alpha Drill","category":"TOOLS","priceCents":10000}],
  "page": 0, "size": 2, "total": 3, "totalPages": 2 }
```

Invalid input returns `400` with an RFC 7807 problem body, e.g.
`{"status":400,"title":"Invalid search parameter","detail":"size must be between 1 and 100","parameter":"size"}`.

## Design decisions

- **Prefix match without regex.** `q` becomes a range `nameKey >= q AND nameKey < q + U+10FFFF`.
  Regex metacharacters are plain text by construction (no escaping to get wrong), and a range is the
  cheapest predicate for a B-tree index. MongoDB compares strings by UTF-8 bytes under the default
  collation, and U+10FFFF is the largest code point, so every string with the prefix falls inside
  the range (`PrefixRangeTest` checks this byte-wise).
- **Validation in one pure class.** `SearchCriteria.parse` takes the raw strings and owns every rule.
  The controller binds params as strings on purpose, so `size=abc` hits the same 400 path as
  `size=0` instead of Spring's type-mismatch handling.
- **Layers.** Controller = HTTP only; `ProductSearchService` = paging rules (skip the `find` when the
  page is past the end); `ProductSearchRepository` = explicit `MongoTemplate` queries. `Product`
  (persistence) and `ProductSummary` (API DTO) are separate, and the query projects only public
  fields, so `nameKey`/`active` never leave the database.
- **Indexes** (`ProductIndexes`, created at startup), equality fields first, then the sort keys:
  - `{active, nameKey, _id}` serves "all categories" searches.
  - `{active, category, nameKey, _id}` serves single-category searches.
  Both cover the filter **and** the `nameKey, _id` sort, so there is no in-memory SORT stage and
  Mongo stops after `skip + limit` index keys. `_id` is the tie-breaker for duplicate names
  (FIX-001 / FIX-002 "Alpha Drill").
- **Seed** is deterministic: `GEN-00001…GEN-50000` named `Item 00001…`, every 10th inactive,
  plus the 7 fixtures. Runs only when the collection is empty.

## Performance (measured)

Machine: Windows 11 laptop, Intel Core (Family 6 Model 158) @ ~2.4 GHz, 8 logical cores, 8 GB RAM,
MongoDB 8.2.6 running as a local Windows service (not Docker), full 50,007-document seed.
The numbers are not hardware-independent; the spec treats the 200 ms p95 as a diagnostic, not a gate.

`scripts/bench.sh` (10 warm-up calls, then 60 sequential calls rotating broad, prefix, deep-page and
fixture queries, measured with curl end to end). Three consecutive runs against one running API:

| Run | p50 | p95 | max |
|---|---|---|---|
| 1 (JVM still warming up) | 24.1 ms | 85.6 ms | 104.7 ms |
| 2 | 22.6 ms | 37.2 ms | 49.9 ms |
| 3 | 21.3 ms | 33.1 ms | 45.2 ms |

An earlier run on a 4 vCPU Linux sandbox with MongoDB 7 in Docker gave p95 of 16-20 ms.

Query plans (`explain("executionStats")`):

| Query | Plan | Keys examined | Docs examined |
|---|---|---|---|
| broad, page 0, size 20 | LIMIT ← FETCH ← IXSCAN(active_nameKey_id) | 20 | 20 |
| `q=item`, size 100 | LIMIT ← FETCH ← IXSCAN(active_nameKey_id) | 100 | 100 |
| `q=item`, TOOLS, page 500 | LIMIT ← FETCH ← SKIP ← IXSCAN(active_category_nameKey_id) | 10,020 | 20 |

Trade-offs:
- **Exact count** is the most expensive part of a broad search (~12 ms to count 45,006 active rows;
  it walks the index). The spec requires an exact total. At larger scale I would cache counts for
  blank/short queries, or return "10,000+" past a threshold.
- **Deep pages** cost `O(skip)` index keys (SKIP happens before FETCH, so documents are not loaded).
  The page cap of 1000 bounds this at 100,000 keys. The better long-term answer is keyset
  pagination (`nameKey, _id > last seen`), which makes every page O(size), at the cost of
  "jump to page N".

## Frontend notes

- Input is debounced by 300 ms; page resets to 0 when the query or category changes.
- Each search aborts the previous request **and** marks it stale, so a slow older response can't
  overwrite newer results or the loading flag. I checked the test catches the bug by removing the
  stale guard; `ignores a slow stale response…` then fails.
- Server-side paging only, Previous/Next capped at the API's page 1000, total count in an
  `aria-live` status, labelled controls, Bootstrap `table-responsive`, prices via `Intl.NumberFormat` (USD).

## Not done

- Auth (login/JWT/roles) and admin hide/unhide, as the brief said to skip them. The search
  endpoint is therefore public, which the spec would not allow in a real deployment.
- The 36 backend tests need Docker (Testcontainers); without Docker only the 28 pure unit tests run.
  The benchmark above was run against a local MongoDB, so it measures the API plus Mongo on one machine.
- Playwright browser tests. The UI behaviour is covered with component tests that mock `fetch`.
  Next step would be one Playwright journey against the real stack.

## AI usage

Built with Claude Code (Anthropic) as a pair programmer. How the output was checked:
- Started from the spec's acceptance table (A3–A8) and wrote those as API tests against a real
  MongoDB, not mocks.
- Ran every acceptance case by hand with curl against the full 50,007-row seed and read the
  `explain` output to confirm index use (results above are real runs, not estimates).
- Proved key tests can fail: removing the stale-response guard makes the frontend test fail.
  One test (a CSV value containing a comma) was itself wrong on the first run and was fixed.
- Pushed back on a regex-with-`Pattern.quote` approach for prefix matching in favour of a range
  query, because the spec forbids building regex from user input and a range is index-friendly.
