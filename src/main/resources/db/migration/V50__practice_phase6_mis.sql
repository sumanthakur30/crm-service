-- Phase 6 CA/CS Practice: employees, timesheets, MIS (profitability / exceptions / briefing).
-- Additive under practice_*; does not alter retail shop paths.

CREATE TABLE IF NOT EXISTS practice_employee (
    id                     BIGSERIAL PRIMARY KEY,
    tenant_id              VARCHAR(64)  NOT NULL,
    user_id                VARCHAR(128) NULL,
    display_name           VARCHAR(256) NOT NULL,
    email                  VARCHAR(256) NULL,
    role_code              VARCHAR(32)  NOT NULL DEFAULT 'EXECUTIVE',
    skills_json            JSONB        NULL,
    cost_rate_per_hour     NUMERIC(18, 2) NOT NULL DEFAULT 500.00,
    bill_rate_per_hour     NUMERIC(18, 2) NULL,
    capacity_hours_week    NUMERIC(8, 2)  NOT NULL DEFAULT 40.00,
    active                 BOOLEAN      NOT NULL DEFAULT TRUE,
    sort_order             INT          NOT NULL DEFAULT 0,
    notes                  VARCHAR(1024) NULL,
    attributes             JSONB        NULL,
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at             TIMESTAMPTZ  NULL,
    CONSTRAINT ck_practice_employee_role CHECK (
        role_code IN ('PARTNER', 'MANAGER', 'EXECUTIVE', 'ARTICLE', 'INTERN', 'ACCOUNTANT', 'OTHER')
    ),
    CONSTRAINT ck_practice_employee_cost CHECK (cost_rate_per_hour >= 0),
    CONSTRAINT ck_practice_employee_capacity CHECK (capacity_hours_week >= 0)
);

CREATE INDEX IF NOT EXISTS idx_practice_employee_tenant_active
    ON practice_employee (tenant_id, active)
    WHERE deleted_at IS NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_practice_employee_tenant_user
    ON practice_employee (tenant_id, user_id)
    WHERE deleted_at IS NULL AND user_id IS NOT NULL;

CREATE TABLE IF NOT EXISTS practice_timesheet (
    id                     BIGSERIAL PRIMARY KEY,
    tenant_id              VARCHAR(64)  NOT NULL,
    employee_id            BIGINT       NOT NULL REFERENCES practice_employee (id),
    account_id             BIGINT       NOT NULL,
    assignment_id          BIGINT       NULL REFERENCES practice_assignment (id),
    task_id                BIGINT       NULL REFERENCES practice_task (id),
    work_date              DATE         NOT NULL,
    hours                  NUMERIC(8, 2) NOT NULL,
    billable               BOOLEAN      NOT NULL DEFAULT TRUE,
    description            VARCHAR(1024) NULL,
    status                 VARCHAR(32)  NOT NULL DEFAULT 'DRAFT',
    approved_by            VARCHAR(128) NULL,
    approved_at            TIMESTAMPTZ  NULL,
    reject_reason          VARCHAR(512) NULL,
    attributes             JSONB        NULL,
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at             TIMESTAMPTZ  NULL,
    CONSTRAINT ck_practice_timesheet_hours CHECK (hours > 0),
    CONSTRAINT ck_practice_timesheet_status CHECK (
        status IN ('DRAFT', 'SUBMITTED', 'APPROVED', 'REJECTED')
    )
);

CREATE INDEX IF NOT EXISTS idx_practice_timesheet_tenant_date
    ON practice_timesheet (tenant_id, work_date)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_practice_timesheet_tenant_employee
    ON practice_timesheet (tenant_id, employee_id, work_date)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_practice_timesheet_tenant_account
    ON practice_timesheet (tenant_id, account_id, work_date)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_practice_timesheet_tenant_status
    ON practice_timesheet (tenant_id, status)
    WHERE deleted_at IS NULL;
