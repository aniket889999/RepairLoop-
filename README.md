# RepairLoop – Smart Electronics Repair & Spare Parts Discovery Platform

RepairLoop helps people **repair instead of replace**. Customers register a device, describe the problem and get a
rule-based diagnosis. They then see compatible spare parts, compare technician quotations, pick from ranked
technicians, check a repair-vs-replace analysis, and follow the repair through six tracked stages.

| | |
|---|---|
| **Domain** | Web Technologies / Full-Stack Web Development |
| **Stack** | React 19 + TypeScript (Vite) · Java 21 · Spring Boot 4.2 · Spring Security + JWT · Spring Data JPA / Hibernate · MySQL 8 · Flyway · Leaflet + OpenStreetMap · Docker · GitHub Actions |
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

More detail: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) (ER diagram, sequence diagrams, algorithm walk-throughs).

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
| **1. Customer dashboard** | Registration/login (JWT), device registration via category → brand → model, repair requests with up to 5 damage photos (type + magic-number validated), active repairs, repair history, notifications |
| **2. Smart device diagnosis** | Symptom checklist per device category, free-text description, **live diagnosis preview** while typing, ranked repair categories with confidence and evidence. Rule-based and transparent, with no claim of AI image diagnosis |
| **3. Compatible spare-parts finder** | Search by brand/model and part type; **verified/listed compatibility records + spec-level fitment matching**; prices, stock, warranty, quality grade; side-by-side comparison of up to 4 parts |
| **4. Smart technician recommendation** | Weighted ranking on rating, expertise, cost, availability and distance, with a **per-criterion score breakdown** and an OpenStreetMap view. Technicians submit quotations, and customers compare them (lowest, fastest and longest-warranty quotes are highlighted) |
| **5. Repair tracking** | Enforced state machine: Submitted → Diagnosed → Estimate Provided → Estimate Approved → In Progress → Completed (+ Cancelled), a full audit trail of who changed what and when, a progress stepper, and automatic notifications |
| **6. Repair vs replace analyzer** | Saving, ratio, depreciated current value, typical lifespan check, recommendation (Repair / Consider / Replace), estimated e-waste and CO₂e avoided, with a clear "estimate, not a guarantee" disclaimer. Works per repair and as a standalone tool |
| **7. Admin dashboard** | Platform statistics (repairs by status/category, average cost, customer savings, e-waste avoided, low stock), user enable/disable, technician verification, CRUD for device models, parts, compatibility records and **diagnosis rules**, all-repairs monitor |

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
expertise     0.6·skill coverage of diagnosed categories + 0.2·device type supported + 0.2·min(years,10)/10
cost          cheapest candidate ÷ this candidate (quotation if submitted, else labour rate × 2 h + cheapest compatible part)
availability  0 if unavailable, else 1 − activeJobs / maxActiveJobs
distance      e^(−km / 15) using the haversine distance; dropped and the weights renormalised if location is unknown
```
Default weights are rating 0.30, expertise 0.25, cost 0.20, availability 0.15 and distance 0.10. They are
configurable in `application.yml`.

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
writes the audit trail and publishes a domain event.

## Security

| Area | What is in place |
|---|---|
| Passwords | BCrypt hashes; 8–72 characters; reset by emailed one-time link (30 min, only a SHA-256 hash is stored, older links stop working); change password from the Account page |
| Sign-in protection | Per-IP rate limit (20 attempts / 5 min → HTTP 429) in the API and again in nginx; account locked for 15 min after 5 wrong passwords (HTTP 423); unknown emails cost the same time as wrong passwords, and reset requests never reveal whether an email exists |
| Tokens | HS256 JWT with a version claim checked on every request, so **sign out on all devices**, password changes, resets and admin suspension revoke existing tokens immediately |
| Safe defaults | No usable default secrets: the API will not start without a 32+ character `JWT_SECRET` (and rejects the `.env.example` placeholder); Docker requires database passwords; demo data and demo logins are off unless asked for |
| Browser | nginx sends Content-Security-Policy (scripts only from this origin), HSTS, `X-Frame-Options: DENY`, `nosniff`, Referrer- and Permissions-Policy |
| Authorisation | Role rules per URL plus ownership checks in services; admin self-registration is rejected |
| Uploads | Type and magic-number checks, 5 MB limit, random names; stored on disk or in S3-compatible storage |
| Dependencies | `npm audit` in CI; Dependabot opens weekly update PRs for Maven, npm, Docker and Actions |

## Automation (what runs by itself)

| Trigger | Automatic action |
|---|---|
| Application start | Flyway migrations, reference catalogue import, admin bootstrap, optional demo data |
| Repair submitted | Rule-based diagnosis → status moves to **Device Diagnosed**; the top-3 ranked technicians are notified |
| First quotation received | Status moves to **Estimate Provided**; the customer is notified |
| Quotation accepted | Technician assigned, competing quotations rejected, technician notified |
| Repair completed | Technician job count updated, part stock decremented, part–model compatibility marked **verified** |
| Review submitted | Technician rating recomputed from all reviews |
| Every hour (scheduled job) | Expired quotations closed; requests with no live quotation reopened for quotes |
| Daily 09:00 (scheduled job) | Requests waiting more than 24 h without a quotation re-broadcast to a wider set of technicians |
| Daily 03:30 (scheduled job) | Expired password-reset links purged |
| Any notification | Also sent by email when SMTP is configured |
| Several API instances | Each scheduled job takes a database lease first, so only one instance runs it per tick |
| Every push / PR (GitHub Actions) | Backend tests, frontend typecheck/tests/build, end-to-end smoke test on MySQL 8, Docker image builds |

## Architecture

```mermaid
flowchart LR
  U[Customer / Technician / Admin] -->|HTTPS| FE[React + TypeScript SPA<br/>nginx in Docker]
  FE -->|REST + JWT /api| API[Spring Boot API]
  subgraph API[Spring Boot API]
    C[Controllers] --> S[Services]
    S --> E[Engines:<br/>Diagnosis · Compatibility ·<br/>Ranking · Repair vs Replace]
    S --> L[Lifecycle state machine] --> EV[Domain events] --> N[Notifications]
    J[Scheduled jobs] --> S
    S --> R[Spring Data JPA]
  end
  R --> DB[(MySQL 8<br/>Flyway migrations)]
  FE -->|tiles| OSM[OpenStreetMap]
