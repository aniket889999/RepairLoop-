# RepairLoop – Viva preparation guide

## 1. The project in one minute

RepairLoop helps people repair electronics instead of replacing them. A customer registers a device and describes
the problem. The platform then:
- ranks the likely problems with confidence scores, the reasons and the next steps;
- shows a cost estimate (parts + labour + additional charges) **before** the request is confirmed;
- lists only spare parts that fit the exact model;
- ranks technicians and explains each ranking.

The repair then moves through six tracked stages:
1. Request Submitted
2. Technician Assigned
3. Device Inspection
4. Quotation Provided
5. Repair in Progress
6. Repair Completed

At the quotation stage, the technician's final quotation is compared with the estimate line by line. An impact
dashboard counts the devices saved and the e-waste avoided, using real repair records.

**Stack:**
- React 19 + TypeScript + Redux Toolkit (Vite)
- Spring Boot 4 (Java 21) REST API, Spring Security + JWT, Spring Data JPA / Hibernate
- MySQL 8 with Flyway migrations
- Swagger / OpenAPI, Postman, JUnit 5

## 2. Team division

| Member | Responsibility | Where it is in the code |
|---|---|---|
| **Member 1 – Frontend** | React UI, TypeScript types, Redux Toolkit store, React Router, forms, cost-estimate and tracking pages, parts finder, impact dashboard, responsive layout | `frontend/src/pages`, `components`, `store`, `hooks`, `api`, `styles.css` |
| **Member 2 – Backend** | REST APIs, Spring Security + JWT, repair lifecycle and assignment, quotation management, exception handling, Swagger, Postman | `backend/.../web`, `security`, `service`, `common`, `docs/RepairLoop.postman_collection.json` |
| **Member 3 – Database & algorithms** | MySQL schema and migrations, sample data, diagnosis rules, compatibility matching, technician scoring, cost estimator, repair-vs-replace, JUnit tests, ER/UML docs | `db/migration`, `seed/`, `service/engine`, `src/test`, `docs/` |

## 3. Syllabus coverage (show these files)

### Frontend

| Topic | Where to show it |
|---|---|
| React components & JSX | `components/ui.tsx` (Card, Badge, Field, Stat), every file in `pages/` |
| Props and state | `RecommendationCard` gets `rec` and `onAssign` as props; `NewRepair` keeps form state with `useState` |
| Component composition | `Card` wraps children; `RepairDetail` is built from `StatusTimeline`, `DiagnosisList`, `CostBreakdown`, `CostComparisonTable`, `RecommendationCard` |
| Parent ↔ child communication | Parent → child: props. Child → parent: `RecommendationCard.onAssign`, `DeviceModelPicker.onChange`, `QuotationForm.onDone` callbacks |
| React Router | `App.tsx` (lazy routes, `RequireRole` guard), `Layout.tsx` (`NavLink`, `Outlet`), `useParams` in `RepairDetail` |
| Forms and events | `NewRepair` (submit → review step → confirm), `QuotationForm` in `RepairDetail`, the filters in `PartsFinder` |
| **Redux Toolkit** | `store/index.ts` (`configureStore`, typed hooks); `authSlice.ts` (async thunks for login, register, session restore); `notificationsSlice.ts` (unread badge); `compareSlice.ts` (parts compare list); `main.tsx` (`<Provider>`); `store/store.test.ts` |
| TypeScript | `api/types.ts` mirrors every backend DTO; typed props everywhere; `tsc -b` runs in CI |
| Hooks | `useState`, `useEffect`, `useMemo`, `useCallback` in pages |
| Custom hooks | `api/useApi.ts` (load / error / reload), `hooks/useDebouncedValue.ts`, `hooks/useRepairPreview.ts` (live diagnosis + cost estimate), `useAuth` in `auth/AuthContext.tsx` |
| API integration | `api/client.ts` (fetch wrapper with the JWT header and problem-detail errors) |
| Reusability | `CostBreakdown` and `DiagnosisList` are used on both NewRepair and RepairDetail; `RepairTable` on three dashboards |
| Performance | Lazy-loaded routes (code splitting), debounced API calls while typing, `useMemo`, stale responses ignored in `useRepairPreview` |
| Responsive UI | `styles.css` media queries at 900 px and 600 px; tables become stacked cards on phones (`table-responsive` with `data-label`) |

### Backend

| Topic | Where to show it |
|---|---|
| Spring Boot REST | `web/*Controller.java`, e.g. `RepairController` (`/assign`, `/inspect`, `/quotation`, `/quotation/approve`, `/complete`) |
| Spring Security | `security/SecurityConfig.java` (public vs authenticated routes) and `@PreAuthorize` role checks on controller methods |
| JWT | `security/JwtService.java` (issue / verify, version claim), `JwtAuthenticationFilter.java` (checked on every request) |
| JPA / Hibernate | `domain/*` entities with relationships, `repository/*` Spring Data interfaces (derived queries such as `findByStatusAndUpdatedAtBefore`) |
| MySQL CRUD | Devices (`DeviceController`), parts / models / compatibility / rules (`AdminController`), repairs |
| Exception handling | `common/ApiException.java` and `common/GlobalExceptionHandler.java` → RFC 9457 problem details with per-field validation errors |
| Validation | Bean Validation on DTO records (`@NotBlank`, `@Size`, `@PositiveOrZero`) in `web/dto/*` |
| JUnit testing | `src/test`: engine unit tests (`CostEstimatorTest`, `TechnicianScorerTest`, `DiagnosisEngineTest`, `CompatibilityMatcherTest`, `RepairReplaceCalculatorTest`, `RepairStatusTest`) and MockMvc integration tests (`RepairFlowIntegrationTest`, `AccountSecurityIntegrationTest`) |
| Postman | `docs/RepairLoop.postman_collection.json`: 52 requests in 8 folders; login saves tokens, and the lifecycle folder runs the six stages in order |
| Swagger | `config/OpenApiConfig.java`; open <http://localhost:8080/swagger-ui.html> |

