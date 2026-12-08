# RepairLoop – Architecture notes

## 1. Layers

| Layer | Responsibility | Key classes |
|---|---|---|
| Presentation | React SPA, role-based routing, typed API client, Redux Toolkit store, custom hooks | `frontend/src/App.tsx`, `api/client.ts`, `store/*`, `hooks/*`, `auth/AuthContext.tsx` |
| API | REST controllers, validation, problem-detail errors, OpenAPI | `web/*Controller`, `common/GlobalExceptionHandler` |
| Security | Stateless JWT, BCrypt, URL + method rules | `security/SecurityConfig`, `JwtAuthenticationFilter` |
| Business | Use cases, lifecycle state machine, events, notifications | `service/*Service`, `RepairLifecycleService`, `NotificationService` |
| Algorithms | Pure, unit-tested decision logic | `service/engine/*` |
| Persistence | JPA entities, repositories, Flyway migrations | `domain/*`, `repository/*`, `db/migration` |
| Automation | Seeders and scheduled jobs (cluster-safe via a database lease) | `seed/*`, `jobs/ScheduledJobs`, `jobs/JobLock` |
| Storage | Uploads on local disk (a Docker volume in production) | `service/FileStorageService` |
| Email | SMTP delivery for resets and notifications, asynchronous | `service/EmailService` |

## 2. Entity–relationship diagram

Full table-by-table schema, keys and sample rows: [DATABASE.md](DATABASE.md).

```mermaid
erDiagram
  USERS ||--o{ DEVICES : owns
  USERS ||--o| TECHNICIANS : "has profile"
  DEVICE_MODELS ||--o{ DEVICES : "is model of"
  DEVICE_MODELS ||--o{ COMPATIBILITY : ""
  PARTS ||--o{ COMPATIBILITY : ""
  USERS ||--o{ REPAIR_REQUESTS : submits
  DEVICES ||--o{ REPAIR_REQUESTS : "is repaired in"
  PARTS |o--o{ REPAIR_REQUESTS : "estimated with"
  TECHNICIANS |o--o{ REPAIR_REQUESTS : "currently assigned"
  REPAIR_REQUESTS ||--o{ DIAGNOSIS_RESULTS : "diagnosed as"
  REPAIR_REQUESTS ||--o{ TECHNICIAN_ASSIGNMENTS : "assignment history"
  TECHNICIANS ||--o{ TECHNICIAN_ASSIGNMENTS : ""
  REPAIR_REQUESTS ||--o{ REPAIR_ESTIMATES : "quotations"
  TECHNICIANS ||--o{ REPAIR_ESTIMATES : quotes
  PARTS |o--o{ REPAIR_ESTIMATES : uses
  REPAIR_REQUESTS ||--o{ REPAIR_TRACKING : "status history"
  REPAIR_REQUESTS ||--o| REVIEWS : "reviewed by"
  TECHNICIANS ||--o{ REVIEWS : receives
  USERS ||--o{ NOTIFICATIONS : receives
  USERS ||--o{ PASSWORD_RESET_TOKENS : requests

  USERS { bigint id PK; varchar email UK; varchar role; int token_version }
  TECHNICIANS { bigint id PK; bigint user_id FK,UK; decimal labour_rate; double avg_rating; int years_experience; boolean available }
  DEVICE_MODELS { bigint id PK; varchar category; varchar brand; varchar model_name; decimal replacement_cost }
  DEVICES { bigint id PK; bigint owner_id FK; bigint device_model_id FK; int purchase_year }
  PARTS { bigint id PK; varchar part_number UK; varchar category; varchar quality; decimal price; int stock; int warranty_months }
  COMPATIBILITY { bigint id PK; bigint device_model_id FK; bigint part_id FK; boolean verified }
  REPAIR_REQUESTS { bigint id PK; bigint customer_id FK; bigint device_id FK; varchar status; bigint assigned_technician_id FK; bigint estimated_part_id FK; decimal estimated_total_cost }
  DIAGNOSIS_RESULTS { bigint id PK; bigint repair_request_id FK; int rank_no; varchar repair_category; int confidence }
  TECHNICIAN_ASSIGNMENTS { bigint id PK; bigint repair_request_id FK; bigint technician_id FK; varchar status; double match_score; decimal estimated_cost }
  REPAIR_ESTIMATES { bigint id PK; bigint repair_request_id FK; bigint technician_id FK; decimal parts_cost; decimal labour_cost; decimal additional_charges; decimal total_cost; varchar status }
  REPAIR_TRACKING { bigint id PK; bigint repair_request_id FK; varchar from_status; varchar to_status; bigint changed_by_id FK }
  REVIEWS { bigint id PK; bigint repair_request_id FK,UK; int rating }
  NOTIFICATIONS { bigint id PK; bigint recipient_id FK; boolean is_read }
```

