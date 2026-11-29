-- V1__init_schema.sql
-- Baseline schema for Claims Management Platform (architecture.md §5, ADR-0003, code-standards.md §2.8)

CREATE SEQUENCE claim_reference_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE users (
    id            BIGINT GENERATED ALWAYS AS IDENTITY,
    name          VARCHAR(100) NOT NULL,
    email         VARCHAR(254) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT pk_users       PRIMARY KEY (id),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_role  CHECK (role IN ('CLAIMANT', 'OFFICER', 'MANAGER'))
);

CREATE TABLE claims (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY,
    claim_reference      VARCHAR(32)    NOT NULL,
    claimant_id          BIGINT         NOT NULL,
    claim_type           VARCHAR(20)    NOT NULL,
    market               VARCHAR(20)    NOT NULL,
    currency             CHAR(3)        NOT NULL,
    status               VARCHAR(30)    NOT NULL,
    incident_date        DATE           NOT NULL,
    incident_description TEXT           NOT NULL,
    estimated_loss       NUMERIC(14, 2) NOT NULL,
    settlement_amount    NUMERIC(14, 2),
    current_officer_id   BIGINT,
    withdrawal_reason    TEXT,
    withdrawn_at         TIMESTAMPTZ,
    settled_at           TIMESTAMPTZ,
    settled_by           BIGINT,
    version              BIGINT         NOT NULL DEFAULT 0,
    created_at           TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ    NOT NULL DEFAULT now(),

    CONSTRAINT pk_claims                       PRIMARY KEY (id),
    CONSTRAINT uq_claims_claim_reference       UNIQUE (claim_reference),
    CONSTRAINT fk_claims_claimant_id           FOREIGN KEY (claimant_id) REFERENCES users (id),
    CONSTRAINT fk_claims_current_officer_id    FOREIGN KEY (current_officer_id) REFERENCES users (id),
    CONSTRAINT fk_claims_settled_by            FOREIGN KEY (settled_by) REFERENCES users (id),
    CONSTRAINT ck_claims_claim_type            CHECK (claim_type IN ('MOTOR', 'PROPERTY')),
    CONSTRAINT ck_claims_status                CHECK (status IN (
        'PENDING_ASSIGNMENT',
        'UNDER_REVIEW',
        'INFORMATION_REQUESTED',
        'APPROVED',
        'REJECTED',
        'SETTLED',
        'WITHDRAWN'
    )),
    CONSTRAINT ck_claims_estimated_loss        CHECK (estimated_loss >= 0),
    CONSTRAINT ck_claims_settlement_amount     CHECK (settlement_amount IS NULL OR settlement_amount > 0),
    CONSTRAINT ck_claims_pending_no_officer    CHECK (status <> 'PENDING_ASSIGNMENT' OR current_officer_id IS NULL),
    CONSTRAINT ck_claims_active_has_officer    CHECK (
        status NOT IN ('UNDER_REVIEW', 'INFORMATION_REQUESTED', 'APPROVED')
        OR current_officer_id IS NOT NULL
    )
);

CREATE INDEX idx_claims_status                    ON claims (status);
CREATE INDEX idx_claims_claimant_id_created_at    ON claims (claimant_id, created_at DESC);
CREATE INDEX idx_claims_current_officer_id_status ON claims (current_officer_id, status);

CREATE TABLE claim_assignments (
    id                BIGINT GENERATED ALWAYS AS IDENTITY,
    claim_id          BIGINT      NOT NULL,
    officer_id        BIGINT      NOT NULL,
    assigned_by       BIGINT      NOT NULL,
    assigned_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    released_at       TIMESTAMPTZ,
    release_reason    TEXT,
    assignment_status VARCHAR(20) NOT NULL,

    CONSTRAINT pk_claim_assignments             PRIMARY KEY (id),
    CONSTRAINT fk_claim_assignments_claim_id    FOREIGN KEY (claim_id) REFERENCES claims (id),
    CONSTRAINT fk_claim_assignments_officer_id  FOREIGN KEY (officer_id) REFERENCES users (id),
    CONSTRAINT fk_claim_assignments_assigned_by FOREIGN KEY (assigned_by) REFERENCES users (id),
    CONSTRAINT ck_claim_assignments_status      CHECK (assignment_status IN ('ACTIVE', 'RELEASED', 'REASSIGNED', 'COMPLETED'))
);

CREATE UNIQUE INDEX uq_claim_assignments_claim_id_active
    ON claim_assignments (claim_id)
    WHERE assignment_status = 'ACTIVE';

CREATE INDEX idx_claim_assignments_officer_id_assignment_status
    ON claim_assignments (officer_id, assignment_status);

CREATE INDEX idx_claim_assignments_claim_id_assigned_at
    ON claim_assignments (claim_id, assigned_at DESC);

