-- IV-2: Policy renewal ladder (one open renewal row per policy).

CREATE TABLE crm_policy_renewal (
    id                  BIGSERIAL PRIMARY KEY,
    tenant_id           VARCHAR(64)  NOT NULL,
    policy_id           BIGINT       NOT NULL REFERENCES crm_policy (id),
    due_date            DATE         NOT NULL,
    status              VARCHAR(32)  NOT NULL DEFAULT 'UPCOMING',
    reminder_offsets_json JSONB      NOT NULL DEFAULT '[30, 15, 7, 2, 0]'::jsonb,
    assigned_to         VARCHAR(128) NULL,
    renewed_policy_id   BIGINT       NULL REFERENCES crm_policy (id),
    attributes          JSONB        NOT NULL DEFAULT '{}'::jsonb,
    completed_at        TIMESTAMPTZ  NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at          TIMESTAMPTZ  NULL,
    CONSTRAINT ck_crm_policy_renewal_status CHECK (
        status IN ('UPCOMING', 'DUE', 'OVERDUE', 'RENEWED', 'LAPSED', 'CANCELLED')
    )
);

CREATE INDEX idx_crm_policy_renewal_tenant_due
    ON crm_policy_renewal (tenant_id, due_date, status)
    WHERE deleted_at IS NULL;

CREATE INDEX idx_crm_policy_renewal_policy
    ON crm_policy_renewal (tenant_id, policy_id)
    WHERE deleted_at IS NULL;

-- D8: at most one open renewal per policy.
CREATE UNIQUE INDEX uq_crm_policy_renewal_one_open
    ON crm_policy_renewal (tenant_id, policy_id)
    WHERE deleted_at IS NULL
      AND status IN ('UPCOMING', 'DUE', 'OVERDUE');

-- Allow POLICY-related tasks for renewal follow-ups.
ALTER TABLE crm_task DROP CONSTRAINT IF EXISTS ck_crm_task_related;
ALTER TABLE crm_task
    ADD CONSTRAINT ck_crm_task_related CHECK (
        related_type IN ('LEAD', 'OPPORTUNITY', 'QUOTATION', 'POLICY')
    );

COMMENT ON TABLE crm_policy_renewal IS 'Insurance policy renewal milestones (IV-2); one open row per policy';
