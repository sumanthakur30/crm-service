-- Motor insurance Phase 1: vehicles + ownership history + policy↔vehicle schedule.
-- Extends existing crm_policy / crm_account; does not replace IV-1..IV-6 insurance pack.

CREATE TABLE crm_vehicle (
    id                      BIGSERIAL PRIMARY KEY,
    tenant_id               VARCHAR(64)  NOT NULL,
    registration_number     VARCHAR(32)  NOT NULL,
    registration_display    VARCHAR(32)  NULL,
    make                    VARCHAR(64)  NULL,
    model                   VARCHAR(64)  NULL,
    variant                 VARCHAR(64)  NULL,
    manufacturing_year      INT          NULL,
    fuel_type               VARCHAR(32)  NULL,
    vehicle_class           VARCHAR(32)  NULL,
    chassis_number          VARCHAR(64)  NULL,
    engine_number           VARCHAR(64)  NULL,
    seating_capacity        INT          NULL,
    cubic_capacity          INT          NULL,
    rto_code                VARCHAR(16)  NULL,
    attributes              JSONB        NOT NULL DEFAULT '{}'::jsonb,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at              TIMESTAMPTZ  NULL,
    CONSTRAINT ck_crm_vehicle_fuel CHECK (
        fuel_type IS NULL OR fuel_type IN (
            'PETROL', 'DIESEL', 'CNG', 'ELECTRIC', 'HYBRID', 'OTHER'
        )
    ),
    CONSTRAINT ck_crm_vehicle_class CHECK (
        vehicle_class IS NULL OR vehicle_class IN (
            'TWO_WHEELER', 'PRIVATE_CAR', 'COMMERCIAL', 'GCV', 'PCV', 'OTHER'
        )
    )
);

CREATE UNIQUE INDEX uq_crm_vehicle_tenant_reg
    ON crm_vehicle (tenant_id, registration_number)
    WHERE deleted_at IS NULL;

CREATE INDEX idx_crm_vehicle_tenant_updated
    ON crm_vehicle (tenant_id, updated_at DESC)
    WHERE deleted_at IS NULL;

CREATE INDEX idx_crm_vehicle_tenant_make_model
    ON crm_vehicle (tenant_id, make, model)
    WHERE deleted_at IS NULL;

CREATE TABLE crm_vehicle_owner (
    id                      BIGSERIAL PRIMARY KEY,
    tenant_id               VARCHAR(64)  NOT NULL,
    vehicle_id              BIGINT       NOT NULL REFERENCES crm_vehicle (id),
    account_id              BIGINT       NOT NULL REFERENCES crm_account (id),
    ownership_role          VARCHAR(32)  NOT NULL DEFAULT 'REGISTERED_OWNER',
    is_primary              BOOLEAN      NOT NULL DEFAULT TRUE,
    effective_from          DATE         NOT NULL DEFAULT CURRENT_DATE,
    effective_to            DATE         NULL,
    attributes              JSONB        NOT NULL DEFAULT '{}'::jsonb,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at              TIMESTAMPTZ  NULL,
    CONSTRAINT ck_crm_vehicle_owner_role CHECK (
        ownership_role IN ('REGISTERED_OWNER', 'FINANCER', 'USER')
    ),
    CONSTRAINT ck_crm_vehicle_owner_dates CHECK (
        effective_to IS NULL OR effective_to >= effective_from
    )
);

CREATE INDEX idx_crm_vehicle_owner_vehicle
    ON crm_vehicle_owner (tenant_id, vehicle_id)
    WHERE deleted_at IS NULL;

CREATE INDEX idx_crm_vehicle_owner_account
    ON crm_vehicle_owner (tenant_id, account_id)
    WHERE deleted_at IS NULL;

-- Current (open) primary owner per vehicle — history rows close effective_to.
CREATE UNIQUE INDEX uq_crm_vehicle_owner_open_primary
    ON crm_vehicle_owner (tenant_id, vehicle_id)
    WHERE deleted_at IS NULL
      AND is_primary = TRUE
      AND effective_to IS NULL;

