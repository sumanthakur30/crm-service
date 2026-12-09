-- Phase 7 CA/CS Practice: multi-branch, portal links, AI propose/confirm stubs, integrations, audit.
-- Additive under practice_*; does not alter retail shop paths.
-- AI confirm never auto-files returns or auto-approves payments (enforced in service layer).

CREATE TABLE IF NOT EXISTS practice_branch (
    id                     BIGSERIAL PRIMARY KEY,
    tenant_id              VARCHAR(64)  NOT NULL,
    code                   VARCHAR(32)  NOT NULL,
    name                   VARCHAR(256) NOT NULL,
    city                   VARCHAR(128) NULL,
    state_code             VARCHAR(8)   NULL,
    phone                  VARCHAR(64)  NULL,
    email                  VARCHAR(256) NULL,
    active                 BOOLEAN      NOT NULL DEFAULT TRUE,
    sort_order             INT          NOT NULL DEFAULT 0,
    notes                  VARCHAR(1024) NULL,
    attributes             JSONB        NULL,
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at             TIMESTAMPTZ  NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_practice_branch_tenant_code
    ON practice_branch (tenant_id, code)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_practice_branch_tenant_active
    ON practice_branch (tenant_id, active)
    WHERE deleted_at IS NULL;

ALTER TABLE crm_account
    ADD COLUMN IF NOT EXISTS branch_id BIGINT NULL;

CREATE INDEX IF NOT EXISTS idx_crm_account_tenant_branch
    ON crm_account (tenant_id, branch_id)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_crm_account_tenant_partner
    ON crm_account (tenant_id, partner_owner_user_id)
    WHERE deleted_at IS NULL;

ALTER TABLE practice_employee
    ADD COLUMN IF NOT EXISTS branch_id BIGINT NULL;

CREATE INDEX IF NOT EXISTS idx_practice_employee_tenant_branch
    ON practice_employee (tenant_id, branch_id)
    WHERE deleted_at IS NULL;

-- Links an auth username/userId (CLIENT role) to exactly one firm client account.
CREATE TABLE IF NOT EXISTS practice_portal_user (
    id                     BIGSERIAL PRIMARY KEY,
    tenant_id              VARCHAR(64)  NOT NULL,
    account_id             BIGINT       NOT NULL,
    user_id                VARCHAR(128) NOT NULL,
    display_name           VARCHAR(256) NULL,
    email                  VARCHAR(256) NULL,
    active                 BOOLEAN      NOT NULL DEFAULT TRUE,
    attributes             JSONB        NULL,
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at             TIMESTAMPTZ  NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_practice_portal_user_tenant_user
    ON practice_portal_user (tenant_id, user_id)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_practice_portal_user_tenant_account
    ON practice_portal_user (tenant_id, account_id)
    WHERE deleted_at IS NULL;

-- AI drafts: propose stores a draft; confirm is the only mutation path (safe types only).
CREATE TABLE IF NOT EXISTS practice_ai_proposal (
    id                     BIGSERIAL PRIMARY KEY,
    tenant_id              VARCHAR(64)  NOT NULL,
    account_id             BIGINT       NULL,
    proposal_type          VARCHAR(64)  NOT NULL,
    title                  VARCHAR(512) NOT NULL,
    summary                TEXT         NULL,
    draft_payload          JSONB        NULL,
    status                 VARCHAR(32)  NOT NULL DEFAULT 'PROPOSED',
    mode                   VARCHAR(64)  NOT NULL DEFAULT 'HEURISTIC_STUB',
    created_by             VARCHAR(128) NULL,
    confirmed_by           VARCHAR(128) NULL,
    confirmed_at           TIMESTAMPTZ  NULL,
    rejected_by            VARCHAR(128) NULL,
    rejected_at            TIMESTAMPTZ  NULL,
    reject_reason          VARCHAR(512) NULL,
    result_ref             VARCHAR(256) NULL,
    attributes             JSONB        NULL,
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at             TIMESTAMPTZ  NULL,
    CONSTRAINT ck_practice_ai_proposal_type CHECK (
        proposal_type IN (
            'SEARCH_HITS',
            'CLIENT_SUMMARY',
            'DRAFT_NOTE',
            'DRAFT_TASK',
            'DRAFT_EMAIL',
            'FILING_SUGGESTION',
            'PAYMENT_SUGGESTION',
            'OTHER'
        )
    ),
    CONSTRAINT ck_practice_ai_proposal_status CHECK (
        status IN ('PROPOSED', 'CONFIRMED', 'REJECTED', 'EXPIRED')
    )
);

CREATE INDEX IF NOT EXISTS idx_practice_ai_proposal_tenant_status
    ON practice_ai_proposal (tenant_id, status)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_practice_ai_proposal_tenant_account
    ON practice_ai_proposal (tenant_id, account_id)
    WHERE deleted_at IS NULL;

-- Integration config placeholders (secrets never returned to frontend — masked).
CREATE TABLE IF NOT EXISTS practice_integration_config (
    id                     BIGSERIAL PRIMARY KEY,
    tenant_id              VARCHAR(64)  NOT NULL,
    integration_code       VARCHAR(64)  NOT NULL,
    display_name           VARCHAR(256) NOT NULL,
    enabled                BOOLEAN      NOT NULL DEFAULT FALSE,
    configured             BOOLEAN      NOT NULL DEFAULT FALSE,
    config_json            JSONB        NULL,
    secret_ref             VARCHAR(256) NULL,
    notes                  VARCHAR(1024) NULL,
    attributes             JSONB        NULL,
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at             TIMESTAMPTZ  NULL,
    CONSTRAINT ck_practice_integration_code CHECK (
        integration_code IN ('WHATSAPP', 'EMAIL', 'PAYMENT_GATEWAY', 'GST_MCA')
    )
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_practice_integration_tenant_code
    ON practice_integration_config (tenant_id, integration_code)
    WHERE deleted_at IS NULL;

-- General practice audit (portal + AI propose/confirm + branch ops).
CREATE TABLE IF NOT EXISTS practice_audit_event (
    id                     BIGSERIAL PRIMARY KEY,
    tenant_id              VARCHAR(64)  NOT NULL,
    entity_type            VARCHAR(64)  NOT NULL,
    entity_id              BIGINT       NULL,
    action                 VARCHAR(64)  NOT NULL,
    actor_user_id          VARCHAR(128) NULL,
    actor_role             VARCHAR(64)  NULL,
    summary                VARCHAR(512) NULL,
    payload                JSONB        NULL,
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_practice_audit_tenant_created
    ON practice_audit_event (tenant_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_practice_audit_tenant_entity
    ON practice_audit_event (tenant_id, entity_type, entity_id);
