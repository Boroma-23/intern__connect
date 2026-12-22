# InternConnect — Architecture & Implementation Plan

> Canonical architectural reference stored inside the repository root so any developer or coding tool can continue work without external conversation history.  
> See [`PROGRESS.md`](./PROGRESS.md) for current completion status, known issues, build/test results, and exact next steps.

## 1. Visual & UX Architecture (Internshala-Inspired)
- **Original Branding:** `InternConnect` wordmark + original geometric graduation/bridge SVG mark (no copied logos or proprietary assets).
- **Palette & Hierarchy:** White/light ground (`#FFFFFF` / `#F8F9FA`), primary action blue (`#008BDC`, hover `#0073B6`, soft tint `#EBF6FC`), restrained semantic status colors (success `#12805C`, warning `#B45309`, danger `#C53030`), neutral ink (`#2D3136`, `#4B5563`, `#6B7280`), crisp `1px` borders (`#E5E7EB`).
- **Layout:** Centered `1160px` container, compact sticky top navbar, Internshala-style 2-column listing marketplace (left filter sidebar, right stacked listing cards), sticky application CTA on detail pages, inline SVG icons (no emoji icons), responsive desktop/tablet/mobile breakpoints.

## 2. Agreed Tech Stack (Tool-Independent)
- **Frontend:** HTML5, CSS3, modular ES6 JavaScript (no framework lock-in; servable via any static HTTP server or CDN).
- **Backend:** Java 17, Spring Boot 3.3.5, Spring Security, Spring Data JPA, Bean Validation, Maven.
- **Database:** PostgreSQL (14+; `docker-compose.yml` uses `postgres:16-alpine`), Flyway migrations.
- **Authentication:** BCrypt (cost 12), short-lived JWT access tokens (JJWT 0.12.6), rotating opaque refresh tokens hashed with SHA-256 in `sessions`.
- **Payments:** Razorpay REST Orders API + server-side HMAC-SHA256 verification + idempotent webhooks (`webhook_events`).
- **PDF Generation:** Apache PDFBox 3.0.3 (server-side, Apache 2.0 licensed).
- **Email:** Configurable Spring Mail SMTP (`MAIL_ENABLED=false` logs in dev without sending external mail).
- **API Docs:** Springdoc OpenAPI / Swagger UI (`/v3/api-docs`, `/swagger-ui.html`).

## 3. Repository Structure
```text
internconnect/
├── .env.example                 # Template environment variables (zero real secrets)
├── .gitignore                   # Blocks secrets, target/, uploads/, IDE/OS files
├── docker-compose.yml           # Local PostgreSQL 16 + Mailpit SMTP catch-all
├── README.md                    # Setup, run, and usage guide
├── PROGRESS.md                  # Live handoff ledger for developers & agents
├── implementation_plan.md       # This architectural blueprint
├── docs/
│   └── DEPLOYMENT.md            # Production deployment checklist
├── frontend/                    # Static HTML5 + CSS3 + ES6 JS application
│   ├── index.html
│   ├── pages/                   # 11 feature pages
│   └── assets/
│       ├── css/                 # tokens.css, base.css, components.css, pages.css
│       └── js/                  # config.js, icons.js, i18n.js, api.js, layout.js
└── backend/                     # Java 17 + Spring Boot 3.3.5 + Maven
    ├── pom.xml
    └── src/
        ├── main/java/com/internconnect/
        │   ├── config/          # SecurityConfig, JwtService, JwtAuthFilter, OpenApiConfig, AppProperties, AdminBootstrapRunner
        │   ├── common/          # ApiResponse, PageResponse, ApiException, GlobalExceptionHandler, CryptoUtil, RateLimitFilter, FileStorageService, FileController, AuditLog*, MailService
        │   ├── auth/            # User, Session, LoginHistory, TrustedDevice, OtpVerification, OtpService, AuthController, SecurityController, LanguageController
        │   ├── profile/         # Company, StudentProfile, RecruiterProfile, StudentProfileController, CompanyController
        │   ├── internship/      # Internship, SavedInternship, InternshipController, SavedInternshipController
        │   ├── application/     # Application, ApplicationController
        │   ├── dashboard/       # DashboardController (real DB aggregates)
        │   ├── publicspace/     # Post, PostMedia, Comment, Like, Connection, ConnectionRequest, Report, AppSetting, controllers
        │   ├── subscription/    # SubscriptionPlan, Subscription, Payment, WebhookEvent, RazorpayClientService, SubscriptionQuotaService, controllers
        │   ├── resume/          # Resume, ResumeSection, ResumePdfService, ResumeController
        │   ├── notification/    # Notification, NotificationService, NotificationController
        │   └── admin/           # AdminController (analytics, moderation, suspension, reports, payments, audit logs)
        ├── main/resources/
        │   ├── application.yml
        │   └── db/migration/    # V1__init_schema.sql, V2__seed_data.sql
        └── test/java/com/internconnect/
```