Customers are `users` rows with role `CUSTOMER`; technicians are `users` rows plus a one-to-one `technicians`
profile. There is no separate customers table, so nothing is stored twice. Specs, skills, symptoms and images live
in child tables (`*_specs`, `technician_skills`, `repair_request_symptoms`, `repair_request_images`).
`diagnosis_rules` (the rule base) and `job_locks` (scheduler leases) stand alone.

## 3. Repair lifecycle (the six required stages)

```mermaid
stateDiagram-v2
  [*] --> SUBMITTED : 1. Request Submitted (diagnosis + cost estimate stored)
  SUBMITTED --> TECHNICIAN_ASSIGNED : 2. customer/admin picks a ranked technician (or auto-assign)
  TECHNICIAN_ASSIGNED --> INSPECTION : 3. technician starts Device Inspection
  TECHNICIAN_ASSIGNED --> SUBMITTED : technician declines
  INSPECTION --> QUOTATION_PROVIDED : 4. technician sends final quotation
  QUOTATION_PROVIDED --> IN_PROGRESS : 5. customer approves quotation
  QUOTATION_PROVIDED --> SUBMITTED : customer rejects (technician released)
  IN_PROGRESS --> COMPLETED : 6. Repair Completed
  SUBMITTED --> CANCELLED
  TECHNICIAN_ASSIGNED --> CANCELLED
  INSPECTION --> CANCELLED
  QUOTATION_PROVIDED --> CANCELLED
  COMPLETED --> [*]
  CANCELLED --> [*]
```

Every transition goes through `RepairLifecycleService.transition()`, which:
1. rejects transitions not declared in `RepairStatus.allowedNext()` (HTTP 409),
2. writes a `repair_tracking` row (who, when, from, to, note),
3. publishes `StatusChanged`, which `NotificationService` turns into notifications.

`technician_assignments` keeps every assignment with its outcome: `ACTIVE`, `DECLINED`, `RELEASED` (quotation
rejected), `COMPLETED` or `CANCELLED`. A technician who declined or was released cannot be assigned to the same
request again.

## 4. Sequences

### 4.1 Submitting a repair

```mermaid
sequenceDiagram
  actor C as Customer
  participant FE as React (NewRepair)
  participant API as Controllers
  participant RS as RepairService
  participant DE as DiagnosisEngine
  participant CE as CostEstimator
  participant LC as LifecycleService
  C->>FE: device, symptoms, description
  FE->>API: POST /api/diagnosis/preview + /api/analysis/cost-estimate (debounced hook)
  API-->>FE: ranked problems + parts/labour/additional estimate
  C->>FE: Review estimate → Confirm
  FE->>API: POST /api/repairs
  API->>RS: create()
  RS->>DE: diagnose()
  RS->>RS: save diagnosis_results
  RS->>CE: estimate(cheapest compatible part, market labour rate)
  RS->>LC: recordCreated (SUBMITTED, with diagnosis + estimate in the note)
  opt autoAssign
    RS->>RS: assign top-ranked available technician
  end
  API-->>FE: 201 RepairDetail
```

### 4.2 Assignment to completion

