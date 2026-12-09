-- IV-6: allow sequence enrollment against an insurance policy (renewal reminders).
-- Additive only — existing lead/opportunity enrollments unchanged; no tenant force-migrate.

ALTER TABLE crm_sequence_enrollment
    ADD COLUMN IF NOT EXISTS policy_id BIGINT NULL;

ALTER TABLE crm_sequence_enrollment
    DROP CONSTRAINT IF EXISTS ck_crm_enrollment_target;

ALTER TABLE crm_sequence_enrollment
    ADD CONSTRAINT ck_crm_enrollment_target CHECK (
        lead_id IS NOT NULL OR opportunity_id IS NOT NULL OR policy_id IS NOT NULL
    );

CREATE INDEX IF NOT EXISTS idx_crm_enrollment_policy
    ON crm_sequence_enrollment (tenant_id, policy_id)
    WHERE deleted_at IS NULL AND policy_id IS NOT NULL;
