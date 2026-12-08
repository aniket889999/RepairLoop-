# RepairLoop – Smart Electronics Repair & Spare Parts Discovery Platform

RepairLoop helps people **repair instead of replace**. Customers register a device and describe the problem. They
get a rule-based diagnosis with confidence scores and next steps, and a **cost estimate (parts + labour + additional
charges) before they confirm**. They see only the spare parts that fit their model, and pick from technicians ranked
with reasons. The repair is then tracked through six stages: Request Submitted → Technician Assigned → Device
Inspection → Quotation Provided → Repair in Progress → Repair Completed. The technician's final quotation is
compared with the estimate, and an impact dashboard counts the devices saved from landfill.

| | |
|---|---|
| **Domain** | Web Technologies / Full-Stack Web Development |
| **Stack** | React 19 + TypeScript + Redux Toolkit (Vite) · Java 21 · Spring Boot 4.2 · Spring Security + JWT · Spring Data JPA / Hibernate · MySQL 8 · Flyway · Leaflet + OpenStreetMap · Docker · GitHub Actions |
| **Team** | 3 members (see [Team division](#team-division)) |

---

## Contents
1. [Quick start](#quick-start)
2. [Demo accounts](#demo-accounts)
3. [Features by module](#features-by-module)
4. [Decision-support algorithms](#decision-support-algorithms)
5. [Automation](#automation-what-runs-by-itself)
6. [Architecture](#architecture)
7. [API](#api)
8. [Testing](#testing)
9. [Project structure](#project-structure)
10. [Configuration](#configuration)
11. [Similar projects reviewed](#similar-projects-reviewed)
12. [Team division](#team-division)
13. [Future scope](#future-scope)

More detail in `docs/`:

| Document | Contents |
|---|---|
| [ARCHITECTURE.md](docs/ARCHITECTURE.md) | Layers, ER diagram, six-stage state diagram, sequence diagrams, security model, design decisions |
| [DATABASE.md](docs/DATABASE.md) | Every table with PK / FK / UK, relationships, sample records, viva SQL queries |
| [UML.md](docs/UML.md) | Use-case, class (backend and frontend) and sign-in sequence diagrams |
| [VIVA_GUIDE.md](docs/VIVA_GUIDE.md) | Syllabus topic → file map, demo script, likely questions, limitations |
| [TESTING_CHECKLIST.md](docs/TESTING_CHECKLIST.md) | The final testing checklist with how each item was checked and the result |

---

## Quick start

### Option A – Docker (MySQL + API + web, one command)
```bash
cp .env.example .env        # fill in JWT_SECRET, DB_PASSWORD, MYSQL_ROOT_PASSWORD (see the comments)
docker compose up --build
```
* Web app: http://localhost:3000
* API docs (Swagger UI): http://localhost:8080/swagger-ui.html
* The stack refuses to start until the required secrets are set. It starts **without demo data**, and the
  administrator's random password is printed once in the backend log (`docker compose logs backend`).
  Set `SEED_DEMO_DATA=true` in `.env` for a demo.

### Option B – Local development without installing MySQL
Requires Java 21+ and Node 20+.
```bash
make dev-api     # Spring Boot on :8080 with a file-based H2 database in MySQL mode
make dev-web     # React on :5173, proxies /api to :8080
```

### Option C – Local MySQL
```bash
mysql -uroot -p -e "CREATE DATABASE repairloop; CREATE USER 'repairloop'@'%' IDENTIFIED BY 'repairloop'; GRANT ALL ON repairloop.* TO 'repairloop'@'%';"
make dev-api-mysql   # override DB_URL / DB_USERNAME / DB_PASSWORD if needed
```

On first start, the app **automatically** creates the schema (Flyway), loads the reference catalogue (22 device
models, 47 spare parts, 34 compatibility records, 58 diagnosis rules) and creates an administrator. The local
development profile (`make dev-api`) also seeds a demo marketplace with repairs at every lifecycle stage.

## Demo accounts

| Role | Email | Password |
|---|---|---|
| Customer | `customer@repairloop.dev` | `Customer@123` |
| Customer | `diya@repairloop.dev` | `Customer@123` |
| Technician (laptops) | `ravi@repairloop.dev` | `Tech@1234` |
| Technician (phones) | `priya@repairloop.dev` | `Tech@1234` |
| Technician (appliances) | `meena@repairloop.dev` | `Tech@1234` |
| Admin | `admin@repairloop.dev` | `Admin@123` |

These accounts exist only when demo data is on: by default in local development, and off by default in Docker and
production. The login page shows the demo buttons only in demo mode. Without `ADMIN_PASSWORD`, a strong admin
password is generated and printed once in the log.

---

## Features by module

| Module | What is implemented |
|---|---|
| **1. Customer dashboard** | Registration/login (JWT), device registration via category → brand → model, repair requests with up to 5 damage photos (type + magic-number validated), active repairs with estimate and quotation columns, repair history, notifications |
| **2. Smart diagnosis** | Multiple symptoms + free-text description, **live preview** while typing, possible problems ranked with confidence scores (high / medium / low), **why each problem is suggested** and **next steps**. Rule-based and transparent; it never claims to be AI |
| **3. Repair cost estimator** | Parts + labour + additional charges = total, with a likely range, shown **before the customer confirms** the request. The customer can choose a part grade. The estimate is stored, and the technician's final quotation is **compared line by line** (in line / above / below estimate) |
| **4. Spare-parts finder** | Only parts compatible with the chosen model (verified/listed records + spec-level fitment). Search, filters (part type, quality, max price, in stock) and sorting (best match, price, warranty); availability status (in stock / low stock / out of stock); **price comparison** per part type; side-by-side comparison of up to 4 parts |
| **5. Technician recommendation** | Ranked on rating, expertise, **estimated charges** (the technician's own rate), availability and **previous experience** (years + completed jobs), plus distance. Each recommendation lists **why** it is recommended, with a score breakdown and a map. The customer (or admin) assigns from the list, or ticks auto-assign |
| **6. Repair tracking** | Exactly six stages: **Request Submitted → Technician Assigned → Device Inspection → Quotation Provided → Repair in Progress → Repair Completed** (+ Cancelled). Enforced by a state machine; every change is a database row with who, when and a note; the technician assignment history is kept; notifications are sent at each step |
| **7. Repair vs replace** | Saving, ratio, depreciated current value, typical lifespan check, recommendation (Repair / Consider / Replace), estimated e-waste and CO₂e avoided, with an "estimate, not a guarantee" disclaimer |
| **8. E-waste impact dashboard** | Devices repaired, devices saved from replacement, e-waste and CO₂ avoided, success rate, savings, by device type and by month. Counted from repair records; per-device weights are labelled as estimates, and demo data is labelled as sample data |
| **9. Admin dashboard** | Statistics, user enable/disable, technician verification, CRUD for device models, parts, compatibility records and **diagnosis rules**, all-repairs monitor with a queue of requests waiting for a technician |

## Decision-support algorithms

The algorithms are plain Java classes in `backend/src/main/java/com/repairloop/service/engine` with no framework
dependencies, and each one is unit tested.

**A. Spare-part compatibility matching** (`CompatibilityMatcher`)
1. An explicit compatibility record wins: *verified* scores 100 and *listed* scores 90.
2. Otherwise **every** fitment spec of the part (`fit:<key>=<value>`) must equal the device model's spec `<key>`
   (case/space-insensitive). A full match is a *spec match* scoring 70–85, rising with the number of fitment keys
   checked. Any missing or conflicting key means the part is not compatible.
3. Results are ordered by match score, then in stock, then price.
   *Example:* one 15.6" 144 Hz eDP-40 panel fits both the Lenovo LOQ 15 and the ASUS TUF F15 because their
   `display_panel` specs match. No one had to enter that cross-brand pairing by hand.
4. When a repair that used a part is completed, the pairing is **automatically recorded as verified**, so the
   compatibility data improves with use.

**B. Technician ranking** (`TechnicianScorer`)
```
score = 100 × Σ(wᵢ·sᵢ) / Σwᵢ          (over the criteria available for this request)
rating        Bayesian average (5·3.5 + n·avg)/(5 + n) ÷ 5   – a single 5★ review can't beat fifty 4.5★ reviews
expertise     0.75·skill coverage of the diagnosed categories + 0.25·device type supported
cost          cheapest candidate ÷ this candidate, using each technician's own estimate (their hourly rate)
availability  0 if unavailable, else 1 − activeJobs / maxActiveJobs
experience    0.5·min(years,10)/10 + 0.5·log(1+completed jobs)/log(51)
distance      e^(−km / 15) using the haversine distance; dropped and the weights renormalised if location is unknown
```
Default weights are rating 0.25, expertise 0.25, cost 0.20, availability 0.15, experience 0.10 and distance 0.05.
They are configurable in `application.yml`. Each result also carries plain-language reasons ("Skilled in keyboard
for laptops", "Estimated charge ₹2,508, the lowest of the technicians compared", …).

**C. Repair vs replace** (`RepairReplaceCalculator`)
```
saving = replacement − repair;   ratio = repair / replacement
currentValue = replacement × (1 − annualDepreciation)^age
REPLACE   if ratio > 0.75, or the device is past its typical lifespan and the repair costs more than its current value
CONSIDER  if ratio > 0.50, or the device is past its typical lifespan
REPAIR    otherwise
```

**D. Rule-based diagnosis** (`DiagnosisEngine`)
Selected symptoms add their rule weights to repair categories. Keywords found in the description add half weight,
with simple negation handling ("no liquid was spilled" is ignored). Scores are normalised to confidence
percentages and returned with their evidence. Rules are stored in the database, and admins can change them
without redeploying.

**E. Repair lifecycle state machine** (`RepairStatus` + `RepairLifecycleService`)
Allowed transitions are declared in one place. Every change goes through a single service that validates it,
writes the audit trail and publishes a domain event. A declined assignment or rejected quotation sends the request
back to Request Submitted, so another technician can be chosen.

**F. Cost estimator** (`CostEstimator` + `CostEstimateService`)
```
parts       chosen compatible part, else the cheapest compatible part in stock (0 for service-only repairs)
labour      standard hours for the repair type × hourly rate
            (median rate of matching technicians, or a specific technician's own rate)
additional  device inspection fee + 5% of the parts cost for consumables
total       parts + labour + additional, shown with a ±15% likely range
compare     quotation within ±15% of the estimate → IN_LINE, otherwise ABOVE_ESTIMATE / BELOW_ESTIMATE
```

## Security

| Area | What is in place |
|---|---|
| Passwords | BCrypt hashes; 8–72 characters; reset by emailed one-time link (30 min, only a SHA-256 hash is stored, older links stop working); change password from the Account page |
| Sign-in protection | Per-IP rate limit (20 attempts / 5 min → HTTP 429) in the API and again in nginx; account locked for 15 min after 5 wrong passwords (HTTP 423); unknown emails cost the same time as wrong passwords, and reset requests never reveal whether an email exists |
| Tokens | HS256 JWT with a version claim checked on every request, so **sign out on all devices**, password changes, resets and admin suspension revoke existing tokens immediately |
| Safe defaults | No usable default secrets: the API will not start without a 32+ character `JWT_SECRET` (and rejects the `.env.example` placeholder); Docker requires database passwords; demo data and demo logins are off unless asked for |
| Browser | nginx sends Content-Security-Policy (scripts only from this origin), HSTS, `X-Frame-Options: DENY`, `nosniff`, Referrer- and Permissions-Policy |
| Authorisation | Role rules per URL plus ownership checks in services; admin self-registration is rejected |
| Uploads | Type and magic-number checks, 5 MB limit, random names; stored on disk (a Docker volume in production) |
| Dependencies | `npm audit` in CI; Dependabot opens weekly update PRs for Maven, npm, Docker and Actions |

## Automation (what runs by itself)

| Trigger | Automatic action |
|---|---|
| Application start | Flyway migrations, reference catalogue import, admin bootstrap, optional demo data |
| Repair submitted | Rule-based diagnosis saved, cost estimate saved, history row written; optionally the top-ranked available technician is assigned |
| Technician assigned / declines | The technician is notified / the customer is notified and the request goes back to stage 1 |
| Quotation sent | The customer is notified with the total and how it compares with the estimate |
| Quotation approved / rejected | The repair starts and the technician is notified / the technician is released and notified |
| Repair completed | Technician job count updated, part stock decremented, part–model compatibility marked **verified** |
| Review submitted | Technician rating recomputed from all reviews |
| Daily 09:00 (scheduled job) | Reminders: requests waiting more than 24 h for a technician (with the top recommendations), assignments not started within 24 h, quotations not answered within 3 days |
| Daily 03:30 (scheduled job) | Expired password-reset links purged |
| Any notification | Also sent by email when SMTP is configured |
| Several API instances | Each scheduled job takes a database lease first, so only one instance runs it per tick |
| Every push / PR (GitHub Actions) | Backend tests, frontend typecheck/tests/build, end-to-end smoke test on MySQL 8, Docker image builds |

## Architecture

```mermaid
flowchart LR
  U[Customer / Technician / Admin] -->|HTTPS| FE[React + TypeScript SPA<br/>Redux Toolkit store<br/>nginx in Docker]
  FE -->|REST + JWT /api| API[Spring Boot API]
  subgraph API[Spring Boot API]
    C[Controllers] --> S[Services]
    S --> E[Engines:<br/>Diagnosis · Compatibility · Ranking ·<br/>Cost estimate · Repair vs Replace]
    S --> L[Lifecycle state machine] --> EV[Domain events] --> N[Notifications]
    J[Scheduled jobs] --> S
    S --> R[Spring Data JPA]
  end
  R --> DB[(MySQL 8<br/>Flyway migrations)]
  FE -->|tiles| OSM[OpenStreetMap]
```

Three tiers, as in the proposal: React frontend → Spring Boot REST API → MySQL. See
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for the ER diagram and request flows.

**Main tables:** `users` (customers, technicians, admins), `technicians` (+ skills, device categories), `devices`,
`device_models` (+ specs), `repair_requests` (+ symptoms, images), `diagnosis_results`, `parts` (+ specs),
`compatibility`, `technician_assignments`, `repair_estimates` (quotations), `repair_tracking` (status history),
`notifications`, `reviews` and `diagnosis_rules`. See [docs/DATABASE.md](docs/DATABASE.md).

**Frontend state:** Redux Toolkit holds what many pages share: the signed-in user (`authSlice`, with async thunks),
the unread-notification badge (`notificationsSlice`) and the parts compare list (`compareSlice`). Page data is
loaded with the `useApi` custom hook; the live diagnosis and cost estimate use `useRepairPreview`, which debounces
requests with `useDebouncedValue`.

## API

Interactive documentation: **http://localhost:8080/swagger-ui.html** (OpenAPI 3 at `/v3/api-docs`).
Postman collection: [docs/RepairLoop.postman_collection.json](docs/RepairLoop.postman_collection.json). It
contains 52 requests in 8 folders. The login requests store tokens automatically, and the "Six-stage lifecycle"
folder walks one repair through every stage in order.

| Area | Endpoints |
|---|---|
| Auth | `POST /api/auth/register · login · forgot-password · reset-password · change-password · logout-all`, `GET /api/auth/me · config` |
| Catalogue | `GET /api/catalog/device-categories · brands · models · symptoms`, `POST /api/diagnosis/preview` |
| Parts | `GET /api/parts/finder` (compatible only; `q`, `category`, `quality`, `inStockOnly`, `maxPrice`, `sort`), `GET /api/parts/compatible`, `GET /api/parts/search`, `POST /api/parts/compare` |
| Devices | `GET/POST/DELETE /api/devices` |
| Repairs | `POST /api/repairs` (`partId`, `autoAssign` optional), `POST /{id}/images`, `GET /mine`, `GET /{id}`, `GET /{id}/recommendations`, `GET /{id}/compatible-parts`, `GET /{id}/repair-vs-replace` |
| Six stages | `POST /{id}/assign` (customer/admin) · `/decline` · `/inspect` · `/quotation` (technician) · `/quotation/approve` · `/quotation/reject` (customer) · `/complete` (technician) · `/cancel` · `/review` |
| Technician | `GET/PUT /api/technician/me`, `GET /api/technician/jobs/assigned`, `GET /api/technician/quotations` |
| Public | `GET /api/technicians`, `GET /api/technicians/{id}`, `POST /api/analysis/repair-vs-replace`, `POST /api/analysis/cost-estimate`, `GET /api/impact` |
| Admin | `GET /api/admin/stats · users · technicians · repairs`, CRUD `/api/admin/device-models · parts · compatibility · diagnosis-rules` |

Errors use RFC 9457 *problem details*, with per-field validation messages.

## Testing

```bash
make test        # backend unit + integration tests, frontend typecheck + unit tests + build
make smoke       # 29-step end-to-end API check against a running backend
```
* **Unit tests** cover all five engines and the state machine: cost estimate lines and comparison verdicts, ranking
  order, Bayesian rating, cost normalisation, haversine, spec matching, negation handling, repair/replace
  thresholds, the six-stage transitions and illegal skips.
* **Integration tests** (`RepairFlowIntegrationTest`) drive the real HTTP layer, security, Flyway schema and seeded
  catalogue through all six stages, including a declined assignment, the estimate-vs-quotation comparison, the
  parts finder filters and the impact dashboard. They also cover the security rules, validation errors and admin
  rule management.
* **Frontend tests** (Vitest) cover the Redux slices and the formatting helpers.
* **Account-security tests** (`AccountSecurityIntegrationTest`, `RateLimiterTest`) cover token revocation, lockout,
  the password-reset and change flows, rate limiting and the job lease.
* **End-to-end smoke test** (`scripts/smoke-test.sh`) runs in CI against a real MySQL 8 service.

## Project structure

```
backend/                      Spring Boot API
  src/main/java/com/repairloop/
    domain/                   JPA entities + enums (RepairStatus state machine)
    repository/               Spring Data repositories
    service/                  business services, lifecycle, notifications
    service/engine/           pure algorithms (diagnosis, compatibility, ranking, cost estimate, repair-vs-replace)
    web/ + web/dto/           REST controllers and request/response records
    security/                 JWT filter, security rules
    jobs/                     scheduled automation
    seed/                     reference + demo data loaders
  src/main/resources/
    db/migration/V1..V3           Flyway schema (MySQL 8; H2 MySQL-mode for tests)
    seed/catalog.json             device models, parts, compatibility, diagnosis rules
frontend/                     React + TypeScript (Vite)
  src/api/                    typed API client, useApi hook
  src/store/                  Redux Toolkit store and slices (auth, notifications, compare)
  src/hooks/                  custom hooks (debounce, live diagnosis + cost preview)
  src/pages/                  customer, technician, admin and public pages
  src/components/             timeline, cost breakdown/comparison, diagnosis list, recommendation card, maps, UI kit
scripts/smoke-test.sh         end-to-end API test
docs/                         architecture, database, UML, viva guide, testing checklist, Postman collection
docker-compose.yml            MySQL + API + web
.github/workflows/ci.yml      CI pipeline
```

## Configuration

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | local MySQL `repairloop` | Database connection |
| `JWT_SECRET` | **required** | HMAC key for tokens, 32+ characters (`openssl rand -base64 48`) |
| `JWT_EXPIRATION_MINUTES` | 480 | Token lifetime |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | `admin@repairloop.dev` / generated | Bootstrap administrator; an empty password is generated and logged once |
| `SEED_DEMO_DATA` | `false` (`true` in local dev) | Load demo users and repairs into an empty database and show demo logins |
| `PUBLIC_URL` | `http://localhost:5173` | Address of the web app, used in email links |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `MAIL_FROM` | empty (email off) | Email for password resets and notifications. In local dev, emails are printed to the log instead |
| `EMAIL_NOTIFICATIONS` | `true` | Also email in-app notifications when SMTP is set |
| `UPLOAD_DIR` | `./uploads` | Folder for uploaded photos (a Docker volume in `docker-compose.yml`) |
| `CORS_ORIGINS` | `http://localhost:*` | Allowed browser origins (patterns) |
| `FORWARD_HEADERS_STRATEGY` | `native` | Trust `X-Forwarded-For` from a private-network proxy, so rate limits see real client IPs |
| `API_DOCS_ENABLED` | `true` | Set `false` to hide Swagger / OpenAPI in production |
| `VITE_MAP_TILE_URL`, `VITE_MAP_ATTRIBUTION` | OpenStreetMap | Frontend build args: map tiles from a commercial provider for production traffic |

Ranking weights, the default hourly rate for estimates, quotation validity and job schedules are under `app.*` in
`backend/src/main/resources/application.yml`.

## Similar projects reviewed

Before this version, we reviewed public GitHub projects in the same space, including electronics repair-shop
management systems (Spring Boot + Angular/React), repair trackers, a cross-brand spare-parts compatibility search,
and home-service booking marketplaces. Most cover one slice: shop-side ticket management, *or* parts lookup,
*or* booking. RepairLoop combines that slice with four decision-support features those projects did not provide:
spec-level fitment inference, explainable multi-criteria technician ranking, repair-vs-replace analysis with e-waste
estimates, and an enforced, audited repair lifecycle.

This branch builds on the team's earlier prototype (login, repair requests and status history on PostgreSQL with a
JavaScript frontend). It moves to the proposal's stack (MySQL, React + TypeScript) and implements every module in the final project plan.

## Team division

| Member | Area | Main code |
|---|---|---|
| **Member 1 – Frontend** | React + TypeScript UI, Redux Toolkit store, React Router, forms and validation, cost estimate and review step, six-stage tracking pages, parts finder with filters, impact dashboard, responsive design, API integration | `frontend/` |
| **Member 2 – Backend** | Spring Boot REST APIs, Spring Security + JWT, repair requests, technician assignment, quotation management, tracking APIs, exception handling, Swagger, Postman | `backend/.../web`, `security`, `service`, `common`, `docs/*.postman_collection.json` |
| **Member 3 – Database & algorithms** | MySQL schema and Flyway migrations, sample data, diagnosis rules, compatibility matching, technician scoring, cost estimator, repair-vs-replace, JUnit tests, ER / UML diagrams and docs | `db/migration`, `seed/`, `service/engine`, `src/test`, `docs/` |

The [viva guide](docs/VIVA_GUIDE.md) maps every syllabus topic (React, Redux Toolkit, hooks, Router, Spring
Security, JWT, JPA, exception handling, JUnit, Postman, Swagger) to the file that demonstrates it.

## Before a public launch

The code-level launch blockers are handled (see [Security](#security)). What remains needs accounts, money or
decisions outside the code:

* **Hosting:** a server or cloud service, a domain, and HTTPS (for example a load balancer or Caddy in front of
  the frontend container); managed MySQL with automated backups; log collection, uptime monitoring and alerts.
* **Services:** an SMTP provider (for example Brevo or Postmark) and a map tile provider.
* **Data:** a real parts catalogue and prices from suppliers; the bundled catalogue is sample data.
* **Product:** email verification at sign-up, online payments, technician KYC, and live updates instead of refresh.
* **Testing:** browser end-to-end tests, a load test, a security review or penetration test, and an accessibility audit.
* **Legal:** privacy policy and terms; DPDP Act 2023 compliance (consent, data deletion, retention).
* **Scale-out:** the per-IP rate limit is kept in memory on each API instance; behind several instances, use the
  nginx limit or a shared store such as Redis. Account lockout is already stored in the database.

## Future scope
* AI-based damage detection from uploaded images, using the diagnosis engine's categories as labels
* Real-time technician location tracking and pickup/drop scheduling
* Online payments and escrow; verified business identity (GST / KYC)
* Live supplier and retailer integrations for parts stock and pricing
* Email/SMS/push delivery of the existing in-app notifications
