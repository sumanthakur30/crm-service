-- IV-3: Commission rules (% of premium by product_type) + ledger entries.

CREATE TABLE crm_commission_rule (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       VARCHAR(64)  NOT NULL,
    product_type    VARCHAR(64)  NULL,
    insurer_code    VARCHAR(64)  NULL,
    agent_pct       NUMERIC(8, 4) NOT NULL,
    admin_pct       NUMERIC(8, 4) NOT NULL DEFAULT 0,
    priority        INT          NOT NULL DEFAULT 100,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    attributes      JSONB        NOT NULL DEFAULT '{}'::jsonb,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ  NULL,
    CONSTRAINT ck_crm_commission_rule_agent_pct CHECK (agent_pct >= 0 AND agent_pct <= 100),
    CONSTRAINT ck_crm_commission_rule_admin_pct CHECK (admin_pct >= 0 AND admin_pct <= 100)
);

CREATE INDEX idx_crm_commission_rule_tenant
    ON crm_commission_rule (tenant_id, active, priority)
    WHERE deleted_at IS NULL;

CREATE TABLE crm_commission_entry (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       VARCHAR(64)  NOT NULL,
    policy_id       BIGINT       NOT NULL REFERENCES crm_policy (id),
    agent_user_id   VARCHAR(64)  NULL,
    rule_id         BIGINT       NULL REFERENCES crm_commission_rule (id),
    base_premium    NUMERIC(18, 2) NOT NULL,
    agent_amount    NUMERIC(18, 2) NOT NULL DEFAULT 0,
    admin_amount    NUMERIC(18, 2) NOT NULL DEFAULT 0,
    currency        VARCHAR(8)   NOT NULL DEFAULT 'INR',
    status          VARCHAR(16)  NOT NULL DEFAULT 'PENDING',
    paid_at         TIMESTAMPTZ  NULL,
    attributes      JSONB        NOT NULL DEFAULT '{}'::jsonb,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ  NULL,
    CONSTRAINT ck_crm_commission_entry_status CHECK (
        status IN ('PENDING', 'PAID', 'CANCELLED')
    )
);

CREATE INDEX idx_crm_commission_entry_tenant_status
    ON crm_commission_entry (tenant_id, status, created_at DESC)
    WHERE deleted_at IS NULL;

CREATE INDEX idx_crm_commission_entry_policy
    ON crm_commission_entry (tenant_id, policy_id)
    WHERE deleted_at IS NULL;

CREATE INDEX idx_crm_commission_entry_agent
    ON crm_commission_entry (tenant_id, agent_user_id)
    WHERE deleted_at IS NULL AND agent_user_id IS NOT NULL;

-- At most one open (PENDING) or paid ledger row per policy (history via CANCELLED allowed).
CREATE UNIQUE INDEX uq_crm_commission_entry_policy_active
    ON crm_commission_entry (tenant_id, policy_id)
    WHERE deleted_at IS NULL AND status IN ('PENDING', 'PAID');

COMMENT ON TABLE crm_commission_rule IS 'Insurance commission % rules by product_type (IV-3 D9)';
COMMENT ON TABLE crm_commission_entry IS 'Insurance commission ledger; calc on policy activate';
