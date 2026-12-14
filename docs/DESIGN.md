# Technical Design

## 1. Problem

Recruiters need to store candidates, find them quickly (free-text search) and narrow results with several
filters at once (status, skills, location, experience, dates), with data that persists and an API that
fails clearly when given bad input.

## 2. Architecture

A single Spring Boot service with a conventional layered structure, organised **by feature** (`candidate/`, `auth/`)
with cross-cutting code in `common/` and `config/`:

```
HTTP ─▶ RequestIdFilter ─▶ Spring Security ─▶ CandidateController ─▶ CandidateService ─▶ CandidateRepository ─▶ DB
          (correlation id,     (Basic auth,        (validation,           (transactions,       (Spring Data JPA +
           access log)          roles)              paging, sort policy)    business rules)      Specifications)
                                     └──────── GlobalExceptionHandler: every error ─▶ RFC 9457 problem+json ────────┘
```

| Package | Responsibility |
|---|---|
| `candidate.api` | REST endpoints, query-parameter binding/validation, sort whitelist |
| `candidate.dto` | Request/response contracts (Java records) and shared validation limits |
| `candidate.service` | Use cases, normalisation rules, business exceptions |
| `candidate.repository` | Persistence and the dynamic search query (`CandidateSpecifications`) |
| `candidate.domain` | JPA entity and enums |
| `common.error` | Error codes, problem-detail construction, global exception handling |
| `common.web` | Request-id filter / access log |
| `auth` | Current-user endpoint (`GET /api/v1/me`): who is signed in and which roles they have |
| `config` | Security and OpenAPI configuration |

**Why this shape:** it is the structure most Java teams recognise immediately, each layer is testable on its own,
and feature packaging means a second aggregate (e.g. `job/`) can be added without touching candidate code.
A hexagonal/ports-and-adapters layout was considered and rejected as unnecessary ceremony at this size.

## 3. Technology choices

| Choice | Reason |
|---|---|
| Java 21, Spring Boot 4 | Current LTS Java; Boot is the de-facto standard for Java REST services (validation, security, JPA, actuator out of the box). |
| Spring Data JPA + Criteria `Specification` | CRUD for free; Specifications compose optional filters type-safely without string-built SQL (no SQL injection surface). |
| Hibernate JPA metamodel (`Candidate_`) | Generated at compile time, so renaming a field breaks the build instead of a query at runtime. |
| Flyway | Versioned, reviewable schema migrations. Hibernate only *validates* the schema (`ddl-auto=validate`). |
| PostgreSQL (production) / H2 (local + tests) | PostgreSQL for real deployments; H2 in PostgreSQL mode gives a zero-setup run and fast tests. The search tests run against **both** to prove the queries are portable. |
| springdoc-openapi | Generated, always-up-to-date API docs and a Swagger UI to try the API. |
| No Lombok / MapStruct | Records remove most boilerplate already; explicit code is easier to read and debug in an interview setting. |

## 4. Data model

```
candidates                                   candidate_skills
───────────────────────────────              ─────────────────────────────
id                  UUID  PK                 candidate_id  UUID  FK ─▶ candidates.id (ON DELETE CASCADE)
version             BIGINT  (optimistic lock) skill         VARCHAR(50)
first_name / last_name VARCHAR(100)          PK (candidate_id, skill)
email               VARCHAR(254) UNIQUE      INDEX (skill, candidate_id)
phone, current_title, current_company, location
years_of_experience INT  CHECK 0..60
status              VARCHAR(20)  INDEX
created_at / updated_at  TIMESTAMPTZ (created_at INDEX)
```

Decisions:

* **UUID ids** – not guessable/enumerable through the API, and can be generated anywhere (useful if data is
  later sharded or imported).
* **Skills as a separate table**, not a comma-separated column or JSON – enables an indexed, exact
  "has skill X" lookup and avoids duplicates via the composite primary key.
* **Normalisation on write** – emails are lower-cased (so the unique constraint is effectively case-insensitive),
  skills are lower-cased and whitespace-collapsed, optional blanks become `NULL`. Search terms go through the
  *same* functions, so "Spring Boot", " spring  boot " and "SPRING BOOT" all match.
* **Status as a string enum** – readable in the database, safe to extend; constants must not be renamed
  without a migration.
* **Hard delete** – simplest correct behaviour and supports "right to be forgotten" requests. If an audit trail
  were required, I would add an append-only audit table rather than soft-delete flags that every query must remember.

## 5. API design

Base path `/api/v1/candidates` (versioned in the URL so a breaking v2 can live alongside v1).

| Method | Path | Success | Notes |
|---|---|---|---|
| `POST` | `/api/v1/candidates` | `201` + `Location` | `status` defaults to `NEW` |
| `GET` | `/api/v1/candidates/{id}` | `200` | |
| `GET` | `/api/v1/candidates` | `200` | search, filters, paging, sorting |
| `PUT` | `/api/v1/candidates/{id}` | `200` | full replacement, requires `version` |
| `DELETE` | `/api/v1/candidates/{id}` | `204` | |

