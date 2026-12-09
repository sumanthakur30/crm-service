-- Phase 3 CA/CS Practice: assignments, tasks, compliance master/calendar, reminders.
-- Additive under practice_*; does not alter retail shop, insurance, or school compliance tables.

CREATE TABLE IF NOT EXISTS practice_compliance_item (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         VARCHAR(64)  NOT NULL,
    code              VARCHAR(64)  NOT NULL,
    name              VARCHAR(256) NOT NULL,
    category          VARCHAR(64)  NULL,
    description       VARCHAR(1024) NULL,
    frequency         VARCHAR(32)  NOT NULL DEFAULT 'MONTHLY',
    due_day_of_month  INT          NULL,
    due_month_of_year INT          NULL,
    lead_days         INT          NOT NULL DEFAULT 7,
    effective_from    DATE         NOT NULL DEFAULT CURRENT_DATE,
    effective_to      DATE         NULL,
    source_ref        VARCHAR(256) NULL,
    active            BOOLEAN      NOT NULL DEFAULT TRUE,
    sort_order        INT          NOT NULL DEFAULT 0,
    attributes        JSONB        NULL,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at        TIMESTAMPTZ  NULL,
    CONSTRAINT uq_practice_compliance_item_tenant_code UNIQUE (tenant_id, code),
    CONSTRAINT ck_practice_compliance_item_frequency CHECK (
        frequency IN ('ONE_TIME', 'MONTHLY', 'QUARTERLY', 'HALF_YEARLY', 'YEARLY')
    ),
    CONSTRAINT ck_practice_compliance_item_due_day CHECK (
        due_day_of_month IS NULL OR (due_day_of_month >= 1 AND due_day_of_month <= 31)
    ),
    CONSTRAINT ck_practice_compliance_item_due_month CHECK (
        due_month_of_year IS NULL OR (due_month_of_year >= 1 AND due_month_of_year <= 12)
    )
);

CREATE INDEX IF NOT EXISTS idx_practice_compliance_item_tenant_active
    ON practice_compliance_item (tenant_id, active)
    WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS practice_compliance_item_history (
    id                   BIGSERIAL PRIMARY KEY,
    tenant_id            VARCHAR(64)  NOT NULL,
    compliance_item_id   BIGINT       NOT NULL REFERENCES practice_compliance_item (id),
    changed_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    changed_by           VARCHAR(128) NULL,
    change_summary       VARCHAR(512) NOT NULL,
    snapshot_json        JSONB        NOT NULL,
    source_ref           VARCHAR(256) NULL
);

CREATE INDEX IF NOT EXISTS idx_practice_compliance_hist_item
    ON practice_compliance_item_history (tenant_id, compliance_item_id, changed_at DESC);

CREATE TABLE IF NOT EXISTS practice_assignment (
    id                   BIGSERIAL PRIMARY KEY,
    tenant_id            VARCHAR(64)  NOT NULL,
    account_id           BIGINT       NOT NULL,
    subscription_id      BIGINT       NULL REFERENCES practice_client_subscription (id),
    service_item_id      BIGINT       NULL REFERENCES practice_service_item (id),
    compliance_item_id   BIGINT       NULL REFERENCES practice_compliance_item (id),
    period_key           VARCHAR(32)  NOT NULL,
    title                VARCHAR(256) NOT NULL,
    status               VARCHAR(32)  NOT NULL DEFAULT 'OPEN',
    due_date             DATE         NULL,
    statutory_due_date   DATE         NULL,
    assignee_user_id     VARCHAR(128) NULL,
    reviewer_user_id     VARCHAR(128) NULL,
    compliance_status    VARCHAR(32)  NULL,
    filed_confirmed      BOOLEAN      NOT NULL DEFAULT FALSE,
    filed_at             TIMESTAMPTZ  NULL,
    filed_by             VARCHAR(128) NULL,
    acknowledgment_ref   VARCHAR(128) NULL,
    filing_notes         VARCHAR(1024) NULL,
    notes                VARCHAR(1024) NULL,
    attributes           JSONB        NULL,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at           TIMESTAMPTZ  NULL,
    CONSTRAINT ck_practice_assignment_status CHECK (
        status IN ('OPEN', 'IN_PROGRESS', 'PENDING_REVIEW', 'COMPLETED', 'ON_HOLD', 'CANCELLED')
    ),
    CONSTRAINT ck_practice_assignment_compliance_status CHECK (
        compliance_status IS NULL OR compliance_status IN (
            'PENDING', 'IN_PROGRESS', 'READY_TO_FILE', 'FILED', 'OVERDUE', 'WAIVED', 'NOT_APPLICABLE'
        )
    )
);

