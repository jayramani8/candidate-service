# Candidate Service

A Java 21 / Spring Boot 4 REST API to create, view, update, delete, **search** and **filter** candidates,
with a React web UI.

```
candidate-service/
├── backend/             Spring Boot REST API (Maven project)
├── frontend/            React + TypeScript web UI (Vite)
├── docs/                design notes and AI usage
└── docker-compose.yml   backend + PostgreSQL
```

* Design decisions, data model and the scaling plan: [`docs/DESIGN.md`](docs/DESIGN.md)
* How AI was used and how its output was validated: [`docs/AI_USAGE.md`](docs/AI_USAGE.md)

## Requirements

* **JDK 21** (`java -version` must report 21 or newer)
* Nothing else: Maven is provided by the wrapper (`./mvnw`), and the default profile uses an embedded database.
* Optional: PostgreSQL 14+ or Docker, to run against PostgreSQL.

## Run

```bash
cd backend
./mvnw spring-boot:run
```

The API starts on <http://localhost:8080>. Data is stored in `backend/data/` (H2 file database) and survives restarts.

| URL | |
|---|---|
| <http://localhost:8080/swagger-ui.html> | Interactive API docs. Click **Authorize** and sign in with the login below. |
| <http://localhost:8080/actuator/health> | Health check (public) |

**Login** (local default; override with the `APP_ADMIN_USERNAME` / `APP_ADMIN_PASSWORD` environment variables):

| Username | Password | Can |
|---|---|---|
| `admin` | `admin123` | read, search, create, update, delete |

A read-only account (`viewer` / `viewer-pass`) is also available for checking role permissions
(override with `APP_VIEWER_USERNAME` / `APP_VIEWER_PASSWORD`).

### Run the web UI (optional)

Requires Node.js 20+. With the backend running on port 8080, in a second terminal (from the repository root):

```bash
cd frontend
npm install
npm run dev
```

Open <http://localhost:5173> and sign in as `admin` / `admin123`. The dev server forwards `/api` calls to the
backend, so no CORS setup is needed. Read-only users see the list only; the admin can add, edit and delete. Refreshing the page keeps you
signed in; closing the tab or "Sign out" ends the session.

Frontend checks (run from `frontend/`):

| Command | |
|---|---|
| `npm run check` | Everything below, as CI would run it |
| `npm run typecheck` | TypeScript |
| `npm run lint` | ESLint (TypeScript, React hooks rules) |
| `npm run format` / `npm run format:check` | Prettier |
| `npm test` / `npm run test:watch` | Vitest + React Testing Library |

### Run with PostgreSQL

With Docker (from the repository root):

```bash
docker compose up --build
```

With an existing PostgreSQL server:

```bash
createdb candidates
cd backend
SPRING_PROFILES_ACTIVE=postgres DB_URL=jdbc:postgresql://localhost:5432/candidates \
DB_USERNAME=<user> DB_PASSWORD=<password> ./mvnw spring-boot:run
```

Flyway creates the schema automatically on startup.

## Test

```bash
cd backend
./mvnw verify
```

Runs unit, repository and end-to-end API tests against an in-memory database and writes a coverage report to
`backend/target/site/jacoco/index.html`. Frontend checks are listed under "Run the web UI" above.

To also run the search tests against a real PostgreSQL database (use an empty, dedicated database):

```bash
createdb candidates_test
cd backend
TEST_POSTGRES_URL=jdbc:postgresql://localhost:5432/candidates_test \
TEST_POSTGRES_USER=<user> TEST_POSTGRES_PASSWORD=<password> ./mvnw verify
```

## API at a glance

| Method | Path | Success | Errors |
|---|---|---|---|
| `POST` | `/api/v1/candidates` | `201` + `Location` | `400`, `409` duplicate email |
| `GET` | `/api/v1/candidates/{id}` | `200` | `400` bad id, `404` |
| `GET` | `/api/v1/candidates` | `200` (paged) | `400` bad filter / sort |
| `PUT` | `/api/v1/candidates/{id}` | `200` | `400`, `404`, `409` duplicate email or stale version |
| `DELETE` | `/api/v1/candidates/{id}` | `204` | `404` |

