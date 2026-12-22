# InternConnect — Development Progress & Handoff Log

> **Last updated:** 2026-12-22  
> **Current hardening branch:** `audit/hardening-and-integration-v2` (PR #2; draft; not merged)  
> **Latest verified CI revision:** `586862fb68655d37ceede21954409aebdfc3f9be` — Java 17 Maven tests and frontend JS syntax checks passed. Email verification endpoints/UI and subscription expiry status updates are awaiting CI.  
> **Important:** CI success verifies compilation/tests and JavaScript syntax only. It does not establish live PostgreSQL migration, SMTP delivery, Razorpay transactions/webhooks, browser E2E, or production deployment.

> **Repository root:** `.` (portable local Git repository — no dependency on any AI coding agent or conversation history)  
> **Architectural blueprint:** [`implementation_plan.md`](./implementation_plan.md)  
> **Setup instructions:** [`README.md`](./README.md)

This document is the single source of truth for what exists, what has actually been verified, what is still incomplete, and what to do next. Update it after every major development phase.

---

## 1. Completed Features (Code Written in Repository)

> **Important distinction:** "Written" means source code exists cleanly in this repo. Runtime verification against Maven + PostgreSQL has **not** yet run in the original build environment because `mvn`, `psql`, and `docker` were not on PATH there. See **Section 5 (Build & Test Status)** for exact verification evidence.

### Frontend (`frontend/` — 21 files)
- **Design system & layout:** Internshala-inspired light marketplace theme (`tokens.css`, `base.css`, `components.css`, `pages.css`), centered `1160px` container, sticky navbar, mobile drawer, inline SVG icon helper (`icons.js`, zero emoji icons), responsive breakpoints (`1024px`, `768px`, `480px`).
- **API client (`assets/js/api.js`):** REST client targeting `/api/v1` (configurable via `<meta name="ic-api-base">`), Bearer JWT injection, automatic refresh-token rotation on `401`, Blob download support, honest network/error reporting (never fakes login or payment success).
- **Multilingual UI (`assets/js/i18n.js`):** 46 translated UI keys across all 6 languages (`en`, `es`, `hi`, `pt`, `zh`, `fr`), 0 missing keys; French selection triggers the explicit email OTP modal when signed in.
- **Pages (all 12 HTML pages wired to live API paths):**
  - `index.html` — public homepage, search tabs (internships/jobs/WFH/part-time), categories, live featured/recent/remote/part-time sections, companies, career resources, footer.
  - `pages/internships.html` — 2-column split (left filter sidebar, right cards feed), active filter chips, sort selector, pagination, mobile filter toggle.
  - `pages/internship-detail.html` — full listing view, sticky Apply/Save sidebar, application modal with cover letter & availability validation.
  - `pages/auth.html` — Student/Recruiter login & registration, Chrome OTP challenge step, forgot-password / recovery OTP flow.
  - `pages/student-dashboard.html` — overview stats, applications by status, withdraw action, saved internships, full profile editor.
  - `pages/recruiter-dashboard.html` — stats overview, create/publish/pause/delete listings modal, applicant status updates, company profile editor.
  - `pages/public-space.html` — quota banner, post composer with visibility + media attachment, like/unlike, comments, report modal, student search & connection requests.
  - `pages/resume-builder.html` — 3 ATS-friendly templates (`classic`, `modern`, `compact`), live preview, save to backend, separate OTP + ₹50 Razorpay PDF export modal.
  - `pages/subscriptions.html` — 4-plan comparison, active usage card, Razorpay order trigger, payment/invoice history table.
  - `pages/security.html` — active sessions, logout-other-devices, trusted devices list/revoke, login history table.
  - `pages/notifications.html` — all/unread filter, mark read, mark all read.
  - `pages/admin.html` — real DB analytics cards, users suspension table, internship moderation queue, reports resolution, payments table, audit logs viewer.

### Backend (`backend/` — Java 17 + Spring Boot 3.3.5 + Maven, 95 Java files)
- **Database schema & seed:**
  - `V1__init_schema.sql` — 29 normalized PostgreSQL tables with foreign keys, check constraints, unique constraints, and indexes.
  - `V2__seed_data.sql` — 4 subscription plans (`FREE`, `BRONZE`, `SILVER`, `GOLD`), configurable Public Space rules in `app_settings`, and 3 clearly labelled `(Demo)` companies.
  - `V3__align_public_space_quotas.sql` — aligns the agreed 0 / 1 / 2–5 / 6–10 / >10 connection posting tiers.
- **Core infrastructure:** `InternConnectApplication`, `AppProperties`, `SecurityConfig` (stateless JWT, CORS, security headers, role rules), `JwtService`, `JwtAuthFilter`, `OpenApiConfig`, `GlobalExceptionHandler`, `ApiResponse`, `PageResponse`, `ApiException`, `CryptoUtil` (SHA-256, HMAC-SHA256, constant-time compare, 6-digit OTP, CSPRNG tokens), `RateLimitFilter`, `AuditLog` + `AuditService`, `MailService`, `FileStorageService`, `FileController`, `AdminBootstrapRunner`.
- **Auth, Security & Language:** `AuthController` (register, login, mobile 10 AM–1 PM IST enforcement, Chrome OTP challenge, refresh rotation, logout, non-enumerating 24h recovery request/reset), `OtpService` (hash storage, expiry, resend cooldown, max attempts, single-use invalidation), `SecurityController` (login history, sessions, logout-others, trusted devices), `LanguageController` (preference persistence + French OTP verification & audit log).
- **Profiles & Marketplace:** `StudentProfileController`, `CompanyController`, `InternshipController` (JPA Specification search/filters/sort/pagination, recruiter CRUD with ownership checks), `SavedInternshipController`.
- **Applications & Dashboards:** `ApplicationController` (duplicate prevention, transactional monthly quota check, status transitions, interview fields, notifications), `DashboardController` (real DB aggregates for students & recruiters).
- **Public Space & Moderation:** `PublicSpaceController` (configurable connection-based quotas from `app_settings`, visibility enforcement, text + image/video upload, edit/delete, likes, comments), `ConnectionController` (search, send/accept/reject, remove), `ReportController`.
- **Subscriptions, Payments & Resume Builder:** `RazorpayClientService` (HTTPS Orders API, HMAC-SHA256 signature verification, server-side captured-payment lookup), `SubscriptionQuotaService`, `SubscriptionController`, `PaymentController` (atomic webhook event claim, payment/order/amount/currency validation, server-side capture verification), `ResumePdfService` (Apache PDFBox 3), `ResumeController` (student-only save/edit + ₹50 PDF export gated behind OTP and verified `CAPTURED` payment). Razorpay Checkout is now loaded by subscription and resume pages.
- **Notifications & Admin:** `NotificationService`, `NotificationController`, `AdminController` (real analytics, user suspension, internship approval/rejection, report resolution, payments view, audit logs).

### Documentation & Local Ops
- `docker-compose.yml` (PostgreSQL 16 + Mailpit SMTP catch-all)
- `.env.example` (zero real secrets)
- `.gitignore` (blocks `.env`, secrets, `target/`, `uploads/`, IDE/OS files)
- `README.md`, `docs/DEPLOYMENT.md`, `implementation_plan.md`, `PROGRESS.md`

---

## 2. Partially Implemented Features

- **Email verification on signup:** `users.email_verified` column exists and `OtpService` supports email OTP, but a dedicated `/api/v1/auth/verify-email` token/OTP endpoint + UI flow for verifying a brand-new account email is not yet wired.
- **Public Space UI completeness:** Backend supports editing/deleting posts (`PUT/DELETE /posts/{id}`) and nested comment replies (`parentCommentId`). The Public Space UI now includes feed pagination, own-post edit/delete actions, and nested reply submission.
- **Recruiter applicant workflow:** Applicant review now displays cover letter, availability, portfolio and resume links, and includes interview date/time + notes saving through the existing status endpoint. Candidate review UI changes passed CI on the earlier revision; browser verification remains outstanding.

**Email verification:** Added authenticated request/verify endpoints under `/api/v1/security/email-verification/**`, reusing the OTP challenge service, and added verification controls to the security page. These changes are awaiting CI and real SMTP/browser verification.
- **Resume Builder multi-resume switcher:** Backend supports multiple saved resumes per student; frontend currently loads `list[0]`. Razorpay Checkout is loaded on both subscription and resume export pages.

**Subscription usage status:** `/subscriptions/me` now reports an expired paid subscription as `EXPIRED` rather than always returning `ACTIVE`; the effective quota still falls back to the Free plan.
- **Multilingual coverage:** Core UI chrome/nav/auth/common strings (46 keys) are translated in all 6 languages; deep form labels, table headers, dashboard subtitles, and server validation error keys inside individual subpages are still English-only.
- **Admin panel depth:** Backend/UI support analytics, user suspension, internship approval/rejection, report resolution, payments, and audit logs. Company verification toggle, refund initiation/tracking, and editing `app_settings` (Public Space quotas) from the UI are not yet added.
- **Trusted device registration:** `trusted_devices` entity, list, and revoke endpoints exist, but there is no automatic "trust this device" opt-in endpoint on login yet.
- **Dev seed listings:** `V2__seed_data.sql` seeds plans, `app_settings`, and 3 demo companies, but does **not** seed demo internships/students/recruiters (intentionally avoiding fabricated users/stats). Add an optional `dev`-profile seed script if sample listings are wanted for manual UI testing.

---

## 3. Pending Features (Not Started Yet)

- **Maven Wrapper (`mvnw` / `mvnw.cmd`):** Optional convenience so builds don't depend on a globally installed Maven binary.
- **Spring Boot integration tests (`@SpringBootTest` / MockMvc):** End-to-end API tests covering registration, login, Chrome OTP challenge, Asia/Kolkata mobile window, RBAC, internship CRUD, filters, duplicate application prevention, monthly quota enforcement, payment HMAC signature verification, webhook idempotency, resume export gating, Public Space quota enforcement, and admin access.
- **Frontend automated tests:** Playwright or browser E2E checks across desktop, tablet, and mobile viewports.
- **File upload endpoints for student avatar/resume & company logo:** `FileStorageService` exists and works for Public Space media, but dedicated avatar/resume PDF upload endpoints in `StudentProfileController` and logo upload in `CompanyController` are not yet wired.
- **Invoice PDF download & renewal/expiry scheduler:** `payments.invoice_number` is generated on capture; a downloadable invoice endpoint and scheduled job to expire overdue subscriptions (`ends_at < NOW()`) remain to be added.
- **Suspicious-login email alerts & throttling per account:** IP-based `RateLimitFilter` exists; per-account lockout/backoff after repeated failed passwords and automatic suspicious-login alert emails remain to be added.
- **Static frontend serving option / Nginx config:** Optional `Dockerfile` + Nginx config for single-command deployment.

---

## 4. Known Bugs / Risks to Check on First Compile

1. **Unverified Maven compilation:** `backend/` has **not** yet been compiled with `mvn compile` or `mvn test`. Minor compilation issues (e.g., missing import, Spring Boot 3.3 / Hibernate 6 strictness, or `LocalDate` query param conversion) may surface on the first Maven run.
2. **Spring Data JPA `password_reset_tokens` entity:** The table exists in `V1__init_schema.sql`, while recovery currently uses `otp_verifications` via `OtpService`. Decide whether to drop the unused table or use it for link-based reset tokens.
3. **`PaymentController` JSON field naming:** `VerifyReq` expects snake_case (`razorpay_order_id`, `razorpay_payment_id`, `razorpay_signature`) to match Razorpay's JS SDK callback payload directly — verify `ObjectMapper` doesn't override naming strategy.
4. **`PublicSpaceController.feed` pagination count:** Filtering `CONNECTIONS_ONLY` posts in memory after paging can return fewer than `size` items on a page and slightly overstate `totalElements` for non-connected viewers. Move visibility filtering into the JPA Specification/query for accurate counts.
5. **`ResumePdfService` non-ASCII fonts:** Standard PDFBox Helvetica (`Standard14Fonts`) strips non-ASCII characters (Hindi/Chinese/accented French/Spanish). Embed a Unicode TTF font (e.g., Noto Sans) before supporting multilingual PDF export.
6. **`FileController` public access:** `/api/v1/files/**` is currently `permitAll()`. Private student resumes should require authentication + ownership/recruiter authorization rather than sharing the public folder.
7. **`RateLimitFilter` deployment scope:** Expired minute buckets are pruned during traffic, but the limiter is process-local and resets on restart; use a shared Redis-backed limiter before multi-instance production.
8. **Static HTML opened directly via `file://`:** Browsers block or restrict `credentials: 'include'` CORS requests from `null` origin; always serve `frontend/` over HTTP (e.g., `python -m http.server 3000`).

---

## 5. Build & Test Status

| Check | Status | Details |
|---|---|---|
| GitHub Actions frontend JS syntax | **PASSED** | All `.js` and `.mjs` files under `frontend/` passed `node --check` on verified revision |
| Local HTML `src`/`href` integrity | **PASSED** | 138 local references checked, 0 broken links |
| i18n dictionary key parity | **PASSED** | All 6 languages (`en`, `es`, `hi`, `pt`, `zh`, `fr`) have 46/46 keys |
| Java static checks (package/brace balance) | **PASSED** | 95 `.java` files checked, 0 unbalanced braces |
| Secret scan prior to Git commit | **PASSED** | Zero real API keys, DB passwords, JWT secrets, or `.env` committed; `JwtService` fails fast if `JWT_SECRET` (< 32 bytes) is unset; `docker-compose.yml` requires `DB_PASSWORD` via `.env` |
| GitHub Actions Maven tests (Java 17) | **PASSED** | Latest verified revision `737e5bbfd9f09a57d85a14d00981406d826cc3f3`; later commits still need CI completion |
| Flyway migration vs PostgreSQL | **LOCAL STARTUP PASSED** | User confirmed Spring Boot started with local PostgreSQL after setting DB_PASSWORD and JWT_SECRET; verify Flyway V3 success in startup logs before release |
| Local browser smoke checks | **PARTIAL** | Homepage, student registration, dashboard, profile save and persistence were manually observed by the user; newer Public Space and recruiter UI changes await manual browser verification; marketplace, payment, and admin workflows remain unverified |
| Live API + automated browser E2E tests | **NOT VERIFIED** | No full integration/E2E suite currently exists |

### Backend Test Files Present
- `backend/src/test/java/com/internconnect/CryptoUtilTest.java` (HMAC-SHA256, OTP shape, SHA-256)
- `backend/src/test/java/com/internconnect/DomainLogicTest.java` (profile completion math, PDFBox PDF header check)

---

## 6. Remaining Work / Release Gate

The source branch has received security and payment hardening, but the following release gates remain. Do not mark production-ready until they are completed:

1. **Configure tool paths / start PostgreSQL:**
   - Ensure Java 17+, Maven 3.8+, Node.js, and PostgreSQL 14+ (or `docker compose up -d`) are available.
   - Copy `.env.example` to `.env` and fill local dev values (`DB_PASSWORD`, strong `JWT_SECRET`, optional `BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD`).
2. **Compile & run unit tests (fix any compiler issues):**
   ```bash
   cd backend
   mvn test
   ```
3. **Verify Flyway migrations & live startup:**
   ```bash
   mvn spring-boot:run
   ```
   Check `http://localhost:8080/actuator/health` and `http://localhost:8080/swagger-ui.html`.
4. **Fix known risks in Section 4:**
   - Move Public Space visibility filtering into the JPA query.
   - Gate private resume files behind auth instead of public `/api/v1/files/**`.
   - Add pruning to `RateLimitFilter` and embed a Unicode TTF font in `ResumePdfService` for non-ASCII scripts.
   - Reconcile or drop unused `password_reset_tokens` table.
5. **Complete partially implemented features (Section 2):**
   - Add email verification endpoint + UI prompt.
   - Add post edit/delete, nested reply UI, and feed pagination controls in `public-space.html`.
   - Add recruiter applicant review drawer + interview scheduling modal in `recruiter-dashboard.html`.
   - Add student avatar/resume upload & company logo upload endpoints.
   - Add Razorpay Checkout script tag on `subscriptions.html` and `resume-builder.html`.
   - Add company verification toggle, refund tracking, and `app_settings` editor to `admin.html`.
   - Expand `i18n.js` keys across all subpages and backend validation messages.
6. **Add comprehensive integration & E2E tests:**
   - Spring Boot MockMvc integration tests (using H2 or Testcontainers PostgreSQL) covering auth, OTP expiry, Chrome OTP challenge, mobile IST window, RBAC, CRUD, filters, duplicate application prevention, quotas, Razorpay HMAC & webhook idempotency, resume export gating, Public Space quota enforcement, and admin endpoints.
   - Frontend responsive & workflow E2E tests (Playwright).
7. **Update `PROGRESS.md` and commit each verified milestone.**
