# RepairLoop – Final testing checklist

Each item from the project plan's testing checklist, how it is checked, and the result of the last full run
(8 Dec 2026).

**How to re-run:**
- Automated suites: `make test` (backend + frontend).
- End-to-end API test: `make smoke`, or `scripts/smoke-test.sh <base-url>`.
- Postman: import `docs/RepairLoop.postman_collection.json` and run it with the Collection Runner.

| # | Check | How it is checked | Result |
|---|---|---|---|
| 1 | User registration and login | `AccountSecurityIntegrationTest`, `RepairFlowIntegrationTest.securityRules`, smoke steps 2–3, Postman folder 1 | ✅ Pass |
| 2 | Authentication and authorisation | 401 without a token, 403 for the wrong role (customer → admin API, technician → assign), revoked tokens rejected after "sign out everywhere"; lockout and rate limit tests | ✅ Pass |
| 3 | Device management | Add / list devices in the integration test, smoke test and Postman; device picker in the browser | ✅ Pass |
| 4 | Repair request creation | Integration test (plus the duplicate-open-request conflict), smoke test, NewRepair page in the browser (review step → confirm) | ✅ Pass |
| 5 | Smart diagnosis | `DiagnosisEngineTest` (weights, keywords, negation); the integration test checks the explanation and next steps; live preview in the browser | ✅ Pass |
| 6 | Spare-part compatibility | `CompatibilityMatcherTest`; integration test `partsFinderReturnsOnlyCompatiblePartsWithFilters` (only compatible parts, category filter, price sort, max price); parts finder filters in the browser | ✅ Pass |
| 7 | Technician recommendation | `TechnicianScorerTest` (order, Bayesian rating, cost, availability, distance); the integration test checks reasons and estimated cost; assign from the list in the browser | ✅ Pass |
| 8 | Repair cost estimation | `CostEstimatorTest` (parts + labour + additional = total, range, service-only repairs, comparison verdicts); `/api/analysis/cost-estimate` in the smoke test and Postman (a test checks the sum); estimate shown before confirming in the browser | ✅ Pass |
| 9 | Repair vs replace | `RepairReplaceCalculatorTest`; integration test (uses the quotation cost); smoke test | ✅ Pass |
| 10 | Repair status tracking | `RepairStatusTest` (six stages, no skipping); the integration test asserts the exact history including a decline; smoke test "all six stages tracked"; stepper in the browser | ✅ Pass |
| 11 | Admin management | `adminCanManageCatalogueAndSeeStats`; Postman folder 8; admin repairs queue with "Assign technician" | ✅ Pass |
| 12 | MySQL database operations | Smoke test (29/29) and Postman replay (0 failures) against **MySQL 5.7.24**. Flyway V1→V2→V3 upgrade of existing data checked on MySQL and H2 (old statuses mapped, all repairs load). Fresh MySQL database: 3 migrations applied, 9 demo repairs seeded | ✅ Pass |
| 13 | React–Spring Boot API integration | Browser walk-through on the Vite dev server against the API: sign in, new repair with live estimate, assign, quotation approval view, parts finder filters, impact page, technician dashboard | ✅ Pass |
| 14 | Postman API testing | 52 requests in 8 folders; all requests replayed in order against H2 and MySQL with 0 failures (signup / password-change / alternative-path requests are run separately because they change state) | ✅ Pass |
| 15 | Desktop and mobile responsiveness | Checked at desktop width and at 375 px (mobile preset): no horizontal overflow, tables collapse into labelled cards, stat tiles go two per row, stepper goes two per row | ✅ Pass |

## Totals from the last run

| Suite | Result |
|---|---|
| Backend JUnit (`./mvnw test`) | 38 tests, 0 failures |
| Frontend (`npm run typecheck`, `npm test`, `npm run build`) | typecheck clean, 8 tests passed, production build OK |
| API smoke test on H2 | 29 / 29 |
| API smoke test on MySQL 5.7.24 | 29 / 29 |
| Postman collection replay (H2 and MySQL) | 45 requests run in order, 0 failures |

## Not covered by automated tests

- Browser end-to-end tests (Playwright / Cypress) are not set up; the UI was checked by hand as listed above.
- The CI pipeline runs the smoke test on MySQL 8. MySQL 5.7 was checked locally for this run.
- Email delivery is checked in log mode (no SMTP server in development).