```

Three tiers, as in the proposal: React frontend → Spring Boot REST API → MySQL. See
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for the ER diagram and request flows.

**Main tables:** `users`, `devices`, `device_models` (+ `device_model_specs`), `parts` (+ `part_specs`),
`compatibility`, `technicians` (+ skills, device categories), `repair_requests` (+ symptoms, images),
`repair_estimates`, `repair_tracking`, `reviews`, plus `diagnosis_rules` and `notifications`.

## API

Interactive documentation: **http://localhost:8080/swagger-ui.html** (OpenAPI 3 at `/v3/api-docs`).
Postman collection: [docs/RepairLoop.postman_collection.json](docs/RepairLoop.postman_collection.json). It
contains 44 requests in 8 folders, and the login requests store tokens automatically.

| Area | Endpoints |
|---|---|
| Auth | `POST /api/auth/register · login · forgot-password · reset-password · change-password · logout-all`, `GET /api/auth/me · config` |
| Catalogue | `GET /api/catalog/device-categories · brands · models · symptoms`, `POST /api/diagnosis/preview` |
| Parts | `GET /api/parts/compatible`, `GET /api/parts/search`, `POST /api/parts/compare` |
| Devices | `GET/POST/DELETE /api/devices` |
| Repairs | `POST /api/repairs`, `POST /{id}/images`, `GET /mine`, `GET /{id}`, `GET /{id}/recommendations`, `GET /{id}/compatible-parts`, `GET /{id}/repair-vs-replace`, `POST /{id}/estimates`, `POST /{id}/estimates/{eid}/accept`, `POST /{id}/start · complete · cancel · review` |
| Technician | `GET/PUT /api/technician/me`, `GET /api/technician/jobs/open · assigned`, `GET /api/technician/estimates`, `POST /api/technician/estimates/{id}/withdraw` |
| Public | `GET /api/technicians`, `GET /api/technicians/{id}`, `POST /api/analysis/repair-vs-replace` |
| Admin | `GET /api/admin/stats · users · technicians · repairs`, CRUD `/api/admin/device-models · parts · compatibility · diagnosis-rules` |

Errors use RFC 9457 *problem details*, with per-field validation messages.

## Testing

```bash
make test        # backend unit + integration tests, frontend typecheck + unit tests + build
make smoke       # 23-step end-to-end API check against a running backend
```
* **Unit tests** cover all four engines and the state machine: ranking order, Bayesian rating, cost normalisation,
  haversine, spec matching, negation handling, repair/replace thresholds, and illegal transitions.
* **Integration tests** (`RepairFlowIntegrationTest`) drive the real HTTP layer, security, Flyway schema and seeded
  catalogue through the complete lifecycle. They also cover the security rules, validation errors and admin rule
  management.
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
    service/engine/           pure algorithms (diagnosis, compatibility, ranking, repair-vs-replace)
    web/ + web/dto/           REST controllers and request/response records
    security/                 JWT filter, security rules
    jobs/                     scheduled automation
    seed/                     reference + demo data loaders
  src/main/resources/
    db/migration/V1__schema.sql   Flyway schema (MySQL 8; H2 MySQL-mode for tests)
    seed/catalog.json             device models, parts, compatibility, diagnosis rules
frontend/                     React + TypeScript (Vite)
  src/api/                    typed API client
  src/pages/                  customer, technician, admin and public pages
  src/components/             timeline, maps, pickers, analysis card, UI kit
scripts/smoke-test.sh         end-to-end API test
docs/                         architecture notes + Postman collection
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
| `UPLOAD_STORAGE` | `local` | `local` (disk / Docker volume) or `s3` |
| `UPLOAD_DIR` | `./uploads` | Folder for `local` storage |
| `S3_BUCKET`, `S3_REGION`, `S3_ENDPOINT`, `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` | – | For `s3` storage: AWS S3, or Cloudflare R2 / MinIO via `S3_ENDPOINT` |
| `CORS_ORIGINS` | `http://localhost:*` | Allowed browser origins (patterns) |
| `FORWARD_HEADERS_STRATEGY` | `native` | Trust `X-Forwarded-For` from a private-network proxy, so rate limits see real client IPs |
| `API_DOCS_ENABLED` | `true` | Set `false` to hide Swagger / OpenAPI in production |
| `VITE_MAP_TILE_URL`, `VITE_MAP_ATTRIBUTION` | OpenStreetMap | Frontend build args: map tiles from a commercial provider for production traffic |

