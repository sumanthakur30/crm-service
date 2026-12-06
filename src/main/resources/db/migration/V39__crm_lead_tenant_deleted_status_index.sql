-- Phase 8 (performance audit): the 60 s CrmMaintenanceJobs tick (SlaTaskService.processAging) filters leads by
-- tenant_id, deleted_at IS NULL and status = 'OPEN'. Existing crm_lead indexes lead with (tenant_id) or
-- (tenant_id, <other column>) and none carries status, so the tick seq-scans crm_lead.
-- Additive only: no existing index is dropped or altered.
CREATE INDEX IF NOT EXISTS idx_crm_lead_tenant_deleted_status
    ON crm_lead (tenant_id, deleted_at, status);

-- Rollback (run manually; safe, no code depends on the index):
--   DROP INDEX IF EXISTS idx_crm_lead_tenant_deleted_status;
