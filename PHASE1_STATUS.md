# InternConnect: Phase 1 Status (checkpoint)

Branch: `release/autonomous-completion` (created from `main` in `Boroma-23/intern__connect`; `main` was not modified).
Source: the connected repository checkout. No project ZIP was attached, so there was nothing to merge with it.
The repo `Boroma-23/InternConnect` named in the brief was not available; the connected repo is `Boroma-23/intern__connect`.

## Facts found during the audit (they differ from the brief)
- The repo has migrations **V1–V3 only**. There was no V5 or V6, no ownership preflight, and no `scripts/db/` folder.
  The "V5 ownership failure" and "V6 duplicate-report prevention" items therefore had nothing to fix. New work starts at **V4**.
- There is **no 05:00–11:45 IST payment-order restriction** anywhere in the code, so there was nothing to preserve.
  The only time window is the existing 10:00–13:00 IST *mobile login* window (`MOBILE_WINDOW_ENFORCED`), which is unchanged.
- Baseline `mvn test` passed before any changes.

## Completed
### Database
- `V4__phase1_auth_email_payments.sql`. It is additive and idempotent (`IF NOT EXISTS`) and destroys no data. It adds:
  - `users.must_change_password` and `users.password_changed_at`
  - `otp_verifications.consumed_at` and `invalidated_at`, plus a per-account rate-limit index
  - payment statuses AUTHORIZED / CANCELLED / REFUNDED / PARTIALLY_REFUNDED, the columns `refunded_paise`, `captured_at` and `method`, open-order and history indexes, and a unique invoice number
  - a `refunds` table and an `email_deliveries` delivery-tracking table
- `scripts/db/01-diagnose.sql` (read-only): Flyway history, failed migrations, object owners, PostgreSQL version.
- `scripts/db/02-transfer-ownership.sql`: non-destructive `ALTER ... OWNER TO`, runs in a single transaction, works with PostgreSQL 16+.
  It passes the psql variable through `set_config` because psql does not interpolate `:vars` inside `$$` blocks.

### OTP (`auth/OtpService`)
- Uses SecureRandom with a configurable length (`OTP_LENGTH`, 4–10 digits).
- Stores only an HMAC-SHA256 of the code, peppered with `OTP_PEPPER` (falls back to `JWT_SECRET`) and bound to target and purpose.
- Codes are single-use (`consumed_at`). Issuing a new code invalidates all older active codes for the same target and purpose.
- Rate limits: a resend cooldown, a per-hour limit per target+purpose (`OTP_MAX_PER_HOUR`), a per-hour limit per account (`OTP_MAX_PER_HOUR_PER_ACCOUNT`), and the existing recovery cooldown.
- Attempt limits: the code is burned once `OTP_MAX_ATTEMPTS` is reached. Failed attempts are committed in a REQUIRES_NEW transaction, and the row is locked with a pessimistic lock for concurrency safety.
- Only known purposes are accepted. Input must be 4–10 digits.
- If the email is not delivered, the API returns 502 `EMAIL_DELIVERY_FAILED` instead of a false "sent", and the OTP row is rolled back.
- The code is never logged or returned. The old `MailService` logged full bodies, including OTPs, when mail was disabled; that is fixed.

### Email (`email/*`)
- Provider selected by `MAIL_PROVIDER` = `log` | `smtp` | `resend`. Legacy `MAIL_ENABLED=true` still means SMTP.
- Resend uses the HTTP API with an `id` check. 429 and 5xx responses are retried; other 4xx responses are rejected and never reported as success.
- SMTP sends multipart HTML plus text. Authentication and parse errors are not retried.
- Retries use exponential backoff (`MAIL_MAX_ATTEMPTS`). Every send attempt is recorded in `email_deliveries`.
- 15 branded, responsive, table-based HTML templates with plain-text alternatives. All variables are HTML-escaped.
- `MailService` stays the async facade for non-critical notifications, so existing callers are unchanged.

### Config
- New properties in `AppProperties` and `application.yml`. `.env.example` updated with placeholders only.

## Tested
- `mvn -o test`: all existing tests pass after the changes (exit 0). Run with JDK 17.0.21 and Maven 3.9.9.

## Pending (continue here)
1. **Payments** (`subscription/*`): map the V4 payment columns in `Payment`, add a `Refund` entity and repository, and reuse open orders (duplicate-order protection, using a user row lock).
   Webhook handlers are still needed for `payment.authorized`, `payment.failed`, `order.paid` and `refund.created/processed/failed`, with amount, currency and order checks.
   Also pending: a cancel endpoint for a dismissed checkout, renewal (extend `endsAt`), upgrade/downgrade (cancel the old plan, start the new one, no proration), a scheduled expiry job with an email, and `@JsonIgnore` on `razorpaySignature`.
   The remaining payment items are a `RAZORPAY_MODE` vs key-prefix check and a PDF invoice (PDFBox 3, `INV-yyyyMM-000123`) at `GET /api/v1/payments/{id}/invoice.pdf`.
2. **Auth**: send welcome emails using the STUDENT/RECRUITER templates, send `PASSWORD_CHANGED` after a reset, enforce `must_change_password` after recovery (block every endpoint except change-password), and set `password_changed_at`.
3. **Application emails**: send APPLICATION_CONFIRMATION, RECRUITER_NEW_APPLICATION and APPLICATION_STATUS_UPDATE from the application controller.
4. **Tests**: OTP unit tests (correct, wrong, expired, reused, resent, rate-limited), Resend response interpretation, webhook signature and idempotency, and Flyway migrations on fresh and V3 schemas against Postgres (Testcontainers or a Neon branch).
5. **Docs**: `docs/ENVIRONMENT_VARIABLES.md`, `DATABASE_SETUP.md`, `TESTING.md`, `PRODUCTION_READINESS.md`, and README updates.

## Not verified
- Live email delivery and Razorpay payments. No credentials were available.
- Migrations against a real Postgres or Neon database.

## External credentials still required
`RESEND_API_KEY` (or SMTP credentials), a verified sender domain for `MAIL_FROM`, `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET` (the webhook URL `/api/v1/payments/webhook` must be configured in the Razorpay dashboard with auto-capture enabled), `OTP_PEPPER`, `JWT_SECRET`, and the database credentials.

Deployment note: codes issued before this deploy were hashed with plain SHA-256 and will be rejected. They expire within `OTP_TTL_MINUTES` anyway; affected users only need to request a new code.

## Files changed in this checkpoint
- `backend/src/main/resources/db/migration/V4__phase1_auth_email_payments.sql` (new)
- `scripts/db/01-diagnose.sql`, `scripts/db/02-transfer-ownership.sql` (new)
- `backend/src/main/java/com/internconnect/auth/OtpService.java`, `OtpVerification.java`, `OtpVerificationRepository.java`
- `backend/src/main/java/com/internconnect/common/MailService.java`
- `backend/src/main/java/com/internconnect/email/*` (new: EmailService, EmailProviders, EmailProvider, EmailRenderer, EmailTemplate, EmailDelivery, EmailDeliveryRepository)
- `backend/src/main/java/com/internconnect/config/AppProperties.java`, `backend/src/main/resources/application.yml`
- `.env.example`, `PHASE1_STATUS.md`

## Phase 2
Do not start Phase 2 until the "Pending" items above are finished. After that, Phase 2 covers the frontend: checkout UI with cancel and retry, the payment history and invoice page, the forced-password-change screen, and the OTP entry UX.