## 4. Database Schema (Normalized PostgreSQL via Flyway)
All 29 tables in `V1__init_schema.sql`:
`users`, `companies`, `student_profiles`, `recruiter_profiles`, `internships`, `internship_skills`, `applications`, `saved_internships`, `subscription_plans`, `subscriptions`, `payments`, `webhook_events`, `resumes`, `resume_sections`, `posts`, `post_media`, `comments`, `likes`, `connection_requests`, `connections`, `notifications`, `reports`, `sessions`, `trusted_devices`, `login_history`, `otp_verifications`, `password_reset_tokens`, `audit_logs`, `app_settings`.

## 5. Server-Enforced Business & Security Rules
- **Roles & RBAC:** `STUDENT`, `RECRUITER`, `ADMIN`. Self-registration blocks `ADMIN`. Initial admin created only if `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD` env vars are set and no admin exists.
- **Login Security:**
  - Chrome User-Agent detection acts as a risk signal triggering email OTP challenge (`CHROME_OTP_ENABLED=true`).
  - Mobile logins strictly enforced server-side within `10:00–13:00` in `Asia/Kolkata` (`MOBILE_WINDOW_ENFORCED=true`).
  - Login history, active sessions, trusted devices, and logout-other-devices endpoint.
- **Account Recovery:** Non-enumerating email/mobile endpoint, 1 request per 24 hours, expiring OTPs, resend cooldown, max attempts, invalidation after use, session revocation on password reset, and audit log records.
- **Multilingual (`en`, `es`, `hi`, `pt`, `zh`, `fr`):** Persisted user language preference; switching to French requires explicit email OTP verification and audit log entry.
- **Subscriptions & Razorpay:**
  - Plans: Free (`₹0`, 1 app/mo), Bronze (`₹100`, 3/mo), Silver (`₹300`, 5/mo), Gold (`₹1,000`, unlimited).
  - Server creates Razorpay orders, verifies HMAC-SHA256 signatures, handles webhooks idempotently via `webhook_events`, activates only after verified capture, and enforces monthly quotas transactionally.
- **Resume Builder:** Free multi-template editing (`classic`, `modern`, `compact`) and live preview; ₹50 PDF export separately gated behind email OTP + verified `CAPTURED` payment.
- **Public Space:** Configurable connection-based daily posting quota & default visibility via `app_settings` (defaults: `0 → 0/day`, `1–2 → 1/day`, `3–10 → 2/day`, `10+ → unlimited`, `PUBLIC` / `CONNECTIONS_ONLY`).

## 6. Development Phases
1. Repository setup & responsive Internshala-inspired frontend.
2. Spring Boot scaffold, PostgreSQL Flyway schema, seed data, JWT auth, roles, OTP, security rules, and profiles.
3. Internship CRUD, search/filter/sort/pagination, applications, and real DB dashboards.
4. Public Space, connections, media uploads, moderation, and configurable quota enforcement.
5. Resume Builder, PDFBox export, subscriptions, and Razorpay server-side verification/webhooks.
6. Multilingual translations (`en`, `es`, `hi`, `pt`, `zh`, `fr`) + French OTP flow, login security, account recovery.
7. Admin panel, moderation queues, payment/refund tracking, real analytics, notifications.
8. Integration tests, Maven/PostgreSQL live verification, frontend E2E tests, deployment hardening.