-- Idempotent recurring keys: subscription period OR compliance+account period.
CREATE UNIQUE INDEX IF NOT EXISTS uq_practice_assignment_sub_period
    ON practice_assignment (tenant_id, subscription_id, period_key)
    WHERE deleted_at IS NULL AND subscription_id IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_practice_assignment_comp_period
    ON practice_assignment (tenant_id, compliance_item_id, account_id, period_key)
    WHERE deleted_at IS NULL AND compliance_item_id IS NOT NULL AND subscription_id IS NULL;

CREATE INDEX IF NOT EXISTS idx_practice_assignment_tenant_due
    ON practice_assignment (tenant_id, due_date)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_practice_assignment_tenant_account
    ON practice_assignment (tenant_id, account_id)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_practice_assignment_tenant_assignee
    ON practice_assignment (tenant_id, assignee_user_id)
    WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS practice_task (
    id                   BIGSERIAL PRIMARY KEY,
    tenant_id            VARCHAR(64)  NOT NULL,
    assignment_id        BIGINT       NOT NULL REFERENCES practice_assignment (id),
    account_id           BIGINT       NOT NULL,
    title                VARCHAR(256) NOT NULL,
    status               VARCHAR(32)  NOT NULL DEFAULT 'NEW',
    assignee_user_id     VARCHAR(128) NULL,
    reviewer_user_id     VARCHAR(128) NULL,
    due_date             DATE         NULL,
    checklist_json       JSONB        NULL,
    comments_json        JSONB        NULL,
    time_minutes         INT          NOT NULL DEFAULT 0,
    sort_order           INT          NOT NULL DEFAULT 0,
    notes                VARCHAR(1024) NULL,
    attributes           JSONB        NULL,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at           TIMESTAMPTZ  NULL,
    CONSTRAINT ck_practice_task_status CHECK (
        status IN ('NEW', 'IN_PROGRESS', 'PENDING_REVIEW', 'COMPLETED', 'ON_HOLD', 'REWORK', 'CANCELLED')
    ),
    CONSTRAINT ck_practice_task_time_minutes CHECK (time_minutes >= 0)
);

CREATE INDEX IF NOT EXISTS idx_practice_task_tenant_assignment
    ON practice_task (tenant_id, assignment_id)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_practice_task_tenant_assignee
    ON practice_task (tenant_id, assignee_user_id)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_practice_task_tenant_status
    ON practice_task (tenant_id, status)
    WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS practice_reminder (
    id                   BIGSERIAL PRIMARY KEY,
    tenant_id            VARCHAR(64)  NOT NULL,
    target_type          VARCHAR(32)  NOT NULL,
    target_id            BIGINT       NOT NULL,
    account_id           BIGINT       NULL,
    remind_at            TIMESTAMPTZ  NOT NULL,
    interval_days        INT          NOT NULL DEFAULT 0,
    channel              VARCHAR(32)  NOT NULL DEFAULT 'IN_APP',
    status               VARCHAR(32)  NOT NULL DEFAULT 'PENDING',
    message              VARCHAR(512) NULL,
    attributes           JSONB        NULL,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at           TIMESTAMPTZ  NULL,
    CONSTRAINT ck_practice_reminder_target_type CHECK (
        target_type IN ('ASSIGNMENT', 'TASK', 'COMPLIANCE_ITEM')
    ),
    CONSTRAINT ck_practice_reminder_channel CHECK (
        channel IN ('IN_APP', 'NOTIFICATION_STUB')
    ),
    CONSTRAINT ck_practice_reminder_status CHECK (
        status IN ('PENDING', 'SENT', 'DISMISSED', 'CANCELLED')
    )
);

CREATE INDEX IF NOT EXISTS idx_practice_reminder_tenant_remind
    ON practice_reminder (tenant_id, remind_at, status)
    WHERE deleted_at IS NULL;