```mermaid
sequenceDiagram
  actor C as Customer
  actor T as Technician
  participant API as RepairController
  participant RS as RepairService
  participant TS as TechnicianScorer
  participant NS as NotificationService
  C->>API: GET /repairs/{id}/recommendations
  API->>TS: rank(rating, expertise, cost, availability, experience, distance)
  API-->>C: ranked list with reasons + estimated cost
  C->>API: POST /repairs/{id}/assign
  RS-->>NS: TechnicianAssigned → notify technician
  T->>API: POST /repairs/{id}/inspect
  T->>API: POST /repairs/{id}/quotation (findings, parts, labour, additional)
  RS-->>NS: QuotationSubmitted → notify customer
  C->>API: GET /repairs/{id} (costComparison: estimate vs quotation)
  C->>API: POST /repairs/{id}/quotation/approve
  T->>API: POST /repairs/{id}/complete
  C->>API: POST /repairs/{id}/review
```

## 5. Security model

| Path | Access |
|---|---|
| `/api/auth/register`, `login`, `forgot-password`, `reset-password`, `config` | public |
| `GET /api/catalog/**`, `/api/parts/**`, `/api/technicians/**`, `/api/files/**`, `/api/impact`; `POST /api/diagnosis/preview`, `/api/parts/compare`, `/api/analysis/repair-vs-replace`, `/api/analysis/cost-estimate` | public |
| `/api/technician/**` | TECHNICIAN |
| `/api/admin/**` | ADMIN |
| everything else | authenticated, with extra per-method `@PreAuthorize` role checks and ownership checks in services |

* Passwords use BCrypt; tokens are HS256 JWTs with a configurable lifetime.
* Each token carries the user's `token_version`. `JwtAuthenticationFilter` compares it with the database on every
  request (a primary-key lookup) and also checks that the account is enabled, so logout-everywhere, password
  changes and admin suspension revoke tokens at once.
* Sign-in is rate limited per client IP, and accounts lock for 15 minutes after 5 consecutive wrong passwords.
  Failed attempts are saved even though the request fails (`noRollbackFor`).
* Password-reset links are 32 random bytes; only their SHA-256 hash is stored. They expire after 30 minutes,
  work once, and are invalidated when a newer link is requested.
* Customers can see only their own repairs. Technicians can see repairs they are or were assigned to. Admins can
  see everything. Only the customer (or an admin) can assign; only the assigned technician can inspect, quote and
  complete.
* Uploads are restricted to JPEG/PNG/WebP, checked by content type **and** magic number, stored under random UUID
  names, and served with `nosniff`.
* Self-registration as ADMIN is rejected.

## 6. Design decisions

* **Rules in the database, not in code.** Admins can tune the diagnosis without a deploy, and the engine stays a
  pure function that is easy to test.
* **Spec-based fitment as well as explicit records.** Explicit records are accurate but costly to maintain.
  Fitment keys let one part listing match every model that shares the connector or panel, and completed repairs
  promote those inferences to verified records.
* **Explainable scores.** Every recommendation and diagnosis returns its breakdown or evidence, so users can see
  why a technician is ranked first.
* **Flyway owns the schema.** Hibernate never alters tables. The H2 and test profiles run Hibernate schema
  validation against the migrated schema to catch mapping drift.
* **Database leases for jobs.** A `job_locks` row with an expiry acts as a lease, so scheduled jobs run once per
  tick across replicas without adding a dependency such as ShedLock or Quartz.
* **Events for side effects.** Notifications are published as domain events, so the core repair logic does not
  depend on how notifications are delivered. Email or SMS could be added as new listeners.
* **Estimate first, quotation after inspection.** The platform estimate (parts + labour + additional charges) is
  calculated from catalogue prices and stored when the request is submitted. The technician's quotation comes
  after inspecting the device and is compared with the stored estimate line by line.
* **One technician at a time.** Assignment replaces open bidding. It keeps the six stages simple to follow and
  explain, and the ranking still lets the customer compare technicians before choosing.
* **Redux for shared client state only.** The signed-in user, the unread-notification badge and the parts compare
  list are shared across pages, so they live in Redux Toolkit slices. Page data stays in components and the
  `useApi` hook.
