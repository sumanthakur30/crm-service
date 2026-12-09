-- Phase 2b: support scoped status counts for analytics dashboards and list filters.

CREATE INDEX IF NOT EXISTS idx_crm_lead_tenant_status
    ON crm_lead (tenant_id, status)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_crm_opp_tenant_status
    ON crm_opportunity (tenant_id, status)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_crm_lead_tenant_source
    ON crm_lead (tenant_id, source_code)
    WHERE deleted_at IS NULL;