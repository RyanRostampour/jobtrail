# JobTrail

A job application tracker with an AI-assisted posting parser and a resume match score. Paste a job posting and JobTrail fills in the company, title, location and skills, shows how well the posting matches your resume, and files it on a kanban board.

**Live demo:** https://jobtrail-k3un.onrender.com
*(Hosted on a free tier: the first request after a period of inactivity can take up to a minute while the service wakes up. Please don't enter real personal data.)*

![JobTrail board](docs/screenshots/board.png)

## Features

- **Kanban board** by status (Wishlist, Applied, Screen, Interview, Offer, Rejected, Withdrawn). Drag a card, or use its status menu from the keyboard or a touch screen.
- **Posting parser.** Paste a posting and get structured fields. It uses an LLM when an API key is configured and an offline keyword fallback otherwise, so parsing keeps working if the LLM is unavailable.
- **Resume match score.** Upload your resume as a PDF (or paste the text) and save it once; each parsed posting shows the share of its skills your resume mentions, plus which skills matched and which are missing. Common synonyms count (Postgres for PostgreSQL, K8s for Kubernetes). The score and the posting are saved on the card when you add the application.
- **Accounts and privacy.** Email and password sign-up with JWT sessions. Every user sees only their own data.
- **Production basics:** versioned database migrations, input validation, RFC 7807 problem-detail errors, health checks, OpenAPI docs, CI, and a one-file deploy blueprint.

![Match score](docs/screenshots/match-score.png)

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3 (Web, Data JPA, Validation, Security, Actuator) |
| Auth | Spring Security OAuth2 resource server, HS256 JWT, BCrypt |
| Database | PostgreSQL 16, Flyway migrations |
| Frontend | React 18, TypeScript, Vite |
| AI | Anthropic Messages API (optional) |
| Testing | JUnit 5, MockMvc, Testcontainers (PostgreSQL), Vitest, Testing Library |
| Delivery | Docker (multi-stage), GitHub Actions, Render Blueprint |

## Architecture

```
Browser (React SPA, served by the same Spring Boot app)
   |  /api/** with Authorization: Bearer <JWT>
   v
Controller -> Service -> Repository -> PostgreSQL (schema owned by Flyway)
Controller -> PostingParser (interface)
                 |- LlmPostingParser        Anthropic API
                 '- HeuristicPostingParser  offline fallback, also used if the LLM call fails
MatchCalculator: posting skills vs. saved resume text, computed on the server
```

In production a single Docker image serves both the API and the built frontend, so there is no CORS setup.

## Quick start

**Prerequisites:** Java 21, Maven, Node 22, Docker (for compose and the Postgres tests).

```bash
# API + PostgreSQL + built frontend on http://localhost:8080
export JWT_SECRET="$(openssl rand -hex 32)"
docker compose up --build
```

Frontend development with hot reload (proxies `/api` to port 8080):

```bash
cd frontend
npm install
npm run dev        # http://localhost:5173
```

Running the API without Docker (needs a PostgreSQL on `localhost:5432`, for example `docker compose up db`):

```bash
export JWT_SECRET="$(openssl rand -hex 32)"
mvn spring-boot:run
```

- Swagger UI: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health

## Configuration

| Variable | Purpose | Default |
|---|---|---|
| `JWT_SECRET` | HS256 signing key, at least 32 bytes. **Required:** the app refuses to start without it. | none |
| `ANTHROPIC_API_KEY` | Enables LLM parsing; leave empty to use the keyword fallback | empty |
| `JOBTRAIL_LLM_MODEL` | Model used for parsing | see `application.yml` |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | PostgreSQL connection | `localhost:5432/jobtrail` |
| `DB_URL` | Full JDBC URL, overrides the parts above | built from them |
| `PORT` | HTTP port | `8080` |

When you run with `docker compose`, only `JWT_SECRET` and `ANTHROPIC_API_KEY` are passed through (the database settings are wired inside the compose file). To change `JOBTRAIL_LLM_MODEL`, `PORT` or the rate limits there, add them to the `app` service's `environment`. The table applies directly when you run the jar or `mvn spring-boot:run`.

Rate limits live under `jobtrail.rate-limit` in `application.yml` (`enabled`, `window`, `auth-requests`, `heavy-requests`).

## API

All `/api/**` routes except register and login need `Authorization: Bearer <token>`. Another user's resource id returns 404. Validation, not-found, upload and rate-limit errors use RFC 7807 problem details. A missing or invalid token returns an empty 401, and scoring a posting before saving a resume returns a plain Spring error body with 422.

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/auth/register` | `{"email","password"}` (password 8-72 chars) returns a token |
| POST | `/api/auth/login` | Same body; 401 on bad credentials |
| GET | `/api/applications?status=APPLIED&page=0&size=20` | List, filter, paginate |
| POST | `/api/applications` | Create. Optional `postingText` (up to 20,000 chars) and `matchScore` (0-100) are stored with it; leaving them out of a later update keeps the stored values |
| GET / PUT / DELETE | `/api/applications/{id}` | Read, update, delete. Only this read includes `postingText`; lists carry `matchScore` and `hasPosting` |
| POST | `/api/postings/parse` | `{"text"}` returns company, title, location, skills and the parser used |
| GET / PUT / DELETE | `/api/resume` | Read, save or delete your resume (one per user) |
| POST | `/api/resume/extract` | Multipart upload (`file`, a PDF up to 2 MB) returns `{content}` with the extracted text. Nothing is saved; review it, then `PUT /api/resume`. 400 not a PDF or empty, 413 too large, 422 no text, unreadable or password-protected, too many pages (over 15) or over 20,000 characters |
| DELETE | `/api/account` | Permanently deletes your account with all of its applications, stored postings and resume. Tokens for a deleted account get 401 |
| POST | `/api/postings/match` | `{"text"}` returns `{score, matched, missing}` (422 if no resume is saved) |

Login and register are limited per client address (10 per minute), and parse, match and PDF extract per signed-in user (20 per minute). Over the limit, the API returns 429 with a `Retry-After` header.

## Testing

```bash
mvn test                      # unit and API tests on in-memory H2 (no Docker)
mvn -Ppostgres verify         # also runs the PostgreSQL 16 integration tests (needs Docker)
cd frontend && npm ci && npm run build && npm test
```

- Most API tests use MockMvc. PDF upload tests generate documents with PDFBox and send multipart requests to embedded Tomcat on a random port to exercise the actual size limits. The LLM client uses `MockRestServiceServer`.
- The Postgres profile uses Testcontainers to replay the Flyway migrations (including upgrading data created before accounts existed) and to check the one-resume-per-user constraint and cascading deletes.
- Frontend tests run in jsdom with mocked API responses, and include regression tests for React StrictMode behavior.
- GitHub Actions also builds the Docker image and runs `mvn -Dtest=DockerPdfSmoke test` against a disposable Compose stack on port 8080. This creates test accounts and sample resumes, so only run it against a test database.

## Deployment (Render)

`render.yaml` defines one Docker web service (API plus built frontend) and one PostgreSQL database.

1. Push the repo to GitHub.
2. In Render choose **New > Blueprint**, select the repo and apply it.
3. `JWT_SECRET` is generated for you. Enter `ANTHROPIC_API_KEY` when prompted, or leave it empty for the keyword parser.
4. Open the service URL once `/actuator/health` reports `UP`.

Check Render's current free-tier limits (cold starts, database retention) before relying on a deployment.

## Design decisions

- **Parser behind an interface with a fallback.** A request never fails because the LLM is down or unconfigured; the response's `source` field says which parser ran.
- **The resume never leaves the server.** Only the posting text goes through the parser (and the LLM, when enabled). The match is computed locally.
- **A deterministic, explainable score.** It is the share of the posting's skills found in the resume text, with matched and missing skills listed. It is easy to reason about and test. A small catalog of aliases (`SkillCatalog`) lets common synonyms match, and it is shared by the offline parser and the score so the two agree.
- **A snapshot, not a live score.** The score and posting text are saved when the application is created, so the board shows what you saw at the time even if you later change your resume.
- **In-memory rate limiting.** A fixed-window counter in a servlet filter: no extra infrastructure for a single instance, and each instance limits separately if you scale out.
- **Flyway with `ddl-auto: validate`.** The schema is versioned in SQL and Hibernate only verifies it.
- **Stateless JWT.** No server sessions, so CSRF protection is not needed; passwords are BCrypt-hashed, and logins for unknown emails take the same time as wrong passwords.
- **DTO records on the API, not entities,** so the persistence model doesn't leak into the contract.
- **One deployable.** The frontend is built in the Docker image and served by Spring Boot.

## Known limitations

- PDF upload reads text only, with no OCR, so scanned or image-only PDFs need their text pasted. Word files are not supported. The PDF is processed in memory and discarded; only the text you save is stored.
- Skill matching is whole-word and case-insensitive, with a short list of known aliases. Anything outside that list only matches by its own name, and without an API key only the catalog's skills are recognized.
- A stored match score is a snapshot and is not recalculated when the resume changes.
- Rate limits are kept in memory, so they reset on restart and are per instance.
- No email verification or password reset.
- The free hosting tier sleeps when idle.

## Roadmap

- [x] Authentication (Spring Security + JWT) and per-user data
- [x] React kanban frontend
- [x] Resume-to-posting match score
- [x] PostgreSQL integration tests with Testcontainers
- [x] Deployed with a live demo
- [x] Synonym-aware skill matching
- [x] Store the match score and posting text on each application
- [x] Rate limiting on auth and parsing endpoints
- [ ] End-to-end browser tests (Playwright)

## License

[MIT](LICENSE) © 2026 Ryan Rostampour
