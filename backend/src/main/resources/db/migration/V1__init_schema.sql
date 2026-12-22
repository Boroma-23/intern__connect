-- InternConnect Normalized PostgreSQL Schema (V1)
-- Covers all core marketplace, auth/security, Public Space, resume builder, subscription/payment, and admin tables.

CREATE TABLE users (
    id                  BIGSERIAL PRIMARY KEY,
    full_name           VARCHAR(120) NOT NULL,
    email               VARCHAR(180) NOT NULL UNIQUE,
    phone               VARCHAR(32) UNIQUE,
    password_hash       VARCHAR(255) NOT NULL,
    role                VARCHAR(20) NOT NULL CHECK (role IN ('STUDENT', 'RECRUITER', 'ADMIN')),
    email_verified      BOOLEAN NOT NULL DEFAULT FALSE,
    preferred_language  VARCHAR(8) NOT NULL DEFAULT 'en' CHECK (preferred_language IN ('en', 'es', 'hi', 'pt', 'zh', 'fr')),
    french_verified     BOOLEAN NOT NULL DEFAULT FALSE,
    suspended           BOOLEAN NOT NULL DEFAULT FALSE,
    suspension_reason   VARCHAR(500),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE companies (
    id                  BIGSERIAL PRIMARY KEY,
    name                VARCHAR(160) NOT NULL,
    industry            VARCHAR(100),
    website             VARCHAR(255),
    headquarters        VARCHAR(120),
    logo_url            VARCHAR(500),
    description         TEXT,
    verified            BOOLEAN NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE student_profiles (
    user_id             BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    avatar_url          VARCHAR(500),
    location            VARCHAR(120),
    college             VARCHAR(180),
    degree              VARCHAR(140),
    graduation_year     INT,
    bio                 TEXT,
    skills              TEXT,
    projects            TEXT,
    certifications      TEXT,
    achievements        TEXT,
    work_experience     TEXT,
    portfolio_url       VARCHAR(500),
    resume_url          VARCHAR(500),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE recruiter_profiles (
    user_id             BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    company_id          BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    designation         VARCHAR(120),
    linkedin_url        VARCHAR(500),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE internships (
    id                      BIGSERIAL PRIMARY KEY,
    company_id              BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    recruiter_id            BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    opportunity_type        VARCHAR(20) NOT NULL DEFAULT 'INTERNSHIP' CHECK (opportunity_type IN ('INTERNSHIP', 'JOB')),
    title                   VARCHAR(180) NOT NULL,
    category                VARCHAR(100) NOT NULL,
    location                VARCHAR(120) NOT NULL,
    work_mode               VARCHAR(20) NOT NULL CHECK (work_mode IN ('REMOTE', 'HYBRID', 'ON_SITE')),
    employment_type         VARCHAR(20) NOT NULL CHECK (employment_type IN ('FULL_TIME', 'PART_TIME')),
    duration_months         INT,
    stipend_amount          NUMERIC(12, 2) NOT NULL DEFAULT 0,
    stipend_type            VARCHAR(20) NOT NULL DEFAULT 'FIXED' CHECK (stipend_type IN ('FIXED', 'PERFORMANCE', 'UNPAID')),
    start_date              DATE,
    openings                INT NOT NULL DEFAULT 1,
    description             TEXT NOT NULL,
    responsibilities        TEXT NOT NULL,
    eligibility             TEXT,
    perks                   TEXT,
    application_deadline    DATE,
    status                  VARCHAR(24) NOT NULL DEFAULT 'PENDING_APPROVAL'
                            CHECK (status IN ('DRAFT', 'PENDING_APPROVAL', 'ACTIVE', 'PAUSED', 'CLOSED', 'REJECTED')),
    featured                BOOLEAN NOT NULL DEFAULT FALSE,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_internships_status_mode ON internships(status, work_mode, opportunity_type);
CREATE INDEX idx_internships_category ON internships(category);
CREATE INDEX idx_internships_deadline ON internships(application_deadline);
CREATE INDEX idx_internships_stipend ON internships(stipend_amount DESC);

CREATE TABLE internship_skills (
    id              BIGSERIAL PRIMARY KEY,
    internship_id   BIGINT NOT NULL REFERENCES internships(id) ON DELETE CASCADE,
    skill_name      VARCHAR(80) NOT NULL,
    UNIQUE (internship_id, skill_name)
);

CREATE INDEX idx_internship_skills_name ON internship_skills(LOWER(skill_name));

CREATE TABLE applications (
    id                  BIGSERIAL PRIMARY KEY,
    internship_id       BIGINT NOT NULL REFERENCES internships(id) ON DELETE CASCADE,
    student_id          BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    cover_letter        TEXT NOT NULL,
    availability_note   VARCHAR(300),
    portfolio_url       VARCHAR(500),
    resume_snapshot_url VARCHAR(500),
    status              VARCHAR(24) NOT NULL DEFAULT 'APPLIED'
                        CHECK (status IN ('APPLIED', 'UNDER_REVIEW', 'SHORTLISTED', 'INTERVIEW', 'SELECTED', 'REJECTED', 'WITHDRAWN')),
    interview_at        TIMESTAMPTZ,
    interview_notes     TEXT,
    applied_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (internship_id, student_id)
);

CREATE INDEX idx_applications_student ON applications(student_id, applied_at DESC);
CREATE INDEX idx_applications_internship ON applications(internship_id, status);

CREATE TABLE saved_internships (
    id              BIGSERIAL PRIMARY KEY,
    student_id      BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    internship_id   BIGINT NOT NULL REFERENCES internships(id) ON DELETE CASCADE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (student_id, internship_id)
);

CREATE TABLE subscription_plans (
    id              BIGSERIAL PRIMARY KEY,
    code            VARCHAR(20) NOT NULL UNIQUE,
    name            VARCHAR(60) NOT NULL,
    price_inr       INT NOT NULL,
    monthly_limit   INT NOT NULL, -- -1 means unlimited
    description     VARCHAR(300),
    active          BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE subscriptions (
    id                  BIGSERIAL PRIMARY KEY,
    user_id             BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    plan_id             BIGINT NOT NULL REFERENCES subscription_plans(id),
    status              VARCHAR(20) NOT NULL CHECK (status IN ('ACTIVE', 'EXPIRED', 'CANCELLED')),
    starts_at           TIMESTAMPTZ NOT NULL,
    ends_at             TIMESTAMPTZ,
    auto_renew          BOOLEAN NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_subscriptions_user_status ON subscriptions(user_id, status);

CREATE TABLE payments (
    id                      BIGSERIAL PRIMARY KEY,
    user_id                 BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    purpose                 VARCHAR(30) NOT NULL CHECK (purpose IN ('SUBSCRIPTION', 'RESUME_EXPORT')),
    reference_code          VARCHAR(80), -- plan code or resume id
    amount_paise            INT NOT NULL,
    currency                VARCHAR(8) NOT NULL DEFAULT 'INR',
    razorpay_order_id       VARCHAR(100) UNIQUE,
    razorpay_payment_id     VARCHAR(100) UNIQUE,
    razorpay_signature      VARCHAR(256),
    status                  VARCHAR(24) NOT NULL CHECK (status IN ('CREATED', 'CAPTURED', 'FAILED', 'REFUNDED')),
    invoice_number          VARCHAR(60),
    failure_reason          VARCHAR(400),
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE webhook_events (
    id              BIGSERIAL PRIMARY KEY,
    event_id        VARCHAR(120) NOT NULL UNIQUE,
    event_type      VARCHAR(80) NOT NULL,
    payload         TEXT,
    processed_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE resumes (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title           VARCHAR(160) NOT NULL,
    template        VARCHAR(30) NOT NULL DEFAULT 'classic',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE resume_sections (
    id              BIGSERIAL PRIMARY KEY,
    resume_id       BIGINT NOT NULL REFERENCES resumes(id) ON DELETE CASCADE,
    section_key     VARCHAR(50) NOT NULL,
    content         TEXT,
    UNIQUE (resume_id, section_key)
);

CREATE TABLE posts (
    id              BIGSERIAL PRIMARY KEY,
    author_id       BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    content         TEXT NOT NULL,
    visibility      VARCHAR(24) NOT NULL DEFAULT 'PUBLIC' CHECK (visibility IN ('PUBLIC', 'CONNECTIONS_ONLY')),
    deleted         BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_posts_author_created ON posts(author_id, created_at DESC);

CREATE TABLE post_media (
    id              BIGSERIAL PRIMARY KEY,
    post_id         BIGINT NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
    media_type      VARCHAR(16) NOT NULL CHECK (media_type IN ('IMAGE', 'VIDEO')),
    file_name       VARCHAR(255) NOT NULL,
    content_type    VARCHAR(100) NOT NULL,
    url             VARCHAR(500) NOT NULL,
    size_bytes      BIGINT NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE comments (
    id                  BIGSERIAL PRIMARY KEY,
    post_id             BIGINT NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
    author_id           BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    parent_comment_id   BIGINT REFERENCES comments(id) ON DELETE CASCADE,
    content             TEXT NOT NULL,
    deleted             BOOLEAN NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE likes (
    id          BIGSERIAL PRIMARY KEY,
    post_id     BIGINT NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
    user_id     BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (post_id, user_id)
);

CREATE TABLE connection_requests (
    id              BIGSERIAL PRIMARY KEY,
    sender_id       BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    receiver_id     BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status          VARCHAR(16) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED')),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    responded_at    TIMESTAMPTZ,
    UNIQUE (sender_id, receiver_id)
);

CREATE TABLE connections (
    id          BIGSERIAL PRIMARY KEY,
    user_a_id   BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    user_b_id   BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK (user_a_id < user_b_id),
    UNIQUE (user_a_id, user_b_id)
);

CREATE TABLE notifications (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type            VARCHAR(40) NOT NULL,
    title           VARCHAR(160) NOT NULL,
    message         TEXT NOT NULL,
    is_read         BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_notifications_user_read ON notifications(user_id, is_read, created_at DESC);

CREATE TABLE reports (
    id              BIGSERIAL PRIMARY KEY,
    reporter_id     BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    target_type     VARCHAR(24) NOT NULL CHECK (target_type IN ('POST', 'COMMENT', 'INTERNSHIP', 'USER')),
    target_id       BIGINT NOT NULL,
    reason          VARCHAR(600) NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'RESOLVED', 'DISMISSED')),
    resolved_by     BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    resolved_at     TIMESTAMPTZ
);

CREATE TABLE sessions (
    id                  BIGSERIAL PRIMARY KEY,
    user_id             BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    refresh_token_hash  VARCHAR(128) NOT NULL UNIQUE,
    device_type         VARCHAR(30),
    user_agent          VARCHAR(500),
    ip_address          VARCHAR(64),
    revoked             BOOLEAN NOT NULL DEFAULT FALSE,
    expires_at          TIMESTAMPTZ NOT NULL,
    last_seen_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE trusted_devices (
    id                  BIGSERIAL PRIMARY KEY,
    user_id             BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    device_name         VARCHAR(140) NOT NULL,
    device_fingerprint  VARCHAR(128) NOT NULL,
    last_used_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, device_fingerprint)
);

CREATE TABLE login_history (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT REFERENCES users(id) ON DELETE SET NULL,
    email_attempted VARCHAR(180),
    ip_address      VARCHAR(64),
    device_type     VARCHAR(30),
    browser         VARCHAR(60),
    user_agent      VARCHAR(500),
    success         BOOLEAN NOT NULL,
    suspicious      BOOLEAN NOT NULL DEFAULT FALSE,
    reason          VARCHAR(240),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_login_history_user ON login_history(user_id, created_at DESC);

CREATE TABLE otp_verifications (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT REFERENCES users(id) ON DELETE CASCADE,
    target          VARCHAR(180) NOT NULL,
    purpose         VARCHAR(40) NOT NULL,
    code_hash       VARCHAR(128) NOT NULL,
    challenge_id    VARCHAR(64) UNIQUE,
    attempts        INT NOT NULL DEFAULT 0,
    max_attempts    INT NOT NULL DEFAULT 5,
    used            BOOLEAN NOT NULL DEFAULT FALSE,
    expires_at      TIMESTAMPTZ NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_otp_target_purpose ON otp_verifications(target, purpose, created_at DESC);

CREATE TABLE password_reset_tokens (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash      VARCHAR(128) NOT NULL UNIQUE,
    used            BOOLEAN NOT NULL DEFAULT FALSE,
    expires_at      TIMESTAMPTZ NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE audit_logs (
    id              BIGSERIAL PRIMARY KEY,
    actor_user_id   BIGINT REFERENCES users(id) ON DELETE SET NULL,
    actor_email     VARCHAR(180),
    action          VARCHAR(80) NOT NULL,
    entity_type     VARCHAR(60),
    entity_id       VARCHAR(64),
    ip_address      VARCHAR(64),
    details         TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_logs_created ON audit_logs(created_at DESC);

CREATE TABLE app_settings (
    setting_key     VARCHAR(80) PRIMARY KEY,
    setting_value   VARCHAR(255) NOT NULL,
    description     VARCHAR(300),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