**Search parameters** (all optional, combined with AND): `q` (name / email / title / company, contains,
case-insensitive), `status` (one or many), `skills` + `skillMatch=ALL|ANY`, `location`, `company`,
`minExperience`, `maxExperience`, `createdFrom`, `createdTo` (inclusive dates, UTC), plus `page`, `size`
(max 100) and `sort` (whitelisted fields).

**Concurrency – optimistic locking.** `PUT` must include the `version` the client last read. If someone else
updated the candidate in the meantime the request fails with `409 VERSION_CONFLICT` instead of silently
overwriting their change (the "lost update" problem). A JPA `@Version` column also protects the tiny window
between the check and the write.

**PUT vs PATCH.** Only full replacement is offered: it has unambiguous semantics (omitted = cleared) and is easy
to validate. `PATCH` (JSON Merge Patch) would be the next addition if clients need partial updates.

**Paging response** is an explicit `PageResponse` record (`content, page, size, totalElements, totalPages,
hasNext`) rather than Spring's internal `Page` JSON, so the contract cannot change with a framework upgrade.

## 6. Error handling

Every error – validation, malformed JSON, wrong type, unknown field, not found, conflicts, auth, unknown path,
wrong method/media type, unexpected exceptions – is returned as **RFC 9457 `application/problem+json`**:

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Request validation failed",
  "instance": "/api/v1/candidates",
  "code": "VALIDATION_FAILED",
  "timestamp": "2026-12-12T10:15:30Z",
  "requestId": "4f1c...",
  "errors": [ { "field": "email", "message": "must be a well-formed email address" } ]
}
```

* `code` is a stable machine-readable identifier (`ErrorCode` enum) so clients never parse messages.
* Validation reports **all** invalid fields at once.
* Unknown JSON fields are rejected (`fail-on-unknown-properties`) so typos do not silently drop data.
* Server errors return a generic message; the stack trace is only logged, tagged with the `requestId`
  returned to the client.
* The email-uniqueness race (two requests, same email, same millisecond) is caught from the database unique
  constraint and translated to the same `409 DUPLICATE_EMAIL`.

## 7. Security

* **Authentication:** HTTP Basic over a stateless filter chain; passwords come from configuration/environment
  and are BCrypt-hashed at startup.
* **Authorisation:** `VIEWER` can read/search; `RECRUITER` can also create/update/delete.
* **Input hardening:** Bean Validation on every field and query parameter; size limits match column sizes;
  `LIKE` wildcards in user input are escaped; sort fields are whitelisted; page size is capped; request ids
  from callers are validated before being logged or echoed (prevents log/header injection).
* **No information leakage:** no stack traces or SQL in responses; 401/403 use the same problem format.
* CSRF is disabled deliberately: there are no cookies or sessions, so there is nothing for CSRF to abuse.
* **Production next steps:** OAuth2/OIDC with JWT bearer tokens (Spring Resource Server), TLS at the edge,
  rate limiting at the gateway, secrets from a vault, and field-level access control for sensitive PII.

## 8. Performance

* **No N+1 queries:** skills for a whole page are fetched in one batched query
  (`hibernate.default_batch_fetch_size=100`).
* **No duplicate rows / no `DISTINCT`:** skill filters use `EXISTS` sub-queries, so the count query stays cheap.
* **Indexes** on every filter/sort column; `(skill, candidate_id)` index answers skill filters from the index alone.
* **Text search on PostgreSQL** has `pg_trgm` GIN indexes on exactly the `lower(...)` expressions the query
  produces. Measured on 200,000 rows (PostgreSQL 18, laptop): searching a rare term through the trigram
  indexes took **~17 ms**. Note that the planner, which cannot estimate `LIKE '%term%'` selectivity well,
  sometimes prefers walking the `created_at` index for the first page instead (~116 ms on the same data).
  This is acceptable today and is one of the signals for moving free-text search to a dedicated engine
  (section 12).
* **Delete** is a single statement (cascade removes skills) instead of load-then-delete.
* **Open-session-in-view disabled**, read-only transactions for queries, bounded page size, deterministic sort
  (`id` tiebreaker) for stable pagination.

## 9. Logging & observability

* One access-log line per request (`method path -> status (ms)`), including rejected 401/403 requests.
* Every log line carries the `requestId` (MDC); the same id is returned in the `X-Request-Id` header and in
  error bodies. An incoming `X-Request-Id` from a gateway is reused when it is safe.
* Business events (`Created candidate id=…`) log ids only – never emails, names or phone numbers (PII).
* `/actuator/health` (with liveness/readiness probes) for orchestrators.

## 10. Web UI (`frontend/`)

A small React 19 + TypeScript single-page app built with Vite, deliberately without a UI component library
(fewer dependencies to download, audit and explain).

* **One typed API client** (`api/client.ts`) converts every non-2xx response into an `ApiError` carrying the
  backend's `code`, `requestId` and per-field errors, so screens react to codes (`DUPLICATE_EMAIL`,
  `VERSION_CONFLICT`, 401) instead of parsing messages.
* **Server is the source of truth for validation.** The form adds only basic browser checks (required, ranges)
  and shows the API's field errors next to the matching inputs, so the rules exist in one place. The one
  exception is the search filters (`features/candidates/filters.ts`): they mirror the backend's query limits so
  an invalid filter is explained in place and never sent, instead of leaving stale results under a 400.
* **Search:** filter changes are debounced (300 ms) and each new request aborts the previous one
  (`AbortController`), so an old, slow response can never overwrite newer results.
* **Concurrency:** edits send the `version` that was loaded; on `409 VERSION_CONFLICT` the user is told to reload,
  and closing the form refreshes the list so the next edit starts from the latest version.
* **Roles:** `GET /api/v1/me` tells the UI whether to show Add/Edit/Delete. This is only a convenience: the
  backend enforces permissions on every request regardless of what the UI shows.
* **Session:** after sign-in the Basic auth header is kept in `sessionStorage`, so a page refresh keeps the user
  signed in, while closing the tab or "Sign out" ends the session (it is never put in `localStorage`, so it is not
  shared between tabs or kept after the browser closes). On load the saved login is re-checked with `GET /me`, so
  a changed password or removed user signs out immediately. Trade-off: script injected into the page (XSS) could
  read it; React escapes all rendered text and the UI renders no raw HTML, which keeps that risk low for a demo.
  With a real identity provider this would become an OAuth2 authorization-code flow with short-lived tokens or an
  `HttpOnly` session cookie that JavaScript cannot read.
* In development, Vite proxies `/api` to the backend, so the browser sees one origin and no CORS rules are
  needed. In production the built static files would be served from the same origin (or a CDN with CORS
  restricted to that origin).

## 11. Testing strategy

| Level | Class | What it proves |
|---|---|---|
| Unit | `CandidateMapperTest`, `CandidateSpecificationsTest`, `RequestIdFilterTest` | Normalisation, LIKE escaping, request-id sanitising |
| Unit (Mockito) | `CandidateServiceTest` | Business rules: duplicates, stale versions, not-found, constraint-race translation |
| Repository | `H2CandidateSearchTest` / `PostgresCandidateSearchTest` | Every filter and combination against a **real** database through the real query code |
| End-to-end | `CandidateApiIntegrationTest` | Full HTTP stack: auth, roles, JSON binding, validation messages, status codes, paging, error format |

The PostgreSQL variant runs the identical scenarios when `TEST_POSTGRES_URL` is set, so H2 never hides a
PostgreSQL-specific bug. JaCoCo produces a coverage report on `mvn verify`.

## 12. Evolving for significantly more users and records

The current design already avoids the usual early bottlenecks (indexes, batching, bounded pages, stateless
service). As load grows, I would evolve it in this order, measuring before each step:

1. **Measure first.** Add Micrometer metrics + distributed tracing (OpenTelemetry), slow-query logging and
   `EXPLAIN ANALYZE` on real query patterns; set SLOs (e.g. p95 search < 200 ms).
2. **Scale the stateless app horizontally** behind a load balancer (it holds no session state); tune the
   connection pool and put PgBouncer in front of PostgreSQL.
3. **Replace offset paging with keyset (cursor) pagination** for deep pages – `OFFSET 100000` reads and discards
   100k rows; `WHERE (created_at, id) < (:lastCreatedAt, :lastId)` stays constant-time. Also avoid exact
   `COUNT(*)` on huge result sets (return `hasNext` or an estimate).
4. **Read replicas** for search traffic (reads vastly outnumber writes in a CRM); writes stay on the primary.
5. **Dedicated search engine** (OpenSearch/Elasticsearch) once requirements outgrow SQL `LIKE`: relevance
   ranking, typo tolerance, synonyms ("JS" = "JavaScript"), facet counts, résumé full-text. PostgreSQL stays the
   source of truth; changes flow to the index through a **transactional outbox** + CDC (Debezium/Kafka) so the
   two cannot drift.
6. **Caching** of hot single-candidate reads (Redis, short TTL, evict on write) – only where metrics show
   repeated reads; search results are rarely cacheable.
7. **Multi-tenancy & data growth:** a `tenant_id` on every row (leading column in every index) with row-level
   security; later partition by tenant or shard large tenants. Archive or partition old/inactive candidates.
8. **Async work** (bulk CSV import, résumé parsing, notifications) moved to queues and workers so API latency
   stays flat.
9. **Operational maturity:** proper identity provider (OAuth2/OIDC), API gateway rate limits, audit log of who
   viewed/changed PII, GDPR export/erasure workflows, blue-green deployments with backward-compatible migrations.