All endpoints require HTTP Basic auth; write operations require the `RECRUITER` role (otherwise `401`/`403`).

### Examples

```bash
# Create
curl -u admin:admin123 -H 'Content-Type: application/json' \
  http://localhost:8080/api/v1/candidates -d '{
    "firstName": "Priya", "lastName": "Sharma", "email": "priya.sharma@example.com",
    "phone": "+91 98765 43210", "currentTitle": "Backend Engineer", "currentCompany": "Acme",
    "location": "Pune", "yearsOfExperience": 5, "skills": ["Java", "Spring Boot"]
  }'

# Search + filters: Java developers in Pune with 3-8 years, interviewing or offered, newest first
curl -u admin:admin123 \
  'http://localhost:8080/api/v1/candidates?skills=java&location=pune&minExperience=3&maxExperience=8&status=INTERVIEWING,OFFERED&sort=createdAt,desc'

# Update (send the full record and the version you last read)
curl -u admin:admin123 -X PUT -H 'Content-Type: application/json' \
  http://localhost:8080/api/v1/candidates/<id> -d '{
    "firstName": "Priya", "lastName": "Sharma", "email": "priya.sharma@example.com",
    "yearsOfExperience": 6, "status": "INTERVIEWING", "skills": ["java", "kafka"], "version": 0
  }'

# Delete
curl -u admin:admin123 -X DELETE http://localhost:8080/api/v1/candidates/<id>
```

### Search parameters

All optional, combined with AND.

| Parameter | Example | Meaning |
|---|---|---|
| `q` | `priya sharma` | Contains, case-insensitive, in full name, email, title or company |
| `status` | `NEW,SCREENING` | Any of the statuses: `NEW, SCREENING, INTERVIEWING, OFFERED, HIRED, REJECTED, WITHDRAWN` |
| `skills` | `java,kafka` | Skill names, case-insensitive |
| `skillMatch` | `ANY` | `ALL` (default): every skill; `ANY`: at least one |
| `location`, `company` | `pune` | Contains, case-insensitive |
| `minExperience`, `maxExperience` | `3`, `8` | Inclusive, 0–60 |
| `createdFrom`, `createdTo` | `2026-01-01` | Inclusive dates (UTC) |
| `page`, `size`, `sort` | `0`, `20`, `lastName,asc` | Size is capped at 100. Sortable: `createdAt, updatedAt, firstName, lastName, email, yearsOfExperience, status` |

### Errors

Every error is `application/problem+json` (RFC 9457) with a stable `code` and a `requestId` that matches the
server log line:

```json
{
  "status": 409,
  "title": "Conflict",
  "detail": "A candidate with email 'priya.sharma@example.com' already exists",
  "instance": "/api/v1/candidates",
  "code": "DUPLICATE_EMAIL",
  "timestamp": "2026-12-12T11:48:08.230Z",
  "requestId": "47dae31b-6264-4b39-bb7b-a6d3f618103f"
}
```

## Project layout

```
backend/src/main/java/com/recruiting/candidates
├── auth             current-user endpoint (GET /api/v1/me)
├── candidate
│   ├── api          REST controller, query parameters, sort whitelist
│   ├── domain       JPA entity, status enum
│   ├── dto          request/response records, validation limits
│   ├── repository   Spring Data repository, dynamic search (Specifications)
│   └── service      use cases, normalisation, business exceptions
├── common
│   ├── error        error codes, problem+json handling
│   └── web          request-id / access-log filter
└── config           security, OpenAPI
backend/src/main/resources/db/migration   Flyway migrations (common + PostgreSQL-specific)

frontend/src
├── api                   typed API client, session storage, types mirroring the backend contract
├── features
│   ├── auth              login screen
│   └── candidates        candidate page, table, filters (+ filter rules), add/edit form, stats cards
├── components/ui         reusable UI: select, confirm dialog, pagination, theme toggle, icons
├── hooks                 debounce helper
├── utils                 formatting helpers
├── styles                global stylesheet
└── test                  Vitest setup
```

Tests sit next to the code they cover (`*.test.ts` / `*.test.tsx`).
# candidate-service
