# Consultores — Contractor Time & Invoice Tracker (Chile)

A full-stack portfolio project: Angular + Spring Boot. Contractors log hours, managers approve them, and the app issues invoices that follow Chilean rules. The CRUD is ordinary. The value is in the patterns and the local business rules, which recruiters at Chilean banks, fintechs and consultancies will recognize.

**One-command start:** `docker compose up --build` → http://localhost:8080 (seeded demo users for each role).

---

## 1. What the project shows

| Area | What it demonstrates |
|---|---|
| Angular | Signals-based state, a typed reactive-forms wizard, role-based functional guards, lazy-loaded routes, ES/EN i18n, WCAG 2.2 AA accessibility |
| Reusable library | `ngx-chile`: the `<ngx-chile-rut>` input component, RUT validator, CLP and UF pipes. Built as a separate Angular library that could be published to npm |
| Chilean rules | RUT check digit, CLP with no decimals, UF amounts, 19% IVA on facturas, boleta de honorarios with a yearly retention rate stored as data |
| Java / Spring | Spring Boot, Spring Security with JWT, Flyway, JPA, Bean Validation (`@ValidRut`), ProblemDetail errors, OpenAPI |
| Quality | Testcontainers (real Postgres), Vitest, Playwright + axe, GitHub Actions CI |
| Ops | Docker Compose (db + api + web), health checks, demo seed data |

---

## 2. Stack

- **Front end:** Angular 22 on Node 24 (standalone components, zoneless, signals, new control flow, Vitest), **Angular Material 3**, `@angular/localize` (es-CL is the source locale, en is the translation), angular-eslint with the template accessibility rules.
- **Back end:** Java 25 (LTS), Spring Boot 4, Spring Web, Spring Data JPA, Spring Security with the OAuth2 Resource Server (self-issued JWTs through `NimbusJwtEncoder`, no third-party JWT library), Flyway, PostgreSQL 18, springdoc-openapi.
- **Build:** Maven (wrapper) and npm workspaces. The Angular app and the `ngx-chile` library live in one Angular workspace.
- **Tests:** JUnit 5, AssertJ, Testcontainers, Spring Security Test, ArchUnit (optional); Vitest for Angular unit tests; Playwright + `@axe-core/playwright` for e2e and accessibility.

### Repository layout
```
consultores/
├── backend/                 Spring Boot (Maven)
│   └── src/main/resources/db/migration/   Flyway V1__… V2__…
├── frontend/                Angular workspace
│   ├── projects/app/        the application
│   └── projects/ngx-chile/  reusable library (RUT, CLP, UF)
├── e2e/                     Playwright
├── docker-compose.yml
└── .github/workflows/ci.yml
```

---

## 3. Domain model

```
User ── role: ADMIN | MANAGER | CONTRACTOR
Contractor (1:1 User) ── rut, nombre, documentType: FACTURA | BOLETA_HONORARIOS, hourlyRate (CLP or UF)
Client ── rut, razonSocial, giro, direccion, comuna
Project ── client, name, manager, defaultRate, active
TimeEntry ── contractor, project, date, hours (0.25 steps), description
Timesheet ── contractor, weekStart, status: DRAFT → SUBMITTED → APPROVED | REJECTED (with comment)
Invoice ── number, client, period, documentType, currency (CLP | UF), ufValue + ufDate (snapshot),
           lines[] (one per project × contractor), neto, iva, retencion, total, liquido,
           status: ISSUED | PAID | VOID, mock SII status: ENVIADO | ACEPTADO | RECHAZADO
TaxRate ── kind: IVA | RETENCION_HONORARIOS, rate, validFrom, validTo (nullable)
UfValue ── date, value (cache of daily UF values)
```

---

## 4. Chilean business rules

### 4.1 RUT
- Format `12.345.678-5`. The check digit uses modulo 11: multiply the digits from right to left by 2,3,4,5,6,7,2,3,… and add them up; `dv = 11 − (sum mod 11)`. A result of 11 gives `0` and 10 gives `K`.
- Store it normalized (`12345678-5`, uppercase K). Show it formatted.
- **Front end (`ngx-chile`):**
  - `rutValidator(): ValidatorFn`. Its error keys are `rutFormat` and `rutCheckDigit`, so the message can say which part is wrong.
  - **`<ngx-chile-rut>`**, the RUT input component (class `NgxChileRut`, selector `ngx-chile-rut`). It is a `ControlValueAccessor`, so it works with `formControlName` and `[formControl]`. It also implements `MatFormFieldControl`, so it sits inside `<mat-form-field>` with a label, hint and error like any Material input. It formats while the user types, keeps the caret where it belongs, emits the normalized value to the model, and accepts pasted text with or without dots. It applies `rutValidator` itself, so a form gets RUT validation just by using the component.
    ```html
    <mat-form-field>
      <mat-label>RUT</mat-label>
      <ngx-chile-rut formControlName="rut" />
      <mat-hint>12.345.678-5</mat-hint>
    </mat-form-field>
    ```
  - The library's selector prefix changes from `cl` to `ngx-chile` (in `angular.json` and the library's ESLint config) in phase 2, so every component it exports starts with `ngx-chile-`.
  - `RutPipe` formats RUTs for display.
