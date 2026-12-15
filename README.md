# Consultores

Time tracking and invoicing for contractors, built around Chilean business rules: RUT validation, CLP and UF amounts, 19% IVA on facturas, and boletas de honorarios with a retention rate that changes every year. Full stack: **Angular 22 + Angular Material** on the front end and **Spring Boot 4 / Java 25** on the back end, with PostgreSQL.

> Status: phase 5 (polish). See [PLAN.md](PLAN.md) for the roadmap.

![Issuing a factura: pick the client, price it in UF, adjust the hours, review the server's totals, issue; the simulated SII accepts it and it is marked as paid](docs/demo.gif)

| | | |
|---|---|---|
| <img src="docs/screenshots/02-timesheet-week.png" alt="A contractor's week: hours per project and day, with totals" width="260"> | <img src="docs/screenshots/03-home-manager.png" alt="A manager's home page: weeks to approve and approved hours not yet invoiced" width="260"> | <img src="docs/screenshots/05-invoice-wizard-hours.png" alt="Invoice wizard, hours step: one line per contractor and project, rates in UF" width="260"> |
| <img src="docs/screenshots/07-invoice-detail.png" alt="An invoice: client, UF snapshot, lines, totals and the simulated SII's answer" width="260"> | <img src="docs/screenshots/08-invoice-pdf.png" alt="The invoice PDF, watermarked as simulated" width="260"> | <img src="docs/screenshots/09-admin-tax.png" alt="Admin: IVA and retention rates with their validity, and recent UF values" width="260"> |

More in [docs/screenshots](docs/screenshots): the login page, a week under review, the wizard's review step, the invoice in English and the home page on a phone.

## Architecture

```mermaid
flowchart LR
    browser["Browser<br/>Angular 22 + Material<br/>one build per language"]
    subgraph web["web · nginx"]
        static["/es/ and /en/<br/>static builds"]
        proxy["/api proxy"]
    end
    subgraph api["api · Spring Boot 4, Java 25"]
        direction TB
        rest["REST /api/v1<br/>auth · timesheets · invoices<br/>dashboard · PDF"]
        uf["UfService<br/>daily cache"]
        port["SiiDteGateway<br/>(port)"]
        mock["MockSiiDteGateway<br/>simulated answers"]
        poll["SiiStatusPoller"]
        rest --> uf
        rest --> port
        poll --> port
        port -.-> mock
    end
    db[("PostgreSQL 18<br/>Flyway migrations")]
    cmf["CMF API /<br/>mindicador.cl"]

    browser --> static
    browser -- "JSON + JWT" --> proxy --> rest
    api --> db
    uf -- "UF of the day" --> cmf
```

The API checks every request twice: URL rules and `@PreAuthorize` for the role, then ownership in the service (a contractor reaches only their own weeks, a manager only their projects). Money and dates follow the rules in [Chilean business rules](#chilean-business-rules); no real DTE ever leaves the system.

## How to run

There are two ways. Both end at the same login page with the [demo accounts](#demo-accounts) below.

| | What you need | Best for |
|---|---|---|
| [A. Docker Compose](#a-docker-compose-one-command) | Docker with the Compose plugin | Trying the app; the closest setup to production |
| [B. Dev mode](#b-dev-mode-hot-reload) | JDK 25, Node 24, PostgreSQL (local or in Docker) | Working on the code |

### A. Docker Compose (one command)

```bash
docker compose up --build
```

The first build takes a few minutes, because it downloads Maven and npm dependencies inside the images. Then open **http://localhost:8080**. You land on `/es/` or `/en/` depending on your browser's language, and the language menu switches between them.

| URL | What |
|---|---|
| http://localhost:8080/es/ · /en/ | The app in Spanish (es-CL) and English |
| http://localhost:8080/api/docs | Swagger UI. Sign in with `POST /api/v1/auth/login`, then paste the `accessToken` into **Authorize** |
| http://localhost:8080/api/v1/meta | API metadata (version, demo mode) |

Stop with `Ctrl+C`. To also wipe the database, run `docker compose down -v`. The next start then recreates the tables and demo users.

Optional settings go in a `.env` file next to `docker-compose.yml` (copy [`.env.example`](.env.example)):

- `WEB_PORT` and `DB_PORT` change the published ports if 8080 or 5432 are taken.
- `JWT_PRIVATE_KEY` and `JWT_PUBLIC_KEY` set fixed signing keys, so sessions survive an API restart.

Installing Docker on Ubuntu, if you don't have it:

```bash
sudo apt install docker.io docker-compose-v2
sudo usermod -aG docker $USER     # then log out and back in
```

### B. Dev mode (hot reload)

Prerequisites:

- **JDK 25** on your `PATH` (or `JAVA_HOME` set). Maven isn't needed; the `./mvnw` wrapper downloads it.
- **Node 24.** With nvm, run `nvm install` and `nvm use` in the repository root, which read `.nvmrc`.
- **PostgreSQL** with a `consultores` database and user (password `consultores`). Pick one:
  ```bash
  # In Docker: only the database service from docker-compose.yml
  docker compose up -d db

  # Or a local install (Ubuntu)
  sudo apt install postgresql
  sudo -u postgres psql -c "CREATE USER consultores PASSWORD 'consultores';" \
                        -c "CREATE DATABASE consultores OWNER consultores;"
  ```

**1. API**, in its own terminal:

```bash
cd backend
SPRING_PROFILES_ACTIVE=demo ./mvnw spring-boot:run
```

It serves on http://localhost:8080. On first start Flyway creates the tables, and the `demo` profile adds the demo users; without that profile no users are created. To use a different database, set `DB_URL`, `DB_USER` and `DB_PASSWORD` (the defaults are `jdbc:postgresql://localhost:5432/consultores`, `consultores` and `consultores`).

**2. Front end**, in a second terminal:

```bash
cd frontend
npm ci              # first time only
npm start           # Spanish, http://localhost:4200
npm run start:en    # or English
```

The dev server forwards `/api` to the API on port 8080. It builds only one language at a time, so the language menu's link to the other language works only in the Docker setup.

### Troubleshooting

- **Port 8080 or 5432 already in use:** set `WEB_PORT` or `DB_PORT` in `.env` (Docker), or stop the other program.
- **The footer says "API no disponible":** the API isn't running or can't be reached. In dev mode, check terminal 1.
- **Signed out after restarting the API:** expected when no JWT keys are configured. See `.env.example` for how to generate a stable pair.
- **`ng` complains about the Node.js version:** run `nvm use` in the repository root.

## Demo accounts

The `demo` profile (on by default in Docker Compose; set `SPRING_PROFILES_ACTIVE=demo` in dev mode) seeds these users. Every password is `demo1234`, and the login page offers them as one-click buttons.

| Email | Role |
|---|---|
| admin@demo.cl | Administrator |
| manager@demo.cl | Project manager |
| contractor@demo.cl | Contractor (bills with facturas) |
| contractor.boleta@demo.cl | Contractor (bills with boletas de honorarios) |

The seed also adds four clients (one of which the simulated SII always rejects), four projects managed by `manager@demo.cl`, an approved week three weeks back and a submitted week last week, dated from the day the database is created. The current week is left empty for you to fill in.

**A two-minute tour:** sign in as María (`contractor@demo.cl`) and log this week's hours under *Mis horas*. Type `7,5` or `7:30`, move with the arrow keys, and submit. Then sign in as Rodrigo (`manager@demo.cl`), open *Aprobaciones* and reject one project with a comment. Back as María, the comment shows above the grid and the week can be edited again.

**Invoicing:** as Rodrigo, open *Facturas → Nueva factura*, pick *Fintech Demo SpA* and go through the four steps. The approved week bills María (rate in CLP) and Felipe (rate in UF) on one invoice. After *Emitir*, the simulated SII answers within a few seconds and the invoice can be marked as paid. An invoice for *Comercial Rechazo Demo Ltda.* is always rejected; void it to free its hours. María then finds both under *Mis documentos*.

## Chilean business rules

- **RUT:** the check digit is validated on both sides with the same rules. The front end uses the `<ngx-chile-rut>` input from the `ngx-chile` library; the back end uses a `Rut` value object and a `@ValidRut` constraint. Both test suites run the shared cases in [`test-vectors/rut.json`](test-vectors/rut.json).
- **CLP and UF:** pesos are whole numbers, displayed as `$1.234.567` (es-CL) or `$1,234,567` (en). UF amounts are displayed as `UF 12,50`. Each day's UF value comes from CMF or mindicador.cl and is cached in the database; see `.env.example`. **The demo profile seeds synthetic UF values for 2026–2027, marked "DEMO" in the API and the UI. They are not official figures.**
- **Taxes:** IVA (19%) and the boleta de honorarios retention are rows in `tax_rate` with validity dates, seeded with the Ley 21.133 schedule: 14.5% in 2025, 15.25% in 2026, 16% in 2027 and 17% from 2028. The rate is chosen by date, and a database constraint refuses overlapping periods.
- **Invoice math:** `InvoiceCalculator` is a pure function. A factura adds IVA to the neto. A boleta has no IVA: the client withholds the retention and pays the contractor the líquido. CLP lines are rounded to whole pesos, and each tax is rounded once, on the subtotal.

## How sign-in works

- `POST /api/v1/auth/login` returns a 15-minute RS256 access token in the body. The front end keeps it in memory only.
- The refresh token is a random value sent only as an `HttpOnly; Secure; SameSite=Strict` cookie scoped to `/api/v1/auth`. The database stores only its SHA-256 hash.
- Every refresh rotates the cookie. If an already-used refresh token comes back, the API treats it as stolen and revokes that whole login session.
- Roles (`ADMIN`, `MANAGER`, `CONTRACTOR`) travel in the token's `roles` claim. The API checks them with URL rules and `@PreAuthorize`. The Angular routes check them with `CanMatch` guards, so a role never downloads code for pages it can't open.
- Every error is an RFC 9457 problem with a stable `code` (for example `auth.invalid-credentials`), which the UI translates.

## How timesheets work

- One timesheet per contractor and week (Monday to Sunday). Hours go in quarter-hour steps, at most 24 per day across projects, only on projects the contractor is assigned to.
- Submitting sends each project's hours to that project's manager. The week is approved when every manager approves, and goes back to the contractor as soon as one rejects, always with a comment.
- The grid saves itself shortly after you stop typing. If you edit the same week in two tabs, the second save gets a 409 and reloads instead of overwriting the first (`@Version` optimistic locking).
- Contractors only ever reach their own weeks; the API takes the contractor from the token, never from the URL. A manager asking for a review on someone else's project gets a 404.

## How invoicing works

- An invoice goes from the firm to one client for a period. It may cover several contractors: one line per contractor and project, built from hours in fully **approved** weeks that no invoice in force has billed yet. Hours can be lowered (not raised) and rates changed per line; rates are expressed in the invoice's currency, converting a contractor's CLP or UF rate at the UF value of the day.
- The wizard's figures are a preview. The review step shows the server's calculation, and issuing stores a snapshot: UF value and date, tax percent and every total. Later rate or UF changes never alter an issued invoice.
- An hour is billed at most once: a unique index on `invoice_line_entry.time_entry_id` makes a second invoice for the same hours fail with a 409, even when both are issued at the same moment. Voiding an invoice frees its hours.
- **SII is simulated.** `MockSiiDteGateway` behind the `SiiDteGateway` port answers after a few seconds (`SII_MOCK_DELAY`) and rejects the receiver RUTs listed in `app.sii.mock.reject-ruts`. Every such answer carries a *SIMULADO* badge in the UI. **No real DTE is ever issued.**
- Only an invoice SII accepted can be marked as paid; only an issued, unpaid one can be voided.
- **PDF:** *Descargar PDF* on the invoice page (`GET /api/v1/invoices/{id}/pdf?lang=es|en`, built with OpenPDF) prints it in the page's language. Every page is watermarked *SIMULADO · SIN VALIDEZ TRIBUTARIA* and says it is not a DTE. The issuing firm comes from `ISSUER_NAME` and `ISSUER_RUT` and defaults to a fictional demo firm.
- Managers invoice and see only hours and invoices of projects they lead (others answer 404); admins see everything. Contractors see the invoices that include their hours, with only their own lines.
- Admins add IVA and retention rates under *Impuestos y UF*. A new rate ends the open-ended rate of the same kind on its first day; rates not yet in force can be deleted.

## Tests and other tasks

| Task | Command |
|---|---|
| Backend tests (Testcontainers needs Docker) | `cd backend && ./mvnw verify` |
| Frontend unit tests | `cd frontend && npm test` |
| Browser tests: axe (WCAG 2.2 AA) on every main page in both languages, plus the invoicing flow | start the stack with `docker compose up`, then `cd frontend && npx playwright install chromium && npm run e2e` (another URL: `E2E_BASE_URL`) |
| Lint and format (in `frontend/`) | `npm run lint` · `npm run format` |
| Update the translation source after changing UI text (in `frontend/`) | `npm run i18n:extract`, then translate the new units in `projects/app/src/locale/messages.en.xlf` |
| Production build of both languages | `cd frontend && npm run build` (output in `dist/app/browser/es` and `/en`) |

## Layout

```
backend/    Spring Boot API (Flyway migrations in src/main/resources/db)
frontend/   Angular workspace
  projects/app/        the application
  projects/ngx-chile/  reusable library: RUT, CLP and UF helpers (phase 2)
  e2e/                 Playwright + axe browser tests
docs/       the README's screenshots and demo GIF
docker-compose.yml     db + api + web (nginx)
```
