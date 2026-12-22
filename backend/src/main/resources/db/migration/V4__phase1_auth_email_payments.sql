-- V4: Phase 1 hardening (auth, OTP, transactional email, payments, refunds, subscription lifecycle).
-- Additive and non-destructive: no table or column is dropped, existing rows are preserved.
-- Written to be safe on both a fresh schema (V1-V3 just applied) and an existing production schema.

-- ---------- Users: mandatory password change + password audit ----------
ALTER TABLE users ADD COLUMN IF NOT EXISTS must_change_password BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS password_changed_at TIMESTAMPTZ;

-- ---------- OTP: audit columns + lookup index for hourly limits ----------
ALTER TABLE otp_verifications ADD COLUMN IF NOT EXISTS consumed_at TIMESTAMPTZ;
ALTER TABLE otp_verifications ADD COLUMN IF NOT EXISTS invalidated_at TIMESTAMPTZ;
CREATE INDEX IF NOT EXISTS idx_otp_user_purpose_created ON otp_verifications(user_id, purpose, created_at DESC);

-- ---------- Payments: extended lifecycle ----------
ALTER TABLE payments DROP CONSTRAINT IF EXISTS payments_status_check;
ALTER TABLE payments ADD CONSTRAINT payments_status_check
    CHECK (status IN ('CREATED', 'AUTHORIZED', 'CAPTURED', 'FAILED', 'CANCELLED', 'REFUNDED', 'PARTIALLY_REFUNDED'));
ALTER TABLE payments ADD COLUMN IF NOT EXISTS refunded_paise INT NOT NULL DEFAULT 0;
ALTER TABLE payments ADD COLUMN IF NOT EXISTS captured_at TIMESTAMPTZ;
ALTER TABLE payments ADD COLUMN IF NOT EXISTS method VARCHAR(40);
CREATE INDEX IF NOT EXISTS idx_payments_user_created ON payments(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_payments_open_orders ON payments(user_id, purpose, reference_code, status, created_at DESC);
-- Invoice numbers must never collide; NULLs (uncaptured payments) are allowed.
CREATE UNIQUE INDEX IF NOT EXISTS uq_payments_invoice_number ON payments(invoice_number) WHERE invoice_number IS NOT NULL;

-- ---------- Refunds ----------
CREATE TABLE IF NOT EXISTS refunds (
    id                  BIGSERIAL PRIMARY KEY,
    payment_id          BIGINT NOT NULL REFERENCES payments(id) ON DELETE CASCADE,
    razorpay_refund_id  VARCHAR(100) NOT NULL UNIQUE,
    amount_paise        INT NOT NULL CHECK (amount_paise > 0),
    currency            VARCHAR(8) NOT NULL DEFAULT 'INR',
    status              VARCHAR(20) NOT NULL CHECK (status IN ('CREATED', 'PROCESSED', 'FAILED')),
    failure_reason      VARCHAR(400),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_refunds_payment ON refunds(payment_id);

-- ---------- Subscriptions: payment linkage + cancel-at-period-end ----------
ALTER TABLE subscriptions ADD COLUMN IF NOT EXISTS payment_id BIGINT REFERENCES payments(id) ON DELETE SET NULL;
ALTER TABLE subscriptions ADD COLUMN IF NOT EXISTS cancelled_at TIMESTAMPTZ;
CREATE INDEX IF NOT EXISTS idx_subscriptions_expiry ON subscriptions(status, ends_at);

-- ---------- Webhook events: processing outcome ----------
ALTER TABLE webhook_events ADD COLUMN IF NOT EXISTS outcome VARCHAR(60);

-- ---------- Transactional email delivery log (never stores the email body) ----------
CREATE TABLE IF NOT EXISTS email_deliveries (
    id                  BIGSERIAL PRIMARY KEY,
    recipient           VARCHAR(180) NOT NULL,
    template            VARCHAR(60) NOT NULL,
    subject             VARCHAR(200) NOT NULL,
    provider            VARCHAR(20) NOT NULL,
    provider_message_id VARCHAR(200),
    status              VARCHAR(20) NOT NULL CHECK (status IN ('SENT', 'FAILED', 'SKIPPED')),
    attempts            INT NOT NULL DEFAULT 0,
    error_message       VARCHAR(500),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_email_deliveries_recipient ON email_deliveries(recipient, created_at DESC);
