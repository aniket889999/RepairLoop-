# RepairLoop – Database design

MySQL 8 (MySQL 5.7 also works), InnoDB, `utf8mb4`. Flyway owns the schema:

| Migration | What it adds |
|---|---|
| `V1__schema.sql` | Core tables: users, catalogue, parts, technicians, repairs, quotations, tracking, reviews, rules, notifications |
| `V2__account_security.sql` | Token version and lockout columns on `users`; `password_reset_tokens`; `job_locks` |
| `V3__six_stage_lifecycle.sql` | Stored cost estimate on `repair_requests`; additional charges and inspection findings on quotations; `diagnosis_results`; `technician_assignments`; maps old statuses to the six stages |

Hibernate only validates the mapping (`ddl-auto: validate` in tests), so the SQL files are the single source of
truth. The ER diagram is in [ARCHITECTURE.md](ARCHITECTURE.md#2-entityrelationship-diagram).

## 1. Required entities → tables

| Entity in the project plan | Table | Note |
|---|---|---|
| Users | `users` | One row per account; `role` is `CUSTOMER`, `TECHNICIAN` or `ADMIN` |
| Customers | `users` (role `CUSTOMER`) | No separate table, so customer data is never duplicated |
| Technicians | `technicians` (+ `technician_skills`, `technician_device_categories`) | 1 : 1 profile for a `TECHNICIAN` user |
| Devices | `devices` → `device_models` (+ `device_model_specs`) | A customer's device points at a catalogue model |
| Repair Requests | `repair_requests` (+ `repair_request_symptoms`, `repair_request_images`) | Holds the current stage and the stored platform estimate |
| Diagnosis Results | `diagnosis_results` | Ranked problems with confidence, saved when the request is submitted |
| Spare Parts | `parts` (+ `part_specs`), `compatibility` | Price, stock, quality, warranty; model ↔ part fitment |
| Technician Assignments | `technician_assignments` | Every assignment with its outcome (active, declined, released, completed, cancelled) |
| Quotations | `repair_estimates` | The technician's final quotation after inspection |
| Repair Status History | `repair_tracking` | One row per stage change: from, to, who, when, note |
| Notifications | `notifications` | In-app notifications (also emailed when SMTP is configured) |

Supporting tables: `reviews`, `diagnosis_rules` (the rule base admins edit), `password_reset_tokens`, `job_locks`.

## 2. Tables, keys and relationships

PK = primary key, FK = foreign key, UK = unique key. Every main table also has `created_at` and `updated_at`.

### users
| Column | Type | Key / rule |
|---|---|---|
| id | BIGINT | PK, auto increment |
| full_name | VARCHAR(100) | not null |
| email | VARCHAR(150) | UK `uk_users_email` |
| password_hash | VARCHAR(255) | BCrypt |
| phone | VARCHAR(20) | |
| role | VARCHAR(20) | CUSTOMER / TECHNICIAN / ADMIN |
| enabled | BOOLEAN | admin can disable |
| token_version, failed_login_attempts, locked_until | INT, INT, DATETIME | token revocation and lockout (V2) |

### technicians
| Column | Type | Key / rule |
|---|---|---|
| id | BIGINT | PK |
| user_id | BIGINT | FK → users.id, UK (one profile per user) |
| business_name, bio, city | VARCHAR | |
| latitude, longitude | DOUBLE | used for distance in the ranking |
| years_experience | INT | experience factor |
| labour_rate | DECIMAL(10,2) | hourly rate, used for the technician's own cost estimate |
| available, max_active_jobs | BOOLEAN, INT | availability factor |
| verified | BOOLEAN | set by an admin |
| avg_rating, rating_count, completed_jobs | DOUBLE, INT, INT | recomputed from reviews and completions |

`technician_skills (technician_id FK, skill)` and `technician_device_categories (technician_id FK, device_category)`
have composite PKs and cascade on delete.

### device_models, devices
| Table | Columns | Keys |
|---|---|---|
| device_models | id, category, brand, model_name, release_year, replacement_cost | PK id; UK (brand, model_name) |
| device_model_specs | device_model_id, spec_key, spec_value | PK (device_model_id, spec_key); FK → device_models |
| devices | id, owner_id, device_model_id, nickname, serial_number, purchase_year | PK id; FK owner_id → users; FK device_model_id → device_models |

### parts, part_specs, compatibility
| Table | Columns | Keys |
|---|---|---|
| parts | id, name, part_number, category, device_category, brand, quality (OEM/COMPATIBLE/REFURBISHED), price, stock, supplier_name, warranty_months, description | PK id; UK part_number |
| part_specs | part_id, spec_key, spec_value | PK (part_id, spec_key); FK → parts. Keys starting `fit:` are fitment rules |
| compatibility | id, device_model_id, part_id, verified, notes | PK id; UK (device_model_id, part_id); FKs → device_models, parts |

### repair_requests
| Column | Type | Key / rule |
|---|---|---|
| id | BIGINT | PK |
| customer_id | BIGINT | FK → users.id |
| device_id | BIGINT | FK → devices.id |
| title, description | VARCHAR | |
| status | VARCHAR(30) | one of the six stages or CANCELLED; indexed |
| primary_category, diagnosis_confidence | VARCHAR, INT | top diagnosis result |
| assigned_technician_id | BIGINT | FK → technicians.id (current technician) |
| accepted_estimate_id | BIGINT | FK → repair_estimates.id (approved quotation) |
| estimated_part_id | BIGINT | FK → parts.id (part used for the estimate) |
| estimated_parts_cost, estimated_labour_cost, estimated_additional_cost, estimated_total_cost | DECIMAL(12,2) | platform estimate, stored at submission |
| latitude, longitude, completed_at | | |

`repair_request_symptoms (repair_request_id, symptom_code)` and `repair_request_images (repair_request_id, position,
file_name)` are child tables with composite PKs.

### diagnosis_results
| Column | Type | Key / rule |
|---|---|---|
| id | BIGINT | PK |
| repair_request_id | BIGINT | FK → repair_requests.id, cascade delete |
| rank_no | INT | UK (repair_request_id, rank_no) |
| repair_category | VARCHAR(30) | |
| confidence | INT | 0–100 |
| score | DOUBLE | raw rule score |
| evidence | VARCHAR(1000) | matched symptoms and keywords |

### technician_assignments
| Column | Type | Key / rule |
|---|---|---|
| id | BIGINT | PK |
| repair_request_id | BIGINT | FK → repair_requests.id |
| technician_id | BIGINT | FK → technicians.id; index (technician_id, status) |
| assigned_by_id | BIGINT | FK → users.id (customer, admin, or null for auto-assign) |
| status | VARCHAR(20) | ACTIVE, DECLINED, RELEASED, COMPLETED, CANCELLED |
| match_score, estimated_cost | DOUBLE, DECIMAL | ranking at the time of assignment |
| note, ended_at | | |

### repair_estimates (quotations)
| Column | Type | Key / rule |
|---|---|---|
| id | BIGINT | PK |
| repair_request_id | BIGINT | FK → repair_requests.id |
| technician_id | BIGINT | FK → technicians.id; UK (repair_request_id, technician_id) |
| part_id | BIGINT | FK → parts.id (optional) |
| inspection_findings | VARCHAR(1000) | what the inspection found |
| parts_cost, labour_cost, additional_charges, total_cost | DECIMAL(12,2) | total = parts + labour + additional |
| additional_charges_note | VARCHAR(300) | |
| estimated_days, warranty_days | INT | |
| status | VARCHAR(20) | PENDING, ACCEPTED, REJECTED, WITHDRAWN, EXPIRED |
| valid_until | DATETIME | |

### repair_tracking, reviews, notifications, diagnosis_rules
| Table | Columns | Keys |
|---|---|---|
| repair_tracking | id, repair_request_id, from_status, to_status, note, changed_by_id | PK id; FK → repair_requests; FK changed_by_id → users |
| reviews | id, repair_request_id, customer_id, technician_id, rating, comment | PK id; UK repair_request_id; CHECK rating 1–5; FKs → repair_requests, users, technicians |
| notifications | id, recipient_id, title, message, link, is_read | PK id; FK → users (cascade); index (recipient_id, is_read) |
| diagnosis_rules | id, device_category, symptom_code, symptom_label, repair_category, weight, keywords | PK id; index symptom_code |

## 3. Relationship summary

| Relationship | Cardinality | Enforced by |
|---|---|---|
| User → Technician profile | 1 : 0..1 | `technicians.user_id` FK + UK |
| User (customer) → Devices | 1 : N | `devices.owner_id` |
| Device model → Devices | 1 : N | `devices.device_model_id` |
| Device model ↔ Part | M : N | `compatibility` (UK on the pair) |
| Device → Repair requests | 1 : N (one open at a time, checked in the service) | `repair_requests.device_id` |
| Repair request → Diagnosis results | 1 : N | `diagnosis_results.repair_request_id` |
| Repair request → Assignments | 1 : N (at most one ACTIVE, checked in the service) | `technician_assignments.repair_request_id` |
| Repair request → Quotations | 1 : N | `repair_estimates.repair_request_id` |
| Repair request → Status history | 1 : N | `repair_tracking.repair_request_id` |
| Repair request → Review | 1 : 0..1 | `reviews.repair_request_id` UK |
| User → Notifications | 1 : N | `notifications.recipient_id` |

## 4. Sample records

From the demo data (`SEED_DEMO_DATA=true`): repair #7, a cracked iPad screen, waiting for the customer to approve
the quotation. Amounts are in rupees.

**repair_requests**

| id | customer_id | device_id | status | primary_category | assigned_technician_id | estimated_part_id | estimated_parts_cost | estimated_labour_cost | estimated_additional_cost | estimated_total_cost |
|---|---|---|---|---|---|---|---|---|---|---|
| 7 | 8 (Aarav Mehta) | 7 | QUOTATION_PROVIDED | SCREEN | 2 (MobileMedic) | 36 | 2400.00 | 862.50 | 270.00 | 3532.50 |

Labour 862.50 = 1.5 h × ₹575 (median rate of matching technicians). Additional 270 = ₹150 tablet inspection fee +
5 % of the part (₹120).

**diagnosis_results**

| id | repair_request_id | rank_no | repair_category | confidence | evidence |
|---|---|---|---|---|---|
| … | 7 | 1 | SCREEN | 100 | Symptom: Cracked or broken screen |

**technician_assignments**

| id | repair_request_id | technician_id | assigned_by_id | status | match_score | estimated_cost |
|---|---|---|---|---|---|---|
| 6 | 7 | 2 | 8 | ACTIVE | 85.64 | 3345.00 |

**repair_estimates (quotation)**

| id | repair_request_id | technician_id | part_id | inspection_findings | parts_cost | labour_cost | additional_charges | total_cost | status |
|---|---|---|---|---|---|---|---|---|---|
| 5 | 7 | 2 | 36 | Digitizer glass cracked; LCD and home button undamaged. | 2400.00 | 900.00 | 250.00 | 3550.00 | PENDING |

**repair_tracking**

| repair_request_id | from_status | to_status | changed_by | note |
|---|---|---|---|---|
| 7 | – | SUBMITTED | Aarav Mehta | Rule-based diagnosis: Screen / display (100% confidence). Estimated cost ₹3532.50. |
| 7 | SUBMITTED | TECHNICIAN_ASSIGNED | Aarav Mehta | Assigned to MobileMedic (match score 86/100, estimated ₹3345.00) |
| 7 | TECHNICIAN_ASSIGNED | INSPECTION | Priya Sharma | Device received; inspection started |
| 7 | INSPECTION | QUOTATION_PROVIDED | Priya Sharma | Quotation ₹3550.00 (platform estimate ₹3532.50, +0.5%) |

The demo set has 9 repairs covering every stage (submitted, assigned, inspection, quotation, in progress,
completed ×3, cancelled). The catalogue has 22 device models, 47 parts, 34 compatibility records and 58 diagnosis
rules; this is sample data, not a real supplier catalogue.

## 5. Useful queries for the viva

```sql
-- Six-stage history of one repair
SELECT t.created_at, t.from_status, t.to_status, u.full_name, t.note
FROM repair_tracking t LEFT JOIN users u ON u.id = t.changed_by_id
WHERE t.repair_request_id = 7 ORDER BY t.created_at;

-- Estimate vs quotation for every quoted repair
SELECT r.id, r.estimated_total_cost, q.total_cost,
       ROUND((q.total_cost - r.estimated_total_cost) / r.estimated_total_cost * 100, 1) AS diff_pct
FROM repair_requests r JOIN repair_estimates q ON q.repair_request_id = r.id
WHERE q.status IN ('PENDING', 'ACCEPTED');

-- Parts that fit a model (explicit records)
SELECT p.name, p.quality, p.price, p.stock, c.verified
FROM compatibility c JOIN parts p ON p.id = c.part_id
WHERE c.device_model_id = 1 ORDER BY p.price;

-- Technician workload
SELECT t.business_name, COUNT(a.id) AS active_jobs
FROM technicians t LEFT JOIN technician_assignments a ON a.technician_id = t.id AND a.status = 'ACTIVE'
GROUP BY t.id, t.business_name;
```
