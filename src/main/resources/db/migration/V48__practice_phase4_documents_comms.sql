-- Phase 4 CA/CS Practice: document vault, requests, communications, in-app notifications.
-- Additive under practice_*; does not alter retail shop or school tables.
-- File bytes stay private (BYTEA + authenticated download) — no public unauthenticated URLs.

CREATE TABLE IF NOT EXISTS practice_document_category (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         VARCHAR(64)  NOT NULL,
    code              VARCHAR(64)  NOT NULL,
    name              VARCHAR(256) NOT NULL,
    description       VARCHAR(512) NULL,
    sort_order        INT          NOT NULL DEFAULT 0,
    active            BOOLEAN      NOT NULL DEFAULT TRUE,
    attributes        JSONB        NULL,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at        TIMESTAMPTZ  NULL,
    CONSTRAINT uq_practice_doc_category_tenant_code UNIQUE (tenant_id, code)
);

CREATE INDEX IF NOT EXISTS idx_practice_doc_category_tenant_active
    ON practice_document_category (tenant_id, active)
    WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS practice_document_folder (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         VARCHAR(64)  NOT NULL,
    account_id        BIGINT       NOT NULL,
    fiscal_year       VARCHAR(16)  NOT NULL,
    name              VARCHAR(256) NOT NULL,
    category_id       BIGINT       NULL REFERENCES practice_document_category (id),
    parent_folder_id  BIGINT       NULL REFERENCES practice_document_folder (id),
    notes             VARCHAR(512) NULL,
    attributes        JSONB        NULL,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at        TIMESTAMPTZ  NULL,
    CONSTRAINT uq_practice_doc_folder_acct_fy_name UNIQUE (tenant_id, account_id, fiscal_year, name)
);

CREATE INDEX IF NOT EXISTS idx_practice_doc_folder_tenant_account
    ON practice_document_folder (tenant_id, account_id, fiscal_year)
    WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS practice_document (
    id                      BIGSERIAL PRIMARY KEY,
    tenant_id               VARCHAR(64)  NOT NULL,
    account_id              BIGINT       NOT NULL,
    folder_id               BIGINT       NULL REFERENCES practice_document_folder (id),
    category_id             BIGINT       NULL REFERENCES practice_document_category (id),
    title                   VARCHAR(256) NOT NULL,
    file_name               VARCHAR(256) NOT NULL,
    content_type            VARCHAR(128) NULL,
    size_bytes              BIGINT       NULL,
    current_version         INT          NOT NULL DEFAULT 1,
    status                  VARCHAR(32)  NOT NULL DEFAULT 'ACTIVE',
    storage_key             VARCHAR(512) NOT NULL,
    crm_attachment_id       BIGINT       NULL,
    task_id                 BIGINT       NULL,
    assignment_id           BIGINT       NULL,
    compliance_item_id      BIGINT       NULL,
    document_request_id     BIGINT       NULL,
    notes                   VARCHAR(1024) NULL,
    attributes              JSONB        NULL,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at              TIMESTAMPTZ  NULL,
    CONSTRAINT ck_practice_document_status CHECK (status IN ('ACTIVE', 'ARCHIVED'))
);

CREATE INDEX IF NOT EXISTS idx_practice_document_tenant_account
    ON practice_document (tenant_id, account_id)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_practice_document_tenant_folder
    ON practice_document (tenant_id, folder_id)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_practice_document_tenant_request
    ON practice_document (tenant_id, document_request_id)
    WHERE deleted_at IS NULL AND document_request_id IS NOT NULL;

CREATE TABLE IF NOT EXISTS practice_document_version (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         VARCHAR(64)  NOT NULL,
    document_id       BIGINT       NOT NULL REFERENCES practice_document (id),
    version_no        INT          NOT NULL,
    file_name         VARCHAR(256) NOT NULL,
    content_type      VARCHAR(128) NULL,
    size_bytes        BIGINT       NULL,
    storage_key       VARCHAR(512) NOT NULL,
    content           BYTEA        NULL,
    uploaded_by       VARCHAR(128) NULL,
    change_note       VARCHAR(512) NULL,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_practice_document_version UNIQUE (document_id, version_no)
);

CREATE INDEX IF NOT EXISTS idx_practice_document_version_doc
    ON practice_document_version (tenant_id, document_id, version_no DESC);

