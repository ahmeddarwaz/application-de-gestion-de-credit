-- =============================================================================
-- V1__create_schema.sql
-- BCMS full schema — 14 tables, JOINED inheritance, BYTEA, NUMERIC(15,2)
-- All timestamps: TIMESTAMP WITH TIME ZONE
-- All financial columns: NUMERIC(15,2) — no FLOAT/DOUBLE/REAL anywhere
-- Binary content: BYTEA — no OID, no @Lob
-- =============================================================================

-- Shared sequence (allocationSize=50 matches BaseEntity @SequenceGenerator)
CREATE SEQUENCE bcms_seq
    START 1
    INCREMENT 50;

-- =============================================================================
-- JOINED INHERITANCE ROOT
-- utilisateur is the parent table; client and charge_clientele are joined subtables
-- =============================================================================

CREATE TABLE utilisateur (
    id          BIGINT PRIMARY KEY DEFAULT nextval('bcms_seq'),
    dtype       VARCHAR(31)  NOT NULL,
    email       VARCHAR(255) NOT NULL UNIQUE,
    password    VARCHAR(255) NOT NULL,
    role        VARCHAR(50)  NOT NULL,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL
);

-- charge_clientele must be created before client because client references it
CREATE TABLE charge_clientele (
    id          BIGINT PRIMARY KEY REFERENCES utilisateur(id),
    matricule   VARCHAR(100),
    department  VARCHAR(100)
);

CREATE TABLE client (
    id                    BIGINT PRIMARY KEY REFERENCES utilisateur(id),
    cin                   VARCHAR(50),
    full_name             VARCHAR(255),
    date_of_birth         TIMESTAMP WITH TIME ZONE,
    address               VARCHAR(500),
    phone                 VARCHAR(50),
    monthly_income        NUMERIC(15,2),
    employer              VARCHAR(255),
    employment_type       VARCHAR(100),
    charge_clientele_id   BIGINT REFERENCES charge_clientele(id)
);

-- =============================================================================
-- REFERENCE DATA
-- =============================================================================

CREATE TABLE loan_type (
    id                    BIGINT PRIMARY KEY DEFAULT nextval('bcms_seq'),
    code                  VARCHAR(100) NOT NULL UNIQUE,
    label                 VARCHAR(255) NOT NULL,
    default_rate          NUMERIC(15,2) NOT NULL,
    min_amount            NUMERIC(15,2) NOT NULL,
    max_amount            NUMERIC(15,2) NOT NULL,
    max_duration_months   INTEGER NOT NULL,
    created_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at            TIMESTAMP WITH TIME ZONE NOT NULL
);

-- =============================================================================
-- LOAN REQUEST LIFECYCLE
-- =============================================================================

CREATE TABLE demande_credit (
    id              BIGINT PRIMARY KEY DEFAULT nextval('bcms_seq'),
    client_id       BIGINT NOT NULL REFERENCES client(id),
    loan_type_id    BIGINT NOT NULL REFERENCES loan_type(id),
    amount          NUMERIC(15,2) NOT NULL,
    duration_months INTEGER NOT NULL,
    purpose         VARCHAR(1000),
    status          VARCHAR(50) NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL
);

-- document metadata (no binary content here — content split to document_content)
CREATE TABLE document (
    id                  BIGINT PRIMARY KEY DEFAULT nextval('bcms_seq'),
    demande_credit_id   BIGINT NOT NULL REFERENCES demande_credit(id),
    original_filename   VARCHAR(500),
    mime_type           VARCHAR(100),
    file_size           BIGINT,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL
);

-- binary content stored as inline BYTEA — never OID/LargeObject
CREATE TABLE document_content (
    id          BIGINT PRIMARY KEY DEFAULT nextval('bcms_seq'),
    document_id BIGINT NOT NULL UNIQUE REFERENCES document(id),
    data        BYTEA,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL
);

-- =============================================================================
-- CREDIT & REPAYMENT SCHEDULE
-- =============================================================================

CREATE TABLE credit (
    id                  BIGINT PRIMARY KEY DEFAULT nextval('bcms_seq'),
    demande_credit_id   BIGINT NOT NULL REFERENCES demande_credit(id),
    loan_type           VARCHAR(100),
    principal_amount    NUMERIC(15,2) NOT NULL,
    annual_rate         NUMERIC(15,2) NOT NULL,
    start_date          TIMESTAMP WITH TIME ZONE,
    total_installments  INTEGER NOT NULL,
    total_cost          NUMERIC(15,2) NOT NULL,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE echeancier (
    id          BIGINT PRIMARY KEY DEFAULT nextval('bcms_seq'),
    credit_id   BIGINT NOT NULL UNIQUE REFERENCES credit(id),
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE echeance (
    id                  BIGINT PRIMARY KEY DEFAULT nextval('bcms_seq'),
    echeancier_id       BIGINT NOT NULL REFERENCES echeancier(id),
    sequence_number     INTEGER NOT NULL,
    due_date            TIMESTAMP WITH TIME ZONE NOT NULL,
    principal_amount    NUMERIC(15,2) NOT NULL,
    interest_amount     NUMERIC(15,2) NOT NULL,
    total_payment       NUMERIC(15,2) NOT NULL,
    remaining_balance   NUMERIC(15,2) NOT NULL,
    status              VARCHAR(50) NOT NULL,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL
);

-- =============================================================================
-- PAYMENT
-- =============================================================================

CREATE TABLE paiement (
    id                  BIGINT PRIMARY KEY DEFAULT nextval('bcms_seq'),
    echeance_id         BIGINT NOT NULL REFERENCES echeance(id),
    amount              NUMERIC(15,2) NOT NULL,
    payment_date        TIMESTAMP WITH TIME ZONE NOT NULL,
    payment_method      VARCHAR(100),
    charge_clientele_id BIGINT REFERENCES charge_clientele(id),
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL
);

-- =============================================================================
-- NOTIFICATIONS & AUDIT
-- =============================================================================

CREATE TABLE notification (
    id              BIGINT PRIMARY KEY DEFAULT nextval('bcms_seq'),
    recipient_id    BIGINT NOT NULL REFERENCES utilisateur(id),
    message         VARCHAR(2000),
    type            VARCHAR(50),
    is_read         BOOLEAN NOT NULL DEFAULT false,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE audit_log (
    id              BIGINT PRIMARY KEY DEFAULT nextval('bcms_seq'),
    actor_id        BIGINT,
    actor_role      VARCHAR(50),
    action_type     VARCHAR(100),
    entity_type     VARCHAR(100),
    entity_id       BIGINT,
    details         JSONB,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL
);

-- =============================================================================
-- ADVISOR WORKFLOW — COMMENTS & REMINDERS
-- =============================================================================

CREATE TABLE commentaire (
    id                  BIGINT PRIMARY KEY DEFAULT nextval('bcms_seq'),
    demande_credit_id   BIGINT NOT NULL REFERENCES demande_credit(id),
    charge_clientele_id BIGINT NOT NULL REFERENCES charge_clientele(id),
    text                VARCHAR(4000),
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE rappel (
    id                  BIGINT PRIMARY KEY DEFAULT nextval('bcms_seq'),
    echeance_id         BIGINT NOT NULL REFERENCES echeance(id),
    note                VARCHAR(2000),
    charge_clientele_id BIGINT REFERENCES charge_clientele(id),
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL
);