## 4. Five-minute demo script

1. **Home → Impact** (no login): the impact dashboard comes from database records, with estimates labelled.
2. **Parts finder:** choose Laptop → Lenovo → LOQ 15IRH8.
   - Filter by Keyboard, OEM, in stock only, and sort by price.
   - Point out the price comparison table and the availability badges.
   - Tick two parts and compare them.
3. **Sign in as `customer@repairloop.dev`.** Open **New repair**:
   - Choose a device and pick symptoms. The diagnosis and cost estimate update live.
   - Change the part grade and watch the estimate change.
   - Click **Review estimate**, tick auto-assign or leave it, then confirm.
4. **Open repair #1** (Submitted):
   - Show the recommendations, their reasons and estimated costs.
   - Assign a technician. The timeline moves to stage 2.
5. **Open repair #7** (Quotation Provided):
   - Show the inspection findings and the estimate-vs-quotation table.
   - Approve it: the repair moves to stage 5.
6. **Sign in as `priya@repairloop.dev`:** the dashboard groups jobs by stage, showing the next step for each.
7. **Sign in as `admin@repairloop.dev`:** show statistics, the queue of repairs waiting for a technician, and the
   diagnosis rules editor.
8. **Swagger UI and Postman:** run the "6. Six-stage lifecycle" folder.

## 5. Likely questions

**Is the diagnosis AI?**
No. It is a weighted rule engine (`DiagnosisEngine`):
- Each selected symptom adds its rule weight to a repair category.
- Keywords in the description add half weight, and negated phrases are ignored.
- The scores are normalised to percentages.
- The explanation lists the matched inputs, and the next steps come from the category.

Admins can edit the rules without redeploying.

**How is the cost estimate calculated?**
`CostEstimator`:
- **Parts:** the chosen compatible part, otherwise the cheapest compatible part in stock.
- **Labour:** standard hours for the repair type × hourly rate. The rate is the median rate of matching
  technicians, or a chosen technician's own rate.
- **Additional charges:** the device's inspection fee + 5% of the parts cost for consumables.
- **Total and range:** parts + labour + additional, shown with a ±15% range.

When the quotation arrives, the comparison verdict is IN_LINE (within ±15%), ABOVE_ESTIMATE or BELOW_ESTIMATE.

**How are technicians ranked?**
`TechnicianScorer` adds up weighted factors:

| Factor | Weight | How it is scored |
|---|---|---|
| Rating | 0.25 | Bayesian average, so one 5★ review does not beat fifty 4.5★ reviews |
| Expertise | 0.25 | 75% skill coverage + 25% device type |
| Estimated charges | 0.20 | Cheapest candidate ÷ this candidate |
| Availability | 0.15 | Free job slots |
| Experience | 0.10 | Years + completed jobs |
| Distance | 0.05 | Decays with distance |

Each recommendation also lists plain-language reasons.

**How does the parts finder know a part fits?**
`CompatibilityMatcher`:
- An explicit compatibility record (verified or listed) is used first.
- Otherwise, every `fit:` spec of the part must equal the model's spec (for example the display connector).
- Completed repairs turn an inferred fit into a verified record.
- Parts that do not fit are never returned.

**Why Redux if you already have hooks?**
The signed-in user, the unread-notification count and the compare list are needed on many pages, so they live in
the store. Page data stays local (the `useApi` hook), which keeps the store small.

**How does JWT logout work if JWTs are stateless?**
- Each token carries the user's `token_version`.
- The filter compares it with the database on every request.
- "Sign out everywhere", a password change or suspension increments the version, so old tokens stop working at once.

**How are the stages enforced?**
- `RepairStatus` declares the allowed transitions.
- Every change goes through `RepairLifecycleService.transition()`. It rejects illegal moves with HTTP 409, writes
  a `repair_tracking` row and publishes an event that creates notifications.
- The UI only shows the buttons listed in `allowedActions` from the API.

**What happens if a technician declines or a quotation is rejected?**
- The assignment ends as DECLINED or RELEASED, and the request goes back to Request Submitted.
- That technician cannot be reassigned to the same request.
- The customer picks another technician from the recommendations.

**Why Flyway?**
- The schema is versioned SQL that is reviewed like code.
- Hibernate only validates it.
- V3 migrated old data to the six stages without losing history.

**Where are the tests?**
- 38 backend tests (`./mvnw test`) and 8 frontend tests (`npm test`).
- A 29-step API smoke test (`scripts/smoke-test.sh`) that runs in CI against MySQL 8.
- The Postman collection.

## 6. Honest limitations (say these before you are asked)

- The catalogue and prices are sample data, not a live supplier feed.
- E-waste and CO₂ figures use typical per-device weights, so they are estimates.
- Notifications are in-app (plus email if SMTP is configured). There are no push notifications or live updates;
  pages refresh on actions and the badge polls every 30 s.
- There are no payments, by design for the scope of the course.
