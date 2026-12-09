-- Phase 2 CA/CS Practice: service catalogue items, client subscriptions, proposals / engagement letters.
-- Additive under practice_*; does not alter retail shop or insurance tables.

CREATE TABLE IF NOT EXISTS practice_service_item (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       VARCHAR(64)  NOT NULL,
    category_id     BIGINT       NOT NULL REFERENCES practice_service_category (id),
    code            VARCHAR(64)  NOT NULL,
    name            VARCHAR(256) NOT NULL,
    description     VARCHAR(1024) NULL,
    default_fee     NUMERIC(18, 2) NULL,
    fee_frequency   VARCHAR(32)  NOT NULL DEFAULT 'YEARLY',
    sac_code        VARCHAR(16)  NULL,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    sort_order      INT          NOT NULL DEFAULT 0,
    attributes      JSONB        NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ  NULL,
    CONSTRAINT uq_practice_service_item_tenant_code UNIQUE (tenant_id, code),
    CONSTRAINT ck_practice_service_item_fee_frequency CHECK (
        fee_frequency IN ('ONE_TIME', 'MONTHLY', 'QUARTERLY', 'HALF_YEARLY', 'YEARLY')
    )
);

CREATE INDEX IF NOT EXISTS idx_practice_service_item_tenant_cat
    ON practice_service_item (tenant_id, category_id)
    WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS practice_client_subscription (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       VARCHAR(64)  NOT NULL,
    account_id      BIGINT       NOT NULL,
    service_item_id BIGINT       NULL REFERENCES practice_service_item (id),
    category_id     BIGINT       NULL REFERENCES practice_service_category (id),
    service_name    VARCHAR(256) NOT NULL,
    fee_amount      NUMERIC(18, 2) NOT NULL DEFAULT 0,
    fee_frequency   VARCHAR(32)  NOT NULL DEFAULT 'YEARLY',
    retainership    BOOLEAN      NOT NULL DEFAULT FALSE,
    billing_day     INT          NULL,
    start_date      DATE         NULL,
    end_date        DATE         NULL,
    status          VARCHAR(32)  NOT NULL DEFAULT 'ACTIVE',
    notes           VARCHAR(1024) NULL,
    proposal_id     BIGINT       NULL,
    attributes      JSONB        NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ  NULL,
    CONSTRAINT ck_practice_client_sub_fee_frequency CHECK (
        fee_frequency IN ('ONE_TIME', 'MONTHLY', 'QUARTERLY', 'HALF_YEARLY', 'YEARLY')
    ),
    CONSTRAINT ck_practice_client_sub_status CHECK (
        status IN ('ACTIVE', 'PAUSED', 'ENDED')
    ),
    CONSTRAINT ck_practice_client_sub_billing_day CHECK (
        billing_day IS NULL OR (billing_day >= 1 AND billing_day <= 28)
    )
);

CREATE INDEX IF NOT EXISTS idx_practice_client_sub_tenant_account
    ON practice_client_subscription (tenant_id, account_id)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_practice_client_sub_tenant_status
    ON practice_client_subscription (tenant_id, status)
    WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS practice_proposal (
    id                   BIGSERIAL PRIMARY KEY,
    tenant_id            VARCHAR(64)  NOT NULL,
    account_id           BIGINT       NULL,
    lead_id              BIGINT       NULL,
    opportunity_id       BIGINT       NULL,
    proposal_number      VARCHAR(64)  NOT NULL,
    title                VARCHAR(256) NOT NULL,
    status               VARCHAR(32)  NOT NULL DEFAULT 'DRAFT',
    version_no           INT          NOT NULL DEFAULT 1,
    supersedes_id        BIGINT       NULL,
    fee_total            NUMERIC(18, 2) NOT NULL DEFAULT 0,
    currency             VARCHAR(8)   NOT NULL DEFAULT 'INR',
    valid_until          DATE         NULL,
    engagement_letter    TEXT         NULL,
    terms                TEXT         NULL,
    lines_json           JSONB        NULL,
    attributes           JSONB        NULL,
    sent_at              TIMESTAMPTZ  NULL,
    accepted_at          TIMESTAMPTZ  NULL,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at           TIMESTAMPTZ  NULL,
    CONSTRAINT uq_practice_proposal_tenant_number_version UNIQUE (tenant_id, proposal_number, version_no),
    CONSTRAINT ck_practice_proposal_status CHECK (
        status IN ('DRAFT', 'SENT', 'ACCEPTED', 'REJECTED', 'SUPERSEDED')
    )
);

CREATE INDEX IF NOT EXISTS idx_practice_proposal_tenant_status
    ON practice_proposal (tenant_id, status)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_practice_proposal_tenant_account
    ON practice_proposal (tenant_id, account_id)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_practice_proposal_tenant_lead
    ON practice_proposal (tenant_id, lead_id)
    WHERE deleted_at IS NULL;

-- Optional letter column on category for A–F catalogue grouping (nullable for Phase 1 rows).
ALTER TABLE practice_service_category
    ADD COLUMN IF NOT EXISTS letter CHAR(1) NULL;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'ck_practice_service_category_letter'
    ) THEN
        ALTER TABLE practice_service_category
            ADD CONSTRAINT ck_practice_service_category_letter CHECK (
                letter IS NULL OR letter IN ('A', 'B', 'C', 'D', 'E', 'F')
            );
    END IF;
END $$;
