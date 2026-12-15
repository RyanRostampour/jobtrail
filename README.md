# JobTrail

A job application tracker with an AI-assisted posting parser. Paste a job posting and JobTrail extracts the company, title, location and skills, so you can log it in one step.

**Stack:** Java 21, Spring Boot 3, PostgreSQL, Flyway, Docker, GitHub Actions. LLM calls go to the Anthropic Messages API.

## Run it

```bash
docker compose up --build        # API on http://localhost:8080
mvn test                         # tests use in-memory H2, no Docker needed
mvn -Ppostgres verify            # also run PostgreSQL 16 integration tests with Docker
```

Set `JWT_SECRET` (32+ characters) for anything beyond local development; docker compose requires it. Set `ANTHROPIC_API_KEY` to enable LLM parsing. Without it, the parser uses an offline heuristic fallback.

- Swagger UI: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health

## Frontend

React + TypeScript (Vite) in `frontend/`: sign in or register, a kanban board by status (drag a card or use its status menu), and a paste-a-posting form that calls the parser.

```bash
cd frontend && npm install && npm run dev   # http://localhost:5173, proxies /api to :8080
```

Run `npm ci && npm run build && npm test` from `frontend/` to reproduce the frontend CI checks. The Vitest suite uses jsdom and mocked API responses, so it runs without Spring Boot.

## API

All `/api/**` routes except register and login need `Authorization: Bearer <token>`. Each user sees only their own applications; another user's id returns 404.

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/auth/register` | `{"email","password"}` (8-72 chars) → `{"token","tokenType"}` |
| POST | `/api/auth/login` | Same body → token (401 on bad credentials) |
| GET | `/api/applications?status=APPLIED&page=0&size=20` | List, filter, paginate |
| POST | `/api/applications` | Create |
| GET/PUT/DELETE | `/api/applications/{id}` | Read, update, delete |
| POST | `/api/postings/parse` | `{"text": "..."}` → structured fields |
| PUT/GET/DELETE | `/api/resume` | Save, read or delete your resume text (one per user) |
| POST | `/api/postings/match` | `{"text": "..."}` → `{score, matched, missing}` against your saved resume (422 if none saved) |

Errors use RFC 7807 problem details.

## Architecture

```
Controller -> Service -> Repository -> PostgreSQL (schema via Flyway)
Controller -> PostingParser  (interface)
                 |- LlmPostingParser       (Anthropic API)
                 '- HeuristicPostingParser (offline fallback, also used if the LLM call fails)
```

## Deploy (Render)

`render.yaml` defines a Docker web service (the Dockerfile builds the frontend and bundles it into the Spring Boot jar, so one service serves both) and a Postgres database.

1. Push the repo to GitHub.
2. In Render: New > Blueprint, select the repo, and apply. `JWT_SECRET` is generated for you; paste `ANTHROPIC_API_KEY` when prompted, or leave it empty for the keyword-fallback parser.
3. Open the service URL once the health check passes.

The database connection comes from `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` and `DB_PASSWORD`. Check Render's current free-tier limits (cold starts, database retention) before sharing the link.

## Design decisions

- **Match score is deterministic and explainable.** The parser extracts the posting's skills; the score is the share of those skills that appear in your resume. The resume is compared on the server and is not sent to the LLM. It does not understand synonyms.
- **Parser behind an interface with fallback.** Parsing never fails a request because the LLM is down or unconfigured; the response's `source` field says which path was used.
- **Flyway + `ddl-auto: validate`.** The schema is versioned in SQL and Hibernate only verifies it.
- **Stateless JWT (HS256) via Spring Security's resource server.** No sessions, so CSRF is disabled; passwords are BCrypt-hashed; unknown-email logins take the same time as wrong-password ones.
- **DTO records, not entities, on the API.** Entities don't leak into the contract.
- **Tests** use MockMvc for the API and `MockRestServiceServer` for the LLM client. CI runs the PostgreSQL profile with Testcontainers. It repeats the resume API tests, verifies Flyway migrations V1–V3 with legacy data, and checks uniqueness and cascading deletes.

## Roadmap

- [x] Authentication (Spring Security + JWT) and per-user data
- [x] React frontend (kanban board by status)
- [x] Resume-to-posting match score
- [x] Testcontainers for Postgres-specific tests
- [ ] Deploy (Fly.io / Render) with a live demo link
