-- IV-1: Insurance policy book (additive). Not crm_sla_policy (idle SLA).

CREATE TABLE crm_policy (
    id                  BIGSERIAL PRIMARY KEY,
    tenant_id           VARCHAR(64)  NOT NULL,
    account_id          BIGINT       NOT NULL REFERENCES crm_account (id),
    contact_id          BIGINT       NULL REFERENCES crm_contact (id),
    lead_id             BIGINT       NULL REFERENCES crm_lead (id),
    opportunity_id      BIGINT       NULL REFERENCES crm_opportunity (id),
    policy_number       VARCHAR(64)  NULL,
    insurer_code        VARCHAR(64)  NULL,
    product_type        VARCHAR(64)  NULL,
    status              VARCHAR(32)  NOT NULL DEFAULT 'DRAFT',
    premium_amount      NUMERIC(18, 2) NULL,
    sum_insured         NUMERIC(18, 2) NULL,
    currency            VARCHAR(8)   NOT NULL DEFAULT 'INR',
    premium_frequency   VARCHAR(32)  NOT NULL DEFAULT 'YEARLY',
    start_date          DATE         NULL,
    end_date            DATE         NULL,
    next_renewal_date   DATE         NULL,
    owner_user_id       VARCHAR(64)  NULL,
    attributes          JSONB        NOT NULL DEFAULT '{}'::jsonb,
    external_refs       JSONB        NOT NULL DEFAULT '{}'::jsonb,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at          TIMESTAMPTZ  NULL,
    CONSTRAINT ck_crm_policy_status CHECK (
        status IN ('DRAFT', 'ACTIVE', 'LAPSED', 'CANCELLED', 'EXPIRED', 'RENEWED')
    ),
    CONSTRAINT ck_crm_policy_frequency CHECK (
        premium_frequency IN ('MONTHLY', 'QUARTERLY', 'HALF_YEARLY', 'YEARLY')
    )
);

CREATE UNIQUE INDEX uq_crm_policy_tenant_number
    ON crm_policy (tenant_id, policy_number)
    WHERE deleted_at IS NULL AND policy_number IS NOT NULL;

CREATE INDEX idx_crm_policy_tenant_status
    ON crm_policy (tenant_id, status)
    WHERE deleted_at IS NULL;

CREATE INDEX idx_crm_policy_tenant_renewal
    ON crm_policy (tenant_id, next_renewal_date)
    WHERE deleted_at IS NULL;

CREATE INDEX idx_crm_policy_tenant_account
    ON crm_policy (tenant_id, account_id)
    WHERE deleted_at IS NULL;

-- Allow POLICY on shared note / timeline / tag / attachment object types.
ALTER TABLE crm_note DROP CONSTRAINT IF EXISTS ck_crm_note_related;
ALTER TABLE crm_note
    ADD CONSTRAINT ck_crm_note_related CHECK (
        related_type IN ('LEAD', 'OPPORTUNITY', 'ACCOUNT', 'CONTACT', 'POLICY')
    );

ALTER TABLE crm_timeline_event DROP CONSTRAINT IF EXISTS ck_crm_timeline_related;
ALTER TABLE crm_timeline_event
    ADD CONSTRAINT ck_crm_timeline_related CHECK (
        related_type IN ('LEAD', 'OPPORTUNITY', 'ACCOUNT', 'CONTACT', 'POLICY')
    );

ALTER TABLE crm_object_tag DROP CONSTRAINT IF EXISTS ck_crm_object_tag_type;
ALTER TABLE crm_object_tag
    ADD CONSTRAINT ck_crm_object_tag_type CHECK (
        object_type IN ('LEAD', 'OPPORTUNITY', 'ACCOUNT', 'QUOTATION', 'POLICY')
    );

ALTER TABLE crm_attachment DROP CONSTRAINT IF EXISTS ck_crm_attachment_type;
ALTER TABLE crm_attachment
    ADD CONSTRAINT ck_crm_attachment_type CHECK (
        object_type IN ('LEAD', 'OPPORTUNITY', 'ACCOUNT', 'QUOTATION', 'POLICY')
    );

COMMENT ON TABLE crm_policy IS 'Insurance policy book (IV-1); distinct from crm_sla_policy idle SLA';
