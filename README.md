# Consultores

Time tracking and invoicing for contractors, built around Chilean business rules: RUT validation, CLP and UF amounts, 19% IVA on facturas, and boletas de honorarios with a retention rate that changes every year. Full stack: **Angular 22 + Angular Material** on the front end and **Spring Boot 4 / Java 25** on the back end, with PostgreSQL.

> Status: phase 1 (authentication and roles). See [PLAN.md](PLAN.md) for the roadmap.

## Run everything

```bash
docker compose up --build
```

Open http://localhost:8080. You land on `/es/` or `/en/`, depending on your browser's language.

| URL | What |
|---|---|
| http://localhost:8080/es/ · /en/ | The app in Spanish (es-CL) and English |
| http://localhost:8080/api/v1/meta | API metadata |
| http://localhost:8080/api/docs | Swagger UI (proxied by nginx) |

### Demo accounts

The `demo` profile (on by default in Compose) seeds these users. Every password is `demo1234`, and the login page offers them as one-click buttons.

| Email | Role |
|---|---|
| admin@demo.cl | Administrator |
| manager@demo.cl | Project manager |
| contractor@demo.cl | Contractor (bills with facturas) |
| contractor.boleta@demo.cl | Contractor (bills with boletas de honorarios) |

## How sign-in works

- `POST /api/v1/auth/login` returns a 15-minute RS256 access token in the body. The front end keeps it in memory only.
- The refresh token is a random value sent only as an `HttpOnly; Secure; SameSite=Strict` cookie scoped to `/api/v1/auth`. The database stores only its SHA-256 hash.
- Every refresh rotates the cookie. If an already-used refresh token comes back, the API treats it as stolen and revokes that whole login session.
- Roles (`ADMIN`, `MANAGER`, `CONTRACTOR`) travel in the token's `roles` claim. The API checks them with URL rules and `@PreAuthorize`. The Angular routes check them with `CanMatch` guards, so a role never downloads code for pages it can't open.
- Every error is an RFC 9457 problem with a stable `code` (for example `auth.invalid-credentials`), which the UI translates.

## Develop

Requirements: JDK 25, Node 24 (`nvm use`), Docker.

```bash
docker compose up db                   # PostgreSQL on :5432
cd backend && ./mvnw spring-boot:run   # API on :8080
cd frontend && npm ci && npm start     # UI on :4200, /api proxied to :8080
npm run start:en                       # the same, in English
```

| Task | Command |
|---|---|
| Backend tests (Testcontainers needs Docker) | `cd backend && ./mvnw verify` |
| Frontend unit tests | `cd frontend && npm test` |
| Lint and format | `npm run lint` · `npm run format` |
| Update the translation source after changing UI text | `npm run i18n:extract`, then translate the new units in `messages.en.xlf` |

## Layout

```
backend/    Spring Boot API (Flyway migrations in src/main/resources/db)
frontend/   Angular workspace
  projects/app/        the application
  projects/ngx-chile/  reusable library: RUT, CLP and UF helpers (phase 2)
docker-compose.yml     db + api + web (nginx)
```