CREATE TABLE IF NOT EXISTS practice_document_request (
    id                   BIGSERIAL PRIMARY KEY,
    tenant_id            VARCHAR(64)  NOT NULL,
    account_id           BIGINT       NOT NULL,
    title                VARCHAR(256) NOT NULL,
    description          VARCHAR(1024) NULL,
    category_id          BIGINT       NULL REFERENCES practice_document_category (id),
    fiscal_year          VARCHAR(16)  NULL,
    status               VARCHAR(32)  NOT NULL DEFAULT 'REQUESTED',
    due_date             DATE         NULL,
    requested_by         VARCHAR(128) NULL,
    verified_by          VARCHAR(128) NULL,
    verified_at          TIMESTAMPTZ  NULL,
    rejection_reason     VARCHAR(1024) NULL,
    task_id              BIGINT       NULL,
    assignment_id        BIGINT       NULL,
    compliance_item_id   BIGINT       NULL,
    received_count       INT          NOT NULL DEFAULT 0,
    attributes           JSONB        NULL,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at           TIMESTAMPTZ  NULL,
    CONSTRAINT ck_practice_document_request_status CHECK (
        status IN ('REQUESTED', 'PARTIALLY_RECEIVED', 'RECEIVED', 'VERIFIED', 'REJECTED')
    ),
    CONSTRAINT ck_practice_document_request_received CHECK (received_count >= 0)
);

CREATE INDEX IF NOT EXISTS idx_practice_doc_request_tenant_account
    ON practice_document_request (tenant_id, account_id, status)
    WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS practice_communication_log (
    id                         BIGSERIAL PRIMARY KEY,
    tenant_id                  VARCHAR(64)  NOT NULL,
    account_id                 BIGINT       NOT NULL,
    channel                    VARCHAR(32)  NOT NULL,
    direction                  VARCHAR(16)  NOT NULL DEFAULT 'INTERNAL',
    subject                    VARCHAR(256) NULL,
    body                       VARCHAR(4000) NULL,
    occurred_at                TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by                 VARCHAR(128) NULL,
    follow_up_at               TIMESTAMPTZ  NULL,
    follow_up_done             BOOLEAN      NOT NULL DEFAULT FALSE,
    related_task_id            BIGINT       NULL,
    related_document_request_id BIGINT      NULL,
    attributes                 JSONB        NULL,
    created_at                 TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at                 TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at                 TIMESTAMPTZ  NULL,
    CONSTRAINT ck_practice_comm_channel CHECK (
        channel IN ('CALL', 'MEETING', 'NOTE', 'FOLLOW_UP', 'EMAIL_STUB', 'WHATSAPP_STUB')
    ),
    CONSTRAINT ck_practice_comm_direction CHECK (
        direction IN ('INBOUND', 'OUTBOUND', 'INTERNAL')
    )
);

CREATE INDEX IF NOT EXISTS idx_practice_comm_tenant_account
    ON practice_communication_log (tenant_id, account_id, occurred_at DESC)
    WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS practice_notification (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         VARCHAR(64)  NOT NULL,
    event_type        VARCHAR(64)  NOT NULL,
    title             VARCHAR(256) NOT NULL,
    body              VARCHAR(1024) NULL,
    account_id        BIGINT       NULL,
    target_type       VARCHAR(32)  NULL,
    target_id         BIGINT       NULL,
    recipient_user_id VARCHAR(128) NULL,
    status            VARCHAR(16)  NOT NULL DEFAULT 'UNREAD',
    channel           VARCHAR(32)  NOT NULL DEFAULT 'IN_APP',
    read_at           TIMESTAMPTZ  NULL,
    attributes        JSONB        NULL,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at        TIMESTAMPTZ  NULL,
    CONSTRAINT ck_practice_notification_event CHECK (
        event_type IN (
            'TASK_ASSIGNED', 'COMPLIANCE_DUE', 'DOC_REQUESTED', 'DOC_RECEIVED',
            'DOC_VERIFIED', 'COMM_FOLLOW_UP', 'GENERIC'
        )
    ),
    CONSTRAINT ck_practice_notification_status CHECK (
        status IN ('UNREAD', 'READ', 'DISMISSED')
    ),
    CONSTRAINT ck_practice_notification_channel CHECK (
        channel IN ('IN_APP', 'EMAIL_STUB', 'WHATSAPP_STUB')
    )
);

CREATE INDEX IF NOT EXISTS idx_practice_notification_tenant_status
    ON practice_notification (tenant_id, status, created_at DESC)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_practice_notification_tenant_recipient
    ON practice_notification (tenant_id, recipient_user_id, status)
    WHERE deleted_at IS NULL;