CREATE TABLE claim_information_requests (
    id               BIGINT GENERATED ALWAYS AS IDENTITY,
    claim_id         BIGINT      NOT NULL,
    requested_by     BIGINT      NOT NULL,
    request_message  TEXT        NOT NULL,
    requested_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    response_message TEXT,
    responded_by     BIGINT,
    responded_at     TIMESTAMPTZ,
    status           VARCHAR(20) NOT NULL,

    CONSTRAINT pk_claim_information_requests              PRIMARY KEY (id),
    CONSTRAINT fk_claim_information_requests_claim_id     FOREIGN KEY (claim_id) REFERENCES claims (id),
    CONSTRAINT fk_claim_information_requests_requested_by FOREIGN KEY (requested_by) REFERENCES users (id),
    CONSTRAINT fk_claim_information_requests_responded_by FOREIGN KEY (responded_by) REFERENCES users (id),
    CONSTRAINT ck_claim_information_requests_status       CHECK (status IN ('OPEN', 'RESPONDED', 'CLOSED'))
);

CREATE UNIQUE INDEX uq_claim_information_requests_claim_id_open
    ON claim_information_requests (claim_id)
    WHERE status = 'OPEN';

CREATE INDEX idx_claim_information_requests_claim_id_requested_at
    ON claim_information_requests (claim_id, requested_at);

CREATE TABLE claim_documents (
    id                     BIGINT GENERATED ALWAYS AS IDENTITY,
    claim_id               BIGINT       NOT NULL,
    uploaded_by            BIGINT       NOT NULL,
    information_request_id BIGINT,
    file_name              VARCHAR(255) NOT NULL,
    file_type              VARCHAR(100) NOT NULL,
    size_bytes             BIGINT       NOT NULL,
    storage_path           VARCHAR(500) NOT NULL,
    uploaded_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT pk_claim_documents                        PRIMARY KEY (id),
    CONSTRAINT fk_claim_documents_claim_id               FOREIGN KEY (claim_id) REFERENCES claims (id),
    CONSTRAINT fk_claim_documents_uploaded_by            FOREIGN KEY (uploaded_by) REFERENCES users (id),
    CONSTRAINT fk_claim_documents_information_request_id FOREIGN KEY (information_request_id) REFERENCES claim_information_requests (id),
    CONSTRAINT ck_claim_documents_size_bytes             CHECK (size_bytes >= 0)
);

CREATE INDEX idx_claim_documents_claim_id
    ON claim_documents (claim_id);

CREATE INDEX idx_claim_documents_information_request_id
    ON claim_documents (information_request_id)
    WHERE information_request_id IS NOT NULL;

CREATE TABLE claim_decisions (
    id                BIGINT GENERATED ALWAYS AS IDENTITY,
    claim_id          BIGINT         NOT NULL,
    decision          VARCHAR(20)    NOT NULL,
    decision_reason   TEXT,
    settlement_amount NUMERIC(14, 2),
    decided_by        BIGINT         NOT NULL,
    decided_by_role   VARCHAR(20)    NOT NULL,
    decided_at        TIMESTAMPTZ    NOT NULL DEFAULT now(),

    CONSTRAINT pk_claim_decisions                 PRIMARY KEY (id),
    CONSTRAINT fk_claim_decisions_claim_id        FOREIGN KEY (claim_id) REFERENCES claims (id),
    CONSTRAINT fk_claim_decisions_decided_by      FOREIGN KEY (decided_by) REFERENCES users (id),
    CONSTRAINT ck_claim_decisions_decision        CHECK (decision IN ('APPROVED', 'REJECTED')),
    CONSTRAINT ck_claim_decisions_decided_by_role CHECK (decided_by_role IN ('OFFICER', 'MANAGER')),
    CONSTRAINT ck_claim_decisions_settlement_amt  CHECK (settlement_amount IS NULL OR settlement_amount > 0),
    CONSTRAINT ck_claim_decisions_approved_amount CHECK (
        decision <> 'APPROVED' OR (settlement_amount IS NOT NULL AND settlement_amount > 0)
    )
);

CREATE INDEX idx_claim_decisions_claim_id
    ON claim_decisions (claim_id);

CREATE TABLE audit_log (
    id          BIGINT GENERATED ALWAYS AS IDENTITY,
    entity_type VARCHAR(30) NOT NULL,
    entity_id   BIGINT      NOT NULL,
    action      VARCHAR(50) NOT NULL,
    actor_id    BIGINT,
    actor_role  VARCHAR(20),
    details     JSONB       NOT NULL DEFAULT '{}'::jsonb,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT pk_audit_log             PRIMARY KEY (id),
    CONSTRAINT fk_audit_log_actor_id    FOREIGN KEY (actor_id) REFERENCES users (id),
    CONSTRAINT ck_audit_log_entity_type CHECK (entity_type IN ('CLAIM', 'USER')),
    CONSTRAINT ck_audit_log_actor_role  CHECK (
        actor_role IS NULL OR actor_role IN ('CLAIMANT', 'OFFICER', 'MANAGER', 'SYSTEM')
    )
);

CREATE INDEX idx_audit_log_entity_type_entity_id_created_at
    ON audit_log (entity_type, entity_id, created_at);
