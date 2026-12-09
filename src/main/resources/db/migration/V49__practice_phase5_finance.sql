-- Phase 5 CA/CS Practice: GST invoices, payments/receipts, credit/debit notes, expenses, ageing.
-- Additive under practice_*; does not alter retail shop or account-service tables.
-- Tax rates live in CRM (effective-dated) — see architecture A31; gateway still routes gst-service for retail.

CREATE TABLE IF NOT EXISTS practice_tax_rate (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         VARCHAR(64)  NOT NULL,
    sac_code          VARCHAR(16)  NOT NULL,
    description       VARCHAR(256) NULL,
    rate_percent      NUMERIC(8, 3) NOT NULL,
    effective_from    DATE         NOT NULL,
    effective_to      DATE         NULL,
    active            BOOLEAN      NOT NULL DEFAULT TRUE,
    attributes        JSONB        NULL,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at        TIMESTAMPTZ  NULL,
    CONSTRAINT ck_practice_tax_rate_percent CHECK (rate_percent >= 0 AND rate_percent <= 100)
);

CREATE INDEX IF NOT EXISTS idx_practice_tax_rate_tenant_sac
    ON practice_tax_rate (tenant_id, sac_code, effective_from)
    WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS practice_invoice_sequence (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         VARCHAR(64)  NOT NULL,
    fiscal_year       VARCHAR(16)  NOT NULL,
    next_number       INT          NOT NULL DEFAULT 1,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_practice_invoice_seq_tenant_fy UNIQUE (tenant_id, fiscal_year),
    CONSTRAINT ck_practice_invoice_seq_next CHECK (next_number >= 1)
);

CREATE TABLE IF NOT EXISTS practice_invoice (
    id                   BIGSERIAL PRIMARY KEY,
    tenant_id            VARCHAR(64)  NOT NULL,
    account_id           BIGINT       NOT NULL,
    invoice_number       VARCHAR(64)  NOT NULL,
    fiscal_year          VARCHAR(16)  NOT NULL,
    status               VARCHAR(32)  NOT NULL DEFAULT 'DRAFT',
    invoice_date         DATE         NOT NULL,
    due_date             DATE         NULL,
    place_of_supply      VARCHAR(8)   NULL,
    firm_state_code      VARCHAR(8)   NULL,
    client_state_code    VARCHAR(8)   NULL,
    client_gstin         VARCHAR(20)  NULL,
    firm_gstin           VARCHAR(20)  NULL,
    supply_type          VARCHAR(16)  NOT NULL DEFAULT 'INTRA',
    currency             VARCHAR(8)   NOT NULL DEFAULT 'INR',
    taxable_amount       NUMERIC(18, 2) NOT NULL DEFAULT 0,
    cgst_amount          NUMERIC(18, 2) NOT NULL DEFAULT 0,
    sgst_amount          NUMERIC(18, 2) NOT NULL DEFAULT 0,
    igst_amount          NUMERIC(18, 2) NOT NULL DEFAULT 0,
    total_amount         NUMERIC(18, 2) NOT NULL DEFAULT 0,
    paid_amount          NUMERIC(18, 2) NOT NULL DEFAULT 0,
    credit_note_amount   NUMERIC(18, 2) NOT NULL DEFAULT 0,
    outstanding_amount   NUMERIC(18, 2) NOT NULL DEFAULT 0,
    notes                VARCHAR(1024) NULL,
    cancelled_at         TIMESTAMPTZ  NULL,
    cancel_reason        VARCHAR(512) NULL,
    cancelled_by         VARCHAR(128) NULL,
    issued_at            TIMESTAMPTZ  NULL,
    attributes           JSONB        NULL,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at           TIMESTAMPTZ  NULL,
    CONSTRAINT uq_practice_invoice_tenant_number UNIQUE (tenant_id, invoice_number),
    CONSTRAINT ck_practice_invoice_status CHECK (
        status IN ('DRAFT', 'ISSUED', 'PARTIAL', 'PAID', 'CANCELLED')
    ),
    CONSTRAINT ck_practice_invoice_supply CHECK (supply_type IN ('INTRA', 'INTER'))
);

CREATE INDEX IF NOT EXISTS idx_practice_invoice_tenant_account
    ON practice_invoice (tenant_id, account_id)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_practice_invoice_tenant_status
    ON practice_invoice (tenant_id, status)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_practice_invoice_tenant_due
    ON practice_invoice (tenant_id, due_date)
    WHERE deleted_at IS NULL AND status IN ('ISSUED', 'PARTIAL');

CREATE TABLE IF NOT EXISTS practice_invoice_line (
    id                   BIGSERIAL PRIMARY KEY,
    tenant_id            VARCHAR(64)  NOT NULL,
    invoice_id           BIGINT       NOT NULL REFERENCES practice_invoice (id),
    line_no              INT          NOT NULL,
    line_type            VARCHAR(32)  NOT NULL DEFAULT 'OTHER',
    description          VARCHAR(512) NOT NULL,
    sac_code             VARCHAR(16)  NULL,
    quantity             NUMERIC(18, 4) NOT NULL DEFAULT 1,
    unit_rate            NUMERIC(18, 2) NOT NULL DEFAULT 0,
    taxable_amount       NUMERIC(18, 2) NOT NULL DEFAULT 0,
    gst_rate_percent     NUMERIC(8, 3)  NOT NULL DEFAULT 0,
    cgst_amount          NUMERIC(18, 2) NOT NULL DEFAULT 0,
    sgst_amount          NUMERIC(18, 2) NOT NULL DEFAULT 0,
    igst_amount          NUMERIC(18, 2) NOT NULL DEFAULT 0,
    line_total           NUMERIC(18, 2) NOT NULL DEFAULT 0,
    subscription_id      BIGINT       NULL,
    assignment_id        BIGINT       NULL,
    hours                NUMERIC(18, 4) NULL,
    attributes           JSONB        NULL,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at           TIMESTAMPTZ  NULL,
    CONSTRAINT ck_practice_invoice_line_type CHECK (
        line_type IN ('RETAINERSHIP', 'ASSIGNMENT', 'HOURLY', 'OTHER')
    ),
    CONSTRAINT uq_practice_invoice_line_no UNIQUE (invoice_id, line_no)
);

