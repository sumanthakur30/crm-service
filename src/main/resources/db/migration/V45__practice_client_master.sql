-- Phase 1 CA/CS Practice: Client Master fields on crm_account + service category stub.
-- Additive; retail/insurance accounts remain valid (defaults + NULL-safe).

ALTER TABLE crm_account
    ADD COLUMN IF NOT EXISTS entity_type VARCHAR(32) NOT NULL DEFAULT 'OTHER',
    ADD COLUMN IF NOT EXISTS client_status VARCHAR(32) NOT NULL DEFAULT 'PROSPECT',
    ADD COLUMN IF NOT EXISTS pan VARCHAR(16) NULL,
    ADD COLUMN IF NOT EXISTS tan VARCHAR(16) NULL,
    ADD COLUMN IF NOT EXISTS cin VARCHAR(32) NULL,
    ADD COLUMN IF NOT EXISTS llpin VARCHAR(32) NULL,
    ADD COLUMN IF NOT EXISTS trade_name VARCHAR(256) NULL,
    ADD COLUMN IF NOT EXISTS partner_owner_user_id VARCHAR(64) NULL;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'ck_crm_account_entity_type'
    ) THEN
        ALTER TABLE crm_account
            ADD CONSTRAINT ck_crm_account_entity_type CHECK (
                entity_type IN (
                    'INDIVIDUAL',
                    'PROPRIETORSHIP',
                    'PARTNERSHIP',
                    'LLP',
                    'PVT_LTD',
                    'PUBLIC_LTD',
                    'TRUST',
                    'SOCIETY',
                    'SECTION_8',
                    'OTHER'
                )
            );
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'ck_crm_account_client_status'
    ) THEN
        ALTER TABLE crm_account
            ADD CONSTRAINT ck_crm_account_client_status CHECK (
                client_status IN ('PROSPECT', 'ACTIVE', 'ON_HOLD', 'INACTIVE', 'CLOSED')
            );
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_crm_account_tenant_status
    ON crm_account (tenant_id, client_status)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_crm_account_tenant_entity
    ON crm_account (tenant_id, entity_type)
    WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS practice_service_category (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       VARCHAR(64)  NOT NULL,
    code            VARCHAR(64)  NOT NULL,
    name            VARCHAR(128) NOT NULL,
    description     VARCHAR(512) NULL,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    sort_order      INT          NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ  NULL,
    CONSTRAINT uq_practice_service_category_tenant_code UNIQUE (tenant_id, code)
);

CREATE INDEX IF NOT EXISTS idx_practice_service_category_tenant
    ON practice_service_category (tenant_id)
    WHERE deleted_at IS NULL;