CREATE TABLE crm_policy_vehicle (
    id                      BIGSERIAL PRIMARY KEY,
    tenant_id               VARCHAR(64)  NOT NULL,
    policy_id               BIGINT       NOT NULL REFERENCES crm_policy (id),
    vehicle_id              BIGINT       NOT NULL REFERENCES crm_vehicle (id),
    schedule_no             INT          NOT NULL DEFAULT 1,
    cover_type              VARCHAR(32)  NULL,
    idv_amount              NUMERIC(18, 2) NULL,
    premium_amount          NUMERIC(18, 2) NULL,
    attributes              JSONB        NOT NULL DEFAULT '{}'::jsonb,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at              TIMESTAMPTZ  NULL,
    CONSTRAINT ck_crm_policy_vehicle_cover CHECK (
        cover_type IS NULL OR cover_type IN (
            'COMPREHENSIVE', 'THIRD_PARTY', 'OWN_DAMAGE'
        )
    ),
    CONSTRAINT ck_crm_policy_vehicle_schedule CHECK (schedule_no >= 1)
);

CREATE UNIQUE INDEX uq_crm_policy_vehicle_pair
    ON crm_policy_vehicle (tenant_id, policy_id, vehicle_id)
    WHERE deleted_at IS NULL;

CREATE UNIQUE INDEX uq_crm_policy_vehicle_schedule
    ON crm_policy_vehicle (tenant_id, policy_id, schedule_no)
    WHERE deleted_at IS NULL;

CREATE INDEX idx_crm_policy_vehicle_policy
    ON crm_policy_vehicle (tenant_id, policy_id)
    WHERE deleted_at IS NULL;

CREATE INDEX idx_crm_policy_vehicle_vehicle
    ON crm_policy_vehicle (tenant_id, vehicle_id)
    WHERE deleted_at IS NULL;

-- Allow VEHICLE on shared note / timeline / tag / attachment object types.
ALTER TABLE crm_note DROP CONSTRAINT IF EXISTS ck_crm_note_related;
ALTER TABLE crm_note
    ADD CONSTRAINT ck_crm_note_related CHECK (
        related_type IN ('LEAD', 'OPPORTUNITY', 'ACCOUNT', 'CONTACT', 'POLICY', 'VEHICLE')
    );

ALTER TABLE crm_timeline_event DROP CONSTRAINT IF EXISTS ck_crm_timeline_related;
ALTER TABLE crm_timeline_event
    ADD CONSTRAINT ck_crm_timeline_related CHECK (
        related_type IN ('LEAD', 'OPPORTUNITY', 'ACCOUNT', 'CONTACT', 'POLICY', 'VEHICLE')
    );

ALTER TABLE crm_object_tag DROP CONSTRAINT IF EXISTS ck_crm_object_tag_type;
ALTER TABLE crm_object_tag
    ADD CONSTRAINT ck_crm_object_tag_type CHECK (
        object_type IN ('LEAD', 'OPPORTUNITY', 'ACCOUNT', 'QUOTATION', 'POLICY', 'VEHICLE')
    );

ALTER TABLE crm_attachment DROP CONSTRAINT IF EXISTS ck_crm_attachment_type;
ALTER TABLE crm_attachment
    ADD CONSTRAINT ck_crm_attachment_type CHECK (
        object_type IN ('LEAD', 'OPPORTUNITY', 'ACCOUNT', 'QUOTATION', 'POLICY', 'VEHICLE')
    );

COMMENT ON TABLE crm_vehicle IS 'Motor vehicle register (Phase 1); registration unique per tenant';
COMMENT ON TABLE crm_vehicle_owner IS 'Account↔vehicle ownership with effective dating (history preserved)';
COMMENT ON TABLE crm_policy_vehicle IS 'Policy↔vehicle M:N schedule (individual + fleet); history stays on prior policy rows after renewal';
