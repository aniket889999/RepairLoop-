# RepairLoop – Architecture notes

## 1. Layers

| Layer | Responsibility | Key classes |
|---|---|---|
| Presentation | React SPA, role-based routing, typed API client | `frontend/src/App.tsx`, `api/client.ts`, `auth/AuthContext.tsx` |
| API | REST controllers, validation, problem-detail errors, OpenAPI | `web/*Controller`, `common/GlobalExceptionHandler` |
| Security | Stateless JWT, BCrypt, URL + method rules | `security/SecurityConfig`, `JwtAuthenticationFilter` |
| Business | Use cases, lifecycle state machine, events, notifications | `service/*Service`, `RepairLifecycleService`, `NotificationService` |
| Algorithms | Pure, unit-tested decision logic | `service/engine/*` |
| Persistence | JPA entities, repositories, Flyway migrations | `domain/*`, `repository/*`, `db/migration` |
| Automation | Seeders and scheduled jobs (cluster-safe via a database lease) | `seed/*`, `jobs/ScheduledJobs`, `jobs/JobLock` |
| Storage | Uploads on local disk or S3-compatible object storage | `storage/*` |
| Email | SMTP delivery for resets and notifications, asynchronous | `service/EmailService` |

## 2. Entity–relationship diagram

```mermaid
erDiagram
  USERS ||--o{ DEVICES : owns
  USERS ||--o| TECHNICIANS : "has profile"
  DEVICE_MODELS ||--o{ DEVICES : "is model of"
  DEVICE_MODELS ||--o{ DEVICE_MODEL_SPECS : has
  DEVICE_MODELS ||--o{ COMPATIBILITY : ""
  PARTS ||--o{ COMPATIBILITY : ""
  PARTS ||--o{ PART_SPECS : has
  USERS ||--o{ REPAIR_REQUESTS : submits
  DEVICES ||--o{ REPAIR_REQUESTS : "is repaired in"
  TECHNICIANS ||--o{ REPAIR_REQUESTS : "assigned to"
  REPAIR_REQUESTS ||--o{ REPAIR_ESTIMATES : receives
  TECHNICIANS ||--o{ REPAIR_ESTIMATES : quotes
  PARTS ||--o{ REPAIR_ESTIMATES : "uses"
  REPAIR_REQUESTS ||--o| REPAIR_ESTIMATES : "accepted estimate"
  REPAIR_REQUESTS ||--o{ REPAIR_TRACKING : "status history"
  REPAIR_REQUESTS ||--o| REVIEWS : "reviewed by"
  TECHNICIANS ||--o{ REVIEWS : receives
  USERS ||--o{ NOTIFICATIONS : receives
  USERS ||--o{ PASSWORD_RESET_TOKENS : requests

  USERS { bigint id PK; varchar email UK; varchar password_hash; varchar role; boolean enabled; int token_version; int failed_login_attempts; datetime locked_until }
  PASSWORD_RESET_TOKENS { bigint id PK; bigint user_id FK; varchar token_hash UK; datetime expires_at; datetime used_at }
  DEVICE_MODELS { bigint id PK; varchar category; varchar brand; varchar model_name; decimal replacement_cost }
  PARTS { bigint id PK; varchar part_number UK; varchar category; varchar device_category; varchar quality; decimal price; int stock }
  COMPATIBILITY { bigint id PK; bigint device_model_id FK; bigint part_id FK; boolean verified }
  TECHNICIANS { bigint id PK; bigint user_id FK; double latitude; double longitude; decimal labour_rate; double avg_rating; boolean available }
  REPAIR_REQUESTS { bigint id PK; bigint customer_id FK; bigint device_id FK; varchar status; varchar primary_category; bigint assigned_technician_id FK }
  REPAIR_ESTIMATES { bigint id PK; bigint repair_request_id FK; bigint technician_id FK; decimal total_cost; varchar status; datetime valid_until }
  REPAIR_TRACKING { bigint id PK; bigint repair_request_id FK; varchar from_status; varchar to_status; bigint changed_by_id FK }
  REVIEWS { bigint id PK; bigint repair_request_id FK; int rating }
  DIAGNOSIS_RULES { bigint id PK; varchar device_category; varchar symptom_code; varchar repair_category; int weight }
```

Specs, skills, symptoms and images are stored in child tables (`*_specs`, `technician_skills`,
`repair_request_symptoms`, `repair_request_images`) to keep the schema normalised. `job_locks` (one row per scheduled job) is infrastructure and not shown.

## 3. Repair lifecycle

```mermaid
stateDiagram-v2
  [*] --> SUBMITTED : customer submits
  SUBMITTED --> DIAGNOSED : automatic rule-based diagnosis
  DIAGNOSED --> ESTIMATE_PROVIDED : first quotation (automatic)
  ESTIMATE_PROVIDED --> DIAGNOSED : all quotations expired/withdrawn (automatic)
  ESTIMATE_PROVIDED --> ESTIMATE_APPROVED : customer accepts a quotation
  ESTIMATE_APPROVED --> IN_PROGRESS : technician starts
  IN_PROGRESS --> COMPLETED : technician completes
  SUBMITTED --> CANCELLED
  DIAGNOSED --> CANCELLED
  ESTIMATE_PROVIDED --> CANCELLED
  ESTIMATE_APPROVED --> CANCELLED
  COMPLETED --> [*]
  CANCELLED --> [*]
```

Every transition goes through `RepairLifecycleService.transition()`, which:
1. rejects transitions not declared in `RepairStatus.allowedNext()` (HTTP 409),
2. writes a `repair_tracking` row (actor = user, or *null* for the system),
3. publishes `StatusChanged`, which `NotificationService` turns into in-app notifications.

## 4. Submitting a repair (sequence)

```mermaid
sequenceDiagram
  actor C as Customer
  participant FE as React
  participant API as RepairController
  participant RS as RepairService
  participant DE as DiagnosisEngine
  participant LC as LifecycleService
  participant NS as NotificationService
  participant TS as TechnicianScorer
  C->>FE: choose device, symptoms, description, location
  FE->>API: POST /api/diagnosis/preview (live, debounced)
  FE->>API: POST /api/repairs
  API->>RS: create()
  RS->>LC: recordCreated (SUBMITTED)
  RS->>DE: diagnose(symptoms, description)
  RS->>LC: transition(DIAGNOSED, system)
  RS-->>NS: RepairSubmitted event
  NS->>TS: rank technicians
  NS->>NS: notify top 3 technicians
  API-->>FE: 201 RepairDetail
  FE->>API: POST /api/repairs/{id}/images (multipart)
```

## 5. Security model

| Path | Access |
|---|---|
| `/api/auth/register`, `login`, `forgot-password`, `reset-password`, `config` | public |
| `GET /api/catalog/**`, `/api/parts/**`, `/api/technicians/**`, `/api/files/**`; `POST /api/diagnosis/preview`, `/api/parts/compare`, `/api/analysis/repair-vs-replace` | public |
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
* Customers can see only their own repairs. Technicians can see open jobs, jobs they quoted for and jobs assigned
  to them. Admins can see everything.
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