- **Back end:** a `Rut` value object (a record, normalized in its constructor), a `@ValidRut` Bean Validation constraint (not `@Rut`, which would clash with the record's name), and a JPA `AttributeConverter`.
- Both sides run the **same test vectors** from one shared JSON file, including `K` and `0` check digits, too-short input and leading zeros.

### 4.2 CLP and UF
- CLP has no decimals. Use `long` (or `BigDecimal` with scale 0) on the back end and round with `HALF_UP` at defined points only. Display `$1.234.567` through the `es-CL` locale.
- UF is shown as `UF 12,50` in Spanish and `UF 12.50` in English, with 2 to 4 decimals stored as `BigDecimal(…, 4)`.
- An invoice priced in UF keeps a **snapshot of the UF value and its date**. The CLP totals are computed from that snapshot, so a reissued PDF never changes.
- **UF source:** a `UfRateProvider` interface. The default uses the CMF Chile API (an API key goes in an environment variable). A fallback uses mindicador.cl. The daily value is cached in `uf_value`. The demo seed includes UF values so the app also works offline.

### 4.3 Invoice math
Each invoice has one document type, and the two types never mix:

| | Factura (afecta) | Boleta de honorarios |
|---|---|---|
| Base | Neto = Σ lines | Bruto = Σ lines |
| Tax | IVA = round(neto × IVA rate) | Retención = round(bruto × retention rate) |
| Result | Total = neto + IVA | Líquido = bruto − retención (the client pays the retención to SII) |
| IVA | yes | **no**, boletas de honorarios are exempt |

- The rates come from `tax_rate`, chosen by the **issue date** (`validFrom ≤ date < validTo`). Nothing is hard-coded. An ADMIN-only settings screen lists rates and adds new ones, and its validation forbids overlapping periods.
- Seed the retention schedule set by Ley 21.133 (for example 13.75% in 2024, 14.5% in 2025, 15.25% in 2026, rising to 17%). **Check the figures against SII before seeding**, because the schedule has been changed before.
- Rounding happens once per tax amount, on the total rather than per line, matching SII practice. Unit tests cover the edge cases.
- All of this lives in a single `InvoiceCalculator` domain service, a pure function with no Spring dependency. It is the most heavily tested class in the project.

---

## 5. Back end (Spring Boot)

- **Packages by feature:** `auth`, `contractor`, `client`, `project`, `timesheet`, `invoice`, `tax`, `uf`, `shared`. ArchUnit rules keep the domain free of web and persistence imports.
- **Security**
  - `POST /api/auth/login` returns a short-lived access JWT (15 min) in the response body and a refresh token in an `HttpOnly; Secure; SameSite=Strict` cookie. Refresh tokens are stored hashed and rotated on every use.
  - Tokens are signed with RS256. Dev keys are generated on first start; in prod they come from an environment variable.
  - The access token carries a `roles` claim, mapped to `GrantedAuthority`.
  - Authorization is checked in two places: URL rules in the `SecurityFilterChain` and `@PreAuthorize` on services. Ownership is enforced as well: a contractor sees only their own data, and a manager sees only their projects.
  - Passwords are hashed with BCrypt (Argon2 is optional).
- **API:** REST under `/api/v1`. Errors use `ProblemDetail` (RFC 9457) with field errors whose keys the front end can translate. Lists are paginated. Optimistic locking (`@Version`) applies to timesheets and invoices.
- **Flyway:** `V1__schema.sql`, `V2__tax_rates.sql` (seed), `V3__demo_data.sql` (only under the `demo` profile, from a separate location). Hibernate runs with `ddl-auto=validate`.
- **SII (mock only):** a `SiiDteGateway` port with one adapter, `MockSiiDteGateway`. When an invoice is issued it is "sent": the mock returns a simulated folio and track ID, a configurable delay, and either *aceptado* or *rechazado* (for example, a test RUT that always gets rejected). The invoice stores the response, and the UI shows a **SIMULADO** badge. A real integration would only need a new adapter. The README says plainly that no real DTE is issued.
- **Invoice PDF:** OpenPDF or Thymeleaf + Flying Saucer. A bilingual layout shows RUTs, CLP and UF. This is optional and comes in phase 5.
- **Observability:** Actuator health and info, structured JSON logs.

### Tests
- `InvoiceCalculatorTest` is parameterized and covers IVA, retention by year and UF conversion.
- `RutTest` uses the shared vectors.
- Repository and integration tests run against `@Testcontainers` with `PostgreSQLContainer` and `@ServiceConnection`, so the Flyway migrations run against real Postgres.
- Security tests check that each role reaches only its own endpoints (403 and 401 cases) and that ownership rules hold.
- UF provider tests use WireMock.

---

## 6. Front end (Angular)

### 6.1 State: signals
- Services expose stores built on `signal()`, `computed()` and `linkedSignal()`, and load data with `resource()` / `httpResource()`. The project does not use NgRx; the README explains why, in one paragraph.
- `AuthStore` holds `user`, `roles` (a computed signal) and `isAuthenticated`. The access token stays in memory only. A functional interceptor attaches the token and runs a single-flight refresh after a 401.
- `TimesheetStore` holds the week, its entries and computed totals per day and per project, with optimistic updates.

### 6.2 Routing, guards and lazy loading
```
/login            public
/                 any signed-in role  (dashboard)
/profile          CONTRACTOR
/timesheets/**    CONTRACTOR        (lazy loadChildren)
/documents        CONTRACTOR        (my facturas and boletas, read only)
/approvals/**     MANAGER
/invoices/**      MANAGER, ADMIN    (the wizard lives here)
/admin/**         ADMIN             (clients, contractors, projects, tax rates and UF)
```
- `roleGuard(...roles)` is a `CanMatchFn` factory, so the code for a forbidden route is never even downloaded. `authGuard` redirects to `/login?returnUrl=…`.
- Each feature is a lazy route with its own providers. Heavy widgets load through `@defer`.

### 6.3 Screens
16 routed pages and about 5 dialogs. Angular Material 3, in a business style with a blue palette.

**Layout.** A toolbar holds the brand, the language menu (ES/EN, staying on the same page) and the user menu (profile, logout). A side menu shows only the links the role may use and collapses behind ☰ on phones. A footer shows the API version. Content is capped at about 1150 px wide.

| # | Page | Route | Role | Contents |
|---|---|---|---|---|
| 1 | Login | `/login` | public | Email and password; a "Cuentas demo" panel signs in as any role with one click |
| 2 | Inicio | `/` | all | Cards per role. Contractor: hours this week, weeks awaiting approval, last invoice. Manager: weeks to approve, uninvoiced hours in CLP. Admin: today's UF, IVA and retention rates in force |
| 3 | 404 / 403 | `**`, `/forbidden` | all | Not found, and no access |
| 4 | Mis horas | `/timesheets` | contractor | List of weeks with status chips: Borrador, Enviada, Aprobada, Rechazada |
| 5 | Semana | `/timesheets/:week` | contractor | Keyboard-editable grid (projects × days) with row and column totals; save and submit; a rejection comment is shown above the grid |
| 6 | Mis documentos | `/documents` | contractor | Read-only list of facturas and boletas issued for the contractor |
| 7 | Perfil | `/profile` | contractor | RUT (`<ngx-chile-rut>`), factura or boleta, rate in CLP or UF |
| 8 | Aprobaciones | `/approvals` | manager | Queue of submitted weeks on the manager's projects |
| 9 | Revisión de semana | `/approvals/:id` | manager | The week grid, read only, with Aprobar and Rechazar (reject needs a comment) |
| 10 | Facturas | `/invoices` | manager, admin | Filter by client, status and period; document-type chip; SIMULADO badge with the mock SII status |
| 11 | Nueva factura | `/invoices/new` | manager, admin | The 4-step wizard (§6.4) |
| 12 | Detalle de factura | `/invoices/:id` | manager, admin | Lines, totals, UF snapshot, mock SII folio and status, PDF, mark as paid or void |
| 13 | Clientes | `/admin/clients` | admin | Table plus create and edit dialog: RUT, razón social, giro, dirección, comuna |
| 14 | Consultores | `/admin/contractors` | admin | Contractors with their user accounts and roles |
| 15 | Proyectos | `/admin/projects` | admin | Client, manager (who approves its hours), assigned contractors, active. The hourly rate belongs to the contractor, not the project |
| 16 | Impuestos y UF | `/admin/tax` | admin | IVA and retention rates with validity dates; "Agregar tasa" dialog that rejects overlapping periods; recent UF values |

Dialogs: client, contractor, project, tax rate, and the reject comment.

The week grid (5) and the invoice wizard (11) carry most of the demo. The other pages are standard list and form screens.

### 6.4 Invoice wizard (typed reactive forms)
Strongly typed `FormGroup<…>` built with `NonNullableFormBuilder`. There is one form group per step, and the steps sit inside a parent group:
1. **Cliente y período:** pick the client (its RUT is shown formatted) and the date range.
2. **Documento:** factura or boleta, currency CLP or UF, the UF date. The UF value is fetched and shown. (This step comes before the hours since 2026-12-15: line rates are shown in the invoice's currency, so the currency must be known first.)
3. **Horas:** the approved, not-yet-invoiced hours, one line per contractor and project, in a `FormArray`. Text, hours (down only) and rates can be edited per line.
4. **Revisión:** a computed summary with neto/IVA/total or bruto/retención/líquido. The front end only previews these figures; the server's calculation is authoritative, and the confirm step shows the server's numbers.
- Validators: cross-field checks (the period start must be before its end, at least one line), quarter hours, hours up to those approved. A debounced check warns, without blocking, when the period overlaps an earlier invoice.
- An unsaved-changes `CanDeactivateFn`. The draft is kept in `sessionStorage` so a page reload doesn't lose it.

### 6.5 i18n (ES/EN)
- `@angular/localize`: the source language is **es-CL**, with translations into `en`. Both locales are built and served under `/es/` and `/en/` by nginx, and the language toggle switches between them.
- Run `registerLocaleData` for es-CL, so dates, numbers and CLP format correctly. Error messages from the server are translated through the ProblemDetail field keys.
- CI fails if a message ID has no translation (`ng extract-i18n` is run and compared against the committed file).

### 6.6 Accessibility (WCAG 2.2 AA)
- Every input has a label. Errors are linked through `aria-describedby` and announced on submit. The wizard uses a `<nav>` with `aria-current="step"`, and focus moves to the step heading.
- Running totals are announced in an `aria-live="polite"` region. The time grid is a real `<table>` that can be edited from the keyboard. Visible focus, colour contrast and `prefers-reduced-motion` are all checked.
- The `ngx-chile-rut` component announces its formatting rule in the hint text and never blocks paste.
- Playwright + axe runs on every main page in both languages, and CI fails on serious violations.

### 6.7 The `ngx-chile` library
`<ngx-chile-rut>` (`NgxChileRut`), `rutValidator`, `RutPipe`, `ClpPipe`, `UfPipe`, and the plain functions behind them (`checkRut`, `formatRut`, `formatClp`, `formatUf`…). The library has its own README and tests. (`provideChileLocale()` was dropped: Angular's localized builds already load the locale data.) Publishing it to npm is optional but makes a good talking point.

---

## 7. Docker Compose
```yaml
services:
  db:   postgres:18-alpine, with a healthcheck and a named volume
  api:  backend (multi-stage Dockerfile: Maven build → a distroless or Temurin JRE image), SPRING_PROFILES_ACTIVE=demo, depends_on db healthy
  web:  frontend (multi-stage: node build → nginx), serves /es and /en, proxies /api to api
```
- Optional `mailpit` for "invoice sent" emails.
- A `.env.example` holds the CMF key and JWT settings. The app runs without a CMF key, using the seeded UF values.
- Demo logins are listed in the README (`admin@demo.cl`, `manager@demo.cl`, `contractor@demo.cl`): one contractor who bills with facturas and one who bills with boletas.

---

## 8. Phases

| # | Phase | Done when |
|---|---|---|
| 0 | Skeleton | Monorepo, Compose up with an empty API and Angular shell, CI green |
| 1 | Auth | Login, JWT and refresh, role guards, seeded users, security tests |
| 2 | Chilean core | `Rut`/`@Rut` and `ngx-chile` (including `<ngx-chile-rut>`) with shared vectors; `tax_rate` and `InvoiceCalculator` with full tests; UF provider and cache |
| 3 | Time tracking | Clients, projects, weekly timesheet grid (signals), submit, approve and reject flow |
| 4 | Invoicing | The wizard, server-side issuing, the mock SII submission and its status, invoice list and detail, tax-rate admin screen |
| 5 | Polish | ES/EN complete, axe clean, PDF, README with screenshots and an architecture diagram, short demo GIF |
| 6 | Public deploy | Hosted demo with a database that resets every night, a demo-mode banner, HTTPS, and the link in the README |

Phase 2 comes before the CRUD on purpose: the local business rules are what set the project apart, so they should be solid and well tested first.

---

## 9. README talking points (for recruiters)
- "Run `docker compose up`, log in as the manager, issue a boleta de honorarios: the retention comes from the rate in force on the issue date, which an admin can update when SII changes it."
- A short "Decisions" section: signals instead of NgRx, compile-time i18n, self-issued JWTs through Spring's own encoder, money stored as integer CLP, UF snapshots kept on each invoice.

## 10. Decisions (2026-12-14)
- **UI kit:** Angular Material.
- **SII electronic invoicing:** out of scope. A mock gateway (`SiiDteGateway` / `MockSiiDteGateway`) keeps the call in the invoicing flow so the seam is visible. See §5.
- **RUT input:** an Angular component named `ngx-chile-rut` (class `NgxChileRut`) in the `ngx-chile` library, rather than a directive on a plain `<input>`. See §4.1.
- **Screens:** 16 pages and about 5 dialogs, as listed in §6.3.
- **Public deployment:** yes, in phase 6. The code is ready for it already: all configuration comes from environment variables (`PORT`, `DB_URL`, `API_UPSTREAM`), nginx serves one origin and proxies `/api`, the containers run as non-root, and readiness and liveness probes are in place. Choose the host when phase 6 starts.

### Decisions (2026-12-15, phase 4)
- **An invoice is from the firm to the client** and may cover several contractors' hours. Its document type is chosen in the wizard, not taken from a contractor's profile.
- **Rates** stay on the contractor. A line's rate is converted into the invoice's currency at the UF value of the day, and can be edited.
- **Line text** is derived from project, contractor and dates, and is editable; time entries keep no description.
- **Inactive clients** can still be invoiced for approved hours.
- **Managers** invoice only hours of projects they lead and see only invoices made entirely of those; admins see all.

### Decisions (2026-12-15, phase 5)
- **Invoice PDF:** OpenPDF, rendered on the server in the language the user has the app in (`?lang=es|en`). It is deliberately unmistakable as a demo: "(simulada)" in the title, a diagonal *SIMULADO · SIN VALIDEZ TRIBUTARIA* watermark on every page, a footer saying it is not a DTE, and no SII stamp or barcode.
- **Issuer:** the firm on the PDF comes from `ISSUER_NAME` and `ISSUER_RUT`, defaulting to a fictional demo firm.
- **Browser tests** run in the `compose` CI job, against the same images that get deployed.

## 11. Phase 0 status: done
- The backend (Spring Boot 4.2, Java 25) has `GET /api/v1/meta`, actuator health with probes, Swagger UI at `/api/docs`, a Flyway baseline and a `demo` profile with its own migration folder. Its full-context test runs against Postgres through Testcontainers and is skipped when Docker is not available.
- The frontend (Angular 22) has the Material shell: skip link, toolbar, language menu and a footer showing the API version. Home and 404 pages are lazy loaded. Production builds are localized and output `/es/` and `/en/`. The workspace includes the `ngx-chile` library stub and ESLint with the accessibility rules.
- Docker Compose runs db, api and web: nginx serves both locales, sends `/` to the browser's preferred language and proxies `/api`.
- GitHub Actions has 3 jobs: backend `verify`, frontend (format, lint, test, i18n drift, build), and a smoke test of the full stack through Compose.

## 12. Phase 1 status: done
- **Backend:**
  - Flyway `V2__users_and_auth.sql` creates `app_user` and `refresh_token`. The demo seed `V1000__demo_users.sql` adds 4 users with password `demo1234`.
  - Spring Security issues and checks its own RS256 tokens (`NimbusJwtEncoder`/`NimbusJwtDecoder`). Keys come from PEM environment variables; without them, a temporary pair is generated at startup.
  - Endpoints: `POST /api/v1/auth/login|refresh|logout`, `GET /api/v1/auth/me`, and the admin-only `GET /api/v1/admin/users`.
  - Refresh tokens: opaque, stored as SHA-256 hashes, rotated on every use, with reuse detection that revokes the session. They travel only in an HttpOnly, SameSite=Strict cookie scoped to `/api/v1/auth`.
  - Errors: 401 and 403 responses, validation errors and login failures are all RFC 9457 problems with a stable `code`.
  - `/api/v1/meta` now reports `demo: true|false`.
- **Front end:**
  - `AuthStore` (signals): the access token stays in memory, one refresh is shared by concurrent callers, and the session is restored from the cookie before the first route guard runs.
  - `authInterceptor` refreshes once after a 401 and retries.
  - Guards: `authGuard`, `roleGuard(...)` and `guestGuard`, all `CanMatch`.
  - Pages: the login page (typed form, translated errors, one-click demo accounts, protection against open redirects), the app layout (Material side menu filtered by role, responsive, user menu, ES/EN), the dashboard with cards per role, the 403 page, and lazy placeholder routes for the areas that come in phases 3 and 4.
  - The initial bundle is 345 kB (93 kB over the wire).
- **Tests:**
  - Backend: 24, of which 20 run without Docker (security rules with real signed tokens, rotation and reuse logic, PEM parsing). The 4 Testcontainers tests cover the full flow against Postgres.
  - Front end: 24 unit tests (store, interceptor, guards, login, layout).
  - The CI Compose smoke test now also signs in through nginx.
- **Checked by hand against PostgreSQL 18:** the migrations and the demo seed apply, Hibernate schema validation passes, and curl confirmed login (wrong password and unknown e-mail give the same 401), `/me`, 403 for the wrong role, refresh rotation, reuse detection that revokes the session, and logout.
- **Not yet run anywhere:** Docker Compose and the Testcontainers tests, which need Docker. CI will run them.

## 13. Phase 2 status: done
- **RUT:** `test-vectors/rut.json` has 29 cases, generated and cross-checked with two independent check-digit implementations. The back end (`RutTest`) and the library (`rut.spec.ts`) both run them.
  - Back end: `Rut` record (parse, `check` that tells a format error from a check-digit error, `normalized`, `formatted`), `@ValidRut`, `RutConverter`.
  - Library: `checkRut`, `rutValidator()` (error keys `rutFormat` and `rutCheckDigit`), `RutPipe` and the `<ngx-chile-rut>` component. The component is a ControlValueAccessor and a MatFormFieldControl: it formats while you type, keeps the caret in place, accepts pasted RUTs, adds its own validator, and works with the form field's label, hint, `aria-invalid` and disabled state.
- **CLP and UF:** `ClpPipe` (no decimals; es-CL puts the sign after the symbol, as in `$-15.000`) and `UfPipe` (`UF 12,50`, 2–4 decimals).
- **Tax rates:** `V3__tax_rates.sql` creates the table and an exclusion constraint (`btree_gist`) that rejects overlapping periods. It is seeded with IVA 19% and the Ley 21.133 retention schedule from 2019 to 2028+, checked against SII and the Ministerio de Previsión Social. `TaxRateService.percentOn(kind, date)` reads it, and `GET /api/v1/tax-rates` lists it.
- **`InvoiceCalculator`:** pure Java, covered by 14 tests (factura and boleta, CLP and UF, each year's retention, half-up rounding, rounding on the subtotal, validation).
- **UF:** two providers behind `UfRateProvider`: `CmfUfProvider` (needs `CMF_API_KEY`) and `MindicadorUfProvider`. `UfService` keeps a `uf_value` cache, falls back to DEMO values, and after a failure stops asking the providers for 10 minutes. Endpoints: `GET /api/v1/uf/{date}` and `GET /api/v1/indicators` (today's UF, IVA and retention). The demo seed `V1001` adds synthetic values for 2026–2027, labelled DEMO.
- **UI:** the dashboard has an "Indicadores de hoy" card with the UF value (and a "valor de demostración" note for demo values), both rates, and a worked boleta example, in ES and EN.
- **Tests:** back end 86 passing plus 8 Testcontainers tests that CI runs. Front end 26 app tests and 45 library tests.
- **Checked by hand against PostgreSQL 18:** the 6 migrations apply; with mindicador unreachable the API falls back to DEMO and the next call takes 22 ms; the retention changes on January 1st; an unknown date returns a 404 with code `uf.unavailable`; the overlap constraint rejects a conflicting rate. This run also found and fixed a missing dependency (`spring-boot-starter-restclient`, which is a separate module in Boot 4).
- **Not verified:** the live CMF and mindicador responses. mindicador.cl was unreachable from this machine and CMF needs a key, so the parsers are tested against the documented response formats only.

## 14. Phase 3 status: done
- **Schema:** `V5` adds `client`, `contractor` (one per CONTRACTOR user: RUT, factura or boleta, hourly rate in CLP or UF), `project` (client, manager, active) and `project_contractor`. `V6` adds `timesheet` (one per contractor and ISO week; a CHECK makes `week_start` a Monday), `time_entry` (quarter-hour steps from 0 to 24, enforced by a CHECK) and `timesheet_review`. The demo seed `V1002` adds 3 clients, 2 contractor profiles, 3 projects, an approved week three weeks ago and a submitted one last week, dated relative to the day the database is created.
- **Approval model:** a submitted week opens one review per project, decided by that project's manager. The week is APPROVED when every review is approved, and REJECTED as soon as one is rejected. A rejection needs a comment, which the contractor sees above the grid. Editing a rejected week makes it a draft again, and resubmitting reopens the same reviews.
- **Rules live in `Timesheet`** (plain Java, 9 unit tests): only DRAFT or REJECTED weeks are editable; quarter hours; 24 h at most per day across projects; only assigned projects; only days of that week; no empty submit. `TimesheetService` also refuses weeks more than one week ahead.
- **Ownership:** every contractor endpoint is scoped to the signed-in user (`/api/v1/timesheets`, `/api/v1/me/contractor`); there is no contractor id in any URL. A manager reading or deciding a review of someone else's project gets a 404, not a 403.
- **Concurrency:** `@Version` on client, contractor, project and timesheet; the client sends back the version it loaded, and a stale one is a 409 `conflict.stale`. A missing one is a 400 `version.required`, except on a week's first save, which creates it. Editing a contractor's name or access (stored on `app_user`) also bumps the contractor's version. Editing hours changes only `time_entry` rows, so `Timesheet` touches its own row on every change to bump the version. Deciding a review takes a row lock on the week, so two managers approving the last two parts at the same moment cannot both leave it SUBMITTED.
- **Endpoints:** `GET/PUT /api/v1/timesheets/{monday}`, `POST …/submit`, `GET /api/v1/timesheets` (last 26 weeks), `GET /api/v1/approvals?status=pending|all`, `GET /api/v1/approvals/{id}`, `POST …/approve`, `POST …/reject`, `GET/PUT /api/v1/me/contractor`, and admin CRUD for clients, contractors (creates the login too) and projects.
- **Week grid:** `TimesheetStore` is a signals store provided by the page. Edits are optimistic: totals per row, per day and per week update as you type; a save follows 800 ms after the last edit. A failed save rolls back to the last confirmed data; a 409 loads the server's copy. Cells accept `7,5`, `7.5` and `7:30`. Arrow keys and Enter move between cells, invalid cells are red with `aria-invalid`, and each cell's label names the project and the full date.
- **Other screens:** Mis horas (list of weeks), Aprobaciones (queue with a pending/all filter), Revisión de semana (read-only hours, Aprobar, and a Rechazar dialog with a required comment), Mi perfil (`<ngx-chile-rut>`, document type; the rate is read only), and the admin Clientes, Consultores and Proyectos tables with create and edit dialogs. Duplicate RUTs and e-mails show up on the field itself.
- **Tests:** back end 98 passing plus 10 Testcontainers tests that CI runs, including `TimesheetFlowIntegrationTest` (save, two-tab conflict, submit, another manager gets 404, reject, fix, resubmit, approve). Front end 52 app tests (store, grid keyboard and rendering, reject dialog, date and hour parsing) and 45 library tests.
- **Checked by hand** against PostgreSQL 18 and in headless Chromium: all 9 migrations apply and Hibernate validates the schema. Every flow above worked through curl and through the UI: keyboard entry with `2,5` and `6:30`, autosave, the totals, reload persistence, the submit lock, the reject flow with its comment, RUT errors on the profile page, and a duplicate RUT in the client dialog. The browser check found two bugs, both fixed. RUT error messages did not refresh, because form errors are not signals and Angular 22 components only re-render on signal changes. And hours-only edits did not bump `@Version`.
- **Not done here:** the dashboard cards per role still show only the indicators card; they need invoice data from phase 4.

## 15. Phase 4 status: done
- **Schema:** `V7` adds `invoice` (snapshot of UF value and date, tax percent and every total; status ISSUED, PAID or VOID; the simulated SII's status, folio and track id), `invoice_line` (one per project and contractor, with billed hours and rate) and `invoice_line_entry` (which time entries a line bills, `time_entry_id` unique). CHECKs tie status to dates, IVA to facturas and retention to boletas. The demo seed `V1003` adds a client whose RUT (`11.111.111-1`) the simulated SII always rejects, with approved hours.
- **Issuing:** `InvoiceService` builds the lines from billable hours (fully approved weeks, not on an invoice in force), checks quarter hours and that no line bills more than was approved, takes the tax rate in force on the issue date and the UF value of the chosen date, and runs `InvoiceCalculator`. The number comes from a sequence before the document is sent, so the folio is known. A second invoice for the same hours fails on the unique index and answers 409. Voiding frees the hours; the lines keep what was billed.
- **Simulated SII:** `SiiDteGateway` port, `MockSiiDteGateway` adapter. It answers after `SII_MOCK_DELAY` (5 s by default), rejecting the RUTs in `app.sii.mock.reject-ruts`. `SiiStatusPoller` checks pending documents every 2 s from the database, so a restart forgets nothing. Paying needs SII's acceptance.
- **Endpoints:** `GET /api/v1/invoices` (paged; client, status and period filters), `GET …/{id}`, `GET …/clients`, `GET …/billable`, `GET …/overlapping`, `POST …/preview`, `POST /api/v1/invoices`, `POST …/{id}/pay`, `POST …/{id}/void`, `GET /api/v1/me/documents`, `POST` and `DELETE /api/v1/admin/tax-rates`, `GET /api/v1/uf` (recent cached values).
- **Screens:** Facturas (filters, paginator, SII status with a SIMULADO badge), Nueva factura (the 4-step wizard; draft kept in `sessionStorage` and saved on leaving the page too; unsaved-changes guard; the review shows the server's preview), Detalle de factura (client, period, UF snapshot, SII folio, track id and answer, lines and totals; it polls while SII is thinking; pay and void dialogs), Mis documentos for contractors, and Impuestos y UF for admins ("Agregar tasa" dialog, delete future rates, recent UF values).
- **Tests:** back end `InvoiceTest`, `MockSiiDteGatewayTest`, `TaxRateTest`, the role matrix in `SecurityRulesTest`, and `InvoiceFlowIntegrationTest` (Testcontainers: issue, accept, pay, stale version, ownership 404s, rejection then void, rule codes, tax-rate add and delete). Front end: invoice math, the pay/void dialog, and the wizard (lines, validators, issue, draft restore in CLP and UF).
- **Checked by hand** against PostgreSQL and in headless Chromium: the whole flow above, both languages build, and the screenshots looked right. The browser check found two wizard bugs, both fixed with tests. A restored UF draft converted untyped rates as if the invoice were in CLP (35.000 UF per hour). And a reload right after an edit could lose the last 300 ms of changes.
- **Not done here:** dashboard cards per role, and the invoice PDF (phase 5).

## 16. Phase 5 status: done
- **Leftovers from earlier phases:** the language menu no longer nests prefixes in dev (`/en/es/en/…`). The home page cards show live figures from `GET /api/v1/dashboard`: a contractor's hours this week, weeks awaiting approval and last document; a manager's weeks to approve; approved hours not yet invoiced, estimated in pesos (UF rates at today's UF), for a manager's projects or, for an admin, all of them.
- **Accessibility:** Playwright + `@axe-core/playwright` (`frontend/e2e`) check WCAG 2.2 A and AA on every main page, for each role, in both languages; serious and critical violations fail CI. The first run found one problem, fixed: the language and user buttons had accessible names that did not include their visible text (WCAG 2.5.3). The run now reports no violations of any impact.
- **Invoicing flow in the browser:** issue a boleta to the client the simulated SII rejects, download its PDF, void it. Voiding frees the hours, so the test can run any number of times.
- **ES/EN:** the production build already refuses missing translations. A scan of every page of the English build found one untranslated label ("IVA" on the home page), now "VAT". Chilean terms stay in brackets on purpose, e.g. "Invoice (factura)".
- **Invoice PDF:** `GET /api/v1/invoices/{id}/pdf`, with the same visibility as the invoice; a *Descargar PDF* button on the invoice page.
- **README:** a demo GIF of the invoicing flow, six screenshots (eleven in `docs/screenshots`), and an architecture diagram in Mermaid.
- **Tests added:** `DashboardIntegrationTest`, `InvoicePdfTest` (text extracted from the rendered PDF, both languages), the PDF in `InvoiceFlowIntegrationTest`, `locale-switch.spec.ts`, `dashboard.spec.ts`, and the 10 browser tests.