Ranking weights, quotation validity and job schedules are under `app.*` in `backend/src/main/resources/application.yml`.

## Similar projects reviewed

Before this version, we reviewed public GitHub projects in the same space, including electronics repair-shop
management systems (Spring Boot + Angular/React), repair trackers, a cross-brand spare-parts compatibility search,
and home-service booking marketplaces. Most cover one slice: shop-side ticket management, *or* parts lookup,
*or* booking. RepairLoop combines that slice with four decision-support features those projects did not provide:
spec-level fitment inference, explainable multi-criteria technician ranking, repair-vs-replace analysis with e-waste
estimates, and an enforced, audited repair lifecycle.

This branch builds on the team's earlier prototype (login, repair requests and status history on PostgreSQL with a
JavaScript frontend). It moves to the proposal's stack (MySQL, React + TypeScript) and implements all seven modules.

## Team division

| Member | Area | Main code |
|---|---|---|
| **Member 1 – Frontend** | React + TypeScript UI, dashboards, forms, parts finder, tracking pages, API integration | `frontend/` |
| **Member 2 – Backend** | Spring Boot, REST APIs, JWT security, repair/quotation management, recommendation service, tracking APIs | `backend/.../web`, `security`, `service` |
| **Member 3 – Database & core logic** | MySQL schema, compatibility data, matching logic, repair-vs-replace, testing & docs | `db/migration`, `seed/catalog.json`, `service/engine`, `src/test`, `docs/` |

## Before a public launch

The code-level launch blockers are handled (see [Security](#security)). What remains needs accounts, money or
decisions outside the code:

* **Hosting:** a server or cloud service, a domain, and HTTPS (for example a load balancer or Caddy in front of
  the frontend container); managed MySQL with automated backups; log collection, uptime monitoring and alerts.
* **Services:** an SMTP provider (for example Amazon SES, Brevo or Postmark), an S3 / R2 bucket, and a map tile
  provider.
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
