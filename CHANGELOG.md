# Changelog

How RepairLoop grew, newest first. Dates are commit dates.

## 4 – Final project plan (8 Dec 2026)

- Repair tracking with exactly six stages:
  1. Request Submitted
  2. Technician Assigned
  3. Device Inspection
  4. Quotation Provided
  5. Repair in Progress
  6. Repair Completed

  A technician is assigned from the ranked recommendations or auto-assigned. Declines and rejected quotations send
  the request back to stage 1.
- Repair cost estimator: parts + labour + additional charges, shown before the customer confirms, then compared
  with the technician's final quotation.
- Smart diagnosis with confidence levels, the reason for each suggestion, and next steps; results are stored.
- Spare-parts finder: search, filters, sorting, availability status and price comparison. Only compatible parts
  are shown.
- Technician ranking includes experience and each technician's own estimated charge, and explains every
  recommendation.
- E-waste impact dashboard computed from repair records.
- Redux Toolkit store, custom hooks, reusable components, mobile-friendly tables.
- Flyway V3 migration; database, UML, viva and testing documents.
- Follow-ups:
  - tests for the rejected-quotation path and the experience score;
  - next-step hints for customers;
  - form validation before the review step;
  - stepper accessibility;
  - impact link on the home page;
  - `.editorconfig`;
  - `make reset-dev-db`.

## 3 – Launch hardening (7 Dec 2026)

- Token revocation (sign out everywhere), account lockout, per-IP rate limiting.
- Password reset by email link and change password.
- Email notifications over SMTP.
- Scheduled jobs that run once across several servers (database lease).
- Security headers in nginx.
- Dependabot.

## 2 – Full platform (7 Dec 2026)

- React + TypeScript frontend, MySQL with Flyway, and Docker Compose.
- Diagnosis engine, compatibility matching, technician ranking and repair-vs-replace analysis.
- Customer, technician and admin dashboards.
- GitHub Actions CI with an end-to-end smoke test.

## 1 – Prototype (13 Oct – 4 Nov 2026)

- Spring Boot setup.
- User registration and login with JWT.
- Repair request creation and status workflow.
- First frontend.