CREATE INDEX IF NOT EXISTS idx_practice_invoice_line_invoice
    ON practice_invoice_line (tenant_id, invoice_id)
    WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS practice_payment (
    id                   BIGSERIAL PRIMARY KEY,
    tenant_id            VARCHAR(64)  NOT NULL,
    invoice_id           BIGINT       NOT NULL REFERENCES practice_invoice (id),
    account_id           BIGINT       NOT NULL,
    receipt_number       VARCHAR(64)  NOT NULL,
    amount               NUMERIC(18, 2) NOT NULL,
    payment_date         DATE         NOT NULL,
    method               VARCHAR(32)  NOT NULL DEFAULT 'NEFT',
    reference            VARCHAR(128) NULL,
    notes                VARCHAR(512) NULL,
    attributes           JSONB        NULL,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at           TIMESTAMPTZ  NULL,
    CONSTRAINT uq_practice_payment_tenant_receipt UNIQUE (tenant_id, receipt_number),
    CONSTRAINT ck_practice_payment_amount CHECK (amount > 0),
    CONSTRAINT ck_practice_payment_method CHECK (
        method IN ('CASH', 'NEFT', 'UPI', 'CHEQUE', 'CARD', 'OTHER')
    )
);

CREATE INDEX IF NOT EXISTS idx_practice_payment_tenant_invoice
    ON practice_payment (tenant_id, invoice_id)
    WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS practice_credit_note (
    id                   BIGSERIAL PRIMARY KEY,
    tenant_id            VARCHAR(64)  NOT NULL,
    invoice_id           BIGINT       NOT NULL REFERENCES practice_invoice (id),
    account_id           BIGINT       NOT NULL,
    credit_note_number   VARCHAR(64)  NOT NULL,
    status               VARCHAR(32)  NOT NULL DEFAULT 'ISSUED',
    note_date            DATE         NOT NULL,
    amount               NUMERIC(18, 2) NOT NULL,
    reason               VARCHAR(512) NULL,
    attributes           JSONB        NULL,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at           TIMESTAMPTZ  NULL,
    CONSTRAINT uq_practice_credit_note_tenant_number UNIQUE (tenant_id, credit_note_number),
    CONSTRAINT ck_practice_credit_note_amount CHECK (amount > 0),
    CONSTRAINT ck_practice_credit_note_status CHECK (status IN ('ISSUED', 'CANCELLED'))
);

CREATE INDEX IF NOT EXISTS idx_practice_credit_note_invoice
    ON practice_credit_note (tenant_id, invoice_id)
    WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS practice_debit_note (
    id                   BIGSERIAL PRIMARY KEY,
    tenant_id            VARCHAR(64)  NOT NULL,
    invoice_id           BIGINT       NULL REFERENCES practice_invoice (id),
    account_id           BIGINT       NOT NULL,
    debit_note_number    VARCHAR(64)  NOT NULL,
    status               VARCHAR(32)  NOT NULL DEFAULT 'ISSUED',
    note_date            DATE         NOT NULL,
    amount               NUMERIC(18, 2) NOT NULL,
    reason               VARCHAR(512) NULL,
    attributes           JSONB        NULL,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at           TIMESTAMPTZ  NULL,
    CONSTRAINT uq_practice_debit_note_tenant_number UNIQUE (tenant_id, debit_note_number),
    CONSTRAINT ck_practice_debit_note_amount CHECK (amount > 0),
    CONSTRAINT ck_practice_debit_note_status CHECK (status IN ('ISSUED', 'CANCELLED'))
);

CREATE INDEX IF NOT EXISTS idx_practice_debit_note_account
    ON practice_debit_note (tenant_id, account_id)
    WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS practice_expense_category (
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
    CONSTRAINT uq_practice_expense_category_tenant_code UNIQUE (tenant_id, code)
);

CREATE TABLE IF NOT EXISTS practice_expense (
    id                   BIGSERIAL PRIMARY KEY,
    tenant_id            VARCHAR(64)  NOT NULL,
    category_id          BIGINT       NULL REFERENCES practice_expense_category (id),
    expense_date         DATE         NOT NULL,
    amount               NUMERIC(18, 2) NOT NULL,
    description          VARCHAR(512) NOT NULL,
    vendor_name          VARCHAR(256) NULL,
    payment_method       VARCHAR(32)  NULL,
    reference            VARCHAR(128) NULL,
    attributes           JSONB        NULL,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at           TIMESTAMPTZ  NULL,
    CONSTRAINT ck_practice_expense_amount CHECK (amount > 0)
);

CREATE INDEX IF NOT EXISTS idx_practice_expense_tenant_date
    ON practice_expense (tenant_id, expense_date)
    WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS practice_finance_audit (
    id                   BIGSERIAL PRIMARY KEY,
    tenant_id            VARCHAR(64)  NOT NULL,
    entity_type          VARCHAR(64)  NOT NULL,
    entity_id            BIGINT       NOT NULL,
    action               VARCHAR(64)  NOT NULL,
    actor_user_id        VARCHAR(128) NULL,
    summary              VARCHAR(512) NULL,
    payload              JSONB        NULL,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_practice_finance_audit_entity
    ON practice_finance_audit (tenant_id, entity_type, entity_id, created_at DESC);
