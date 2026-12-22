# InternConnect

A full-stack, Internshala-inspired internship marketplace and student career development platform built with **HTML5 / CSS3 / modular ES6 JavaScript**, **Java 17 / Spring Boot 3.3 / Spring Security / Spring Data JPA / Maven**, **PostgreSQL (Flyway)**, **Razorpay**, **Apache PDFBox**, and configurable **SMTP email**.

> Original InternConnect branding, design system, inline SVG icons, and copy — no copied logos or proprietary assets.  
> **Portable handoff docs:** See [`PROGRESS.md`](./PROGRESS.md) for current build/test status, known bugs, and next steps, and [`implementation_plan.md`](./implementation_plan.md) for the architecture reference.

## Project Structure

```text
internconnect/
├── .env.example               # Environment variable template (no real secrets)
├── .gitignore                 # Excludes secrets, target/, uploads/, IDE/OS files
├── docker-compose.yml         # PostgreSQL 16 + Mailpit (local dev SMTP)
├── README.md                  # This setup guide
├── PROGRESS.md                # Live progress, bugs, test status & next steps
├── implementation_plan.md     # Architectural blueprint & phase roadmap
├── frontend/                  # Responsive multi-page HTML5/CSS3/JS application
│   ├── index.html             # Public homepage
│   ├── pages/                 # Marketplace, details, auth, dashboards, Public Space, Resume Builder, Subscriptions, Security, Admin, Notifications
│   └── assets/
│       ├── css/               # tokens.css, base.css, components.css, pages.css
│       └── js/                # config.js, icons.js, i18n.js, api.js, layout.js
├── backend/                   # Java 17 + Spring Boot 3.3.5 + Maven REST API
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/internconnect/
│       │   ├── config/        # SecurityConfig, JwtService, JwtAuthFilter, OpenApiConfig, AppProperties, AdminBootstrapRunner
│       │   ├── common/        # ApiResponse, PageResponse, ApiException, GlobalExceptionHandler, CryptoUtil, RateLimitFilter, FileStorageService, AuditService, MailService
│       │   ├── auth/          # User, Session, LoginHistory, TrustedDevice, OtpVerification, OtpService, AuthController, SecurityController, LanguageController
│       │   ├── profile/       # Company, StudentProfile, RecruiterProfile, StudentProfileController, CompanyController
│       │   ├── internship/    # Internship, SavedInternship, JPA Specification search/filters/sort/pagination, controllers
│       │   ├── application/   # Application, duplicate prevention, quota check, status tracking, interview details
│       │   ├── dashboard/     # Real DB-aggregated Student & Recruiter dashboard APIs
│       │   ├── publicspace/   # Posts, media, comments, likes, connections, requests, reports, configurable quotas (app_settings)
│       │   ├── subscription/  # Plans, Subscriptions, Payments, WebhookEvent, RazorpayClientService, HMAC verification & idempotent webhooks
│       │   ├── resume/        # Resume, ResumeSection, ResumePdfService (PDFBox), OTP + ₹50 payment-gated export
│       │   ├── notification/  # In-app notifications + configurable SMTP email sender
│       │   └── admin/         # Real DB analytics, moderation queues, suspensions, payments, audit logs
│       ├── main/resources/
│       │   ├── application.yml
│       │   └── db/migration/  # V1__init_schema.sql, V2__seed_data.sql
│       └── test/java/com/internconnect/
├── docs/DEPLOYMENT.md
├── docker-compose.yml         # PostgreSQL 16 + Mailpit (local dev SMTP)
└── .env.example
```

## Key Features & Server-Enforced Rules

1. **Roles & Auth:** `STUDENT`, `RECRUITER`, `ADMIN` with BCrypt (cost 12), short-lived JWT access tokens, rotating refresh tokens stored hashed in `sessions`, and ownership checks on every resource.
2. **Login Security:** Chrome logins trigger email OTP verification (treated as a risk signal via User-Agent); mobile logins are strictly enforced server-side within **10:00 AM–1:00 PM IST** (`Asia/Kolkata`); active sessions, trusted devices, login history, and logout-other-devices.
3. **Account Recovery:** Non-enumerating email/mobile recovery limited to **1 request per 24 hours**, expiring OTPs, resend cooldown, max attempts, invalidation after use, session revocation on reset, and audit logs.
4. **Multilingual Support (`en`, `es`, `hi`, `pt`, `zh`, `fr`):** Persisted preferences across UI labels, forms, and messages; switching to **French** requires explicit email OTP verification and writes an audit log entry.
5. **Subscriptions & Razorpay:** Free (₹0, 1 app/mo), Bronze (₹100, 3/mo), Silver (₹300, 5/mo), Gold (₹1,000, unlimited). Server creates orders, verifies HMAC-SHA256 signatures, handles webhooks idempotently (`webhook_events`), and never trusts client payment success messages.
6. **Resume Builder:** Free multi-template editing (`classic`, `modern`, `compact`) and live preview; **₹50** PDF download (Apache PDFBox) separately gated by email OTP + verified `CAPTURED` payment.
7. **Public Space:** Configurable connection-based daily posting limits stored in `app_settings` (defaults: `0 connections → 0/day`, `1 → 1/day`, `2–5 → 2/day`, `6–10 → 5/day`, `more than 10 → unlimited`), `PUBLIC` / `CONNECTIONS_ONLY` visibility, media upload validation, comments, likes, and moderation reports.
8. **Admin Panel:** Protected `/api/v1/admin/**` endpoints with real database analytics, user suspension, internship approval/rejection, report resolution, payments view, and audit log viewer.

## Local Setup

### 1. Environment Variables
```bash
cp .env.example .env
# Edit .env with your PostgreSQL credentials, strong JWT_SECRET (>= 32 bytes), SMTP, and Razorpay test keys.
```

### 2. Start PostgreSQL (Optional Docker Compose)
```bash
docker compose up -d
```
Or point `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` to your existing PostgreSQL 14+ instance. Flyway automatically applies all versioned migrations (`V1`, `V2`, and later migrations) on backend startup.

### 3. Run the Spring Boot Backend
```bash
cd backend
mvn test
mvn spring-boot:run
```
- API base URL: `http://localhost:8080/api/v1`
- OpenAPI / Swagger UI: `http://localhost:8080/swagger-ui.html`
- Health check: `http://localhost:8080/actuator/health`

### 4. Run the Frontend
Serve `frontend/` over HTTP (so cookies/CORS work cleanly):
```bash
node frontend/dev-server.mjs
```
Open `http://localhost:3000`. The development server proxies `/api/` and `/actuator/` to Spring Boot on port 8080. Set `API_TARGET` if the backend runs elsewhere.

## Honest Notes on Seed Data & Verification
- `V2__seed_data.sql` seeds the 4 subscription plans, configurable Public Space rules (`app_settings`), and 3 clearly labelled `(Demo)` companies. No fabricated users, payment records, applications, or fake analytics are inserted.
- Set `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD` to create your initial Admin account on first boot.
- Payment endpoints return `503 RAZORPAY_NOT_CONFIGURED` until real/test Razorpay credentials are supplied in the environment.
