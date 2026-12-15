-- Invoices from the firm to a client, covering approved hours of one or more contractors.
-- Amounts are snapshots: the UF value, the tax percent and every total are stored as issued, so a
-- reissued PDF never changes when rates or UF values do.

CREATE SEQUENCE invoice_number_seq START WITH 1001;

CREATE TABLE invoice (
    id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    number          bigint        NOT NULL UNIQUE DEFAULT nextval('invoice_number_seq'),
    client_id       bigint        NOT NULL REFERENCES client (id),
    period_from     date          NOT NULL,
    period_to       date          NOT NULL,
    document_type   varchar(20)   NOT NULL CHECK (document_type IN ('FACTURA', 'BOLETA_HONORARIOS')),
    currency        varchar(3)    NOT NULL CHECK (currency IN ('CLP', 'UF')),
    issue_date      date          NOT NULL,
    uf_date         date,
    uf_value        numeric(10, 2) CHECK (uf_value > 0),
    tax_percent     numeric(5, 2) NOT NULL CHECK (tax_percent >= 0 AND tax_percent < 100),
    -- In the invoice currency: CLP (scale 0) or UF (scale 4).
    subtotal        numeric(16, 4) NOT NULL CHECK (subtotal >= 0),
    -- Neto (factura) or bruto (boleta), in CLP.
    subtotal_clp    bigint        NOT NULL CHECK (subtotal_clp >= 0),
    iva             bigint        NOT NULL CHECK (iva >= 0),
    retencion       bigint        NOT NULL CHECK (retencion >= 0),
    total           bigint        NOT NULL CHECK (total >= 0),
    -- What the client pays the issuer: the total (factura) or the líquido (boleta).
    payable         bigint        NOT NULL CHECK (payable >= 0),
    status          varchar(10)   NOT NULL CHECK (status IN ('ISSUED', 'PAID', 'VOID')),
    issued_by       bigint        NOT NULL REFERENCES app_user (id),
    issued_at       timestamptz   NOT NULL,
    paid_on         date,
    voided_at       timestamptz,
    void_reason     varchar(300),
    -- Simulated SII submission (MockSiiDteGateway): no real DTE is ever sent.
    sii_status      varchar(10)   NOT NULL CHECK (sii_status IN ('ENVIADO', 'ACEPTADO', 'RECHAZADO')),
    sii_track_id    varchar(40)   NOT NULL,
    sii_folio       bigint        NOT NULL,
    sii_sent_at     timestamptz   NOT NULL,
    sii_answered_at timestamptz,
    sii_message     varchar(300),
    version         bigint        NOT NULL DEFAULT 0,
    created_at      timestamptz   NOT NULL DEFAULT now(),
    updated_at      timestamptz   NOT NULL DEFAULT now(),
    CHECK (period_from <= period_to),
    CHECK ((currency = 'UF') = (uf_value IS NOT NULL AND uf_date IS NOT NULL)),
    CHECK (document_type = 'FACTURA' OR iva = 0),
    CHECK (document_type = 'BOLETA_HONORARIOS' OR retencion = 0),
    CHECK ((status = 'PAID') = (paid_on IS NOT NULL)),
    CHECK ((status = 'VOID') = (voided_at IS NOT NULL AND void_reason IS NOT NULL)),
    CHECK (status <> 'PAID' OR sii_status = 'ACEPTADO')
);

CREATE INDEX invoice_client_idx ON invoice (client_id, period_from);
CREATE INDEX invoice_sii_pending_idx ON invoice (sii_sent_at) WHERE sii_status = 'ENVIADO';

-- One line per (project, contractor). Hours and rate may be edited down from what was logged.
CREATE TABLE invoice_line (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    invoice_id    bigint        NOT NULL REFERENCES invoice (id) ON DELETE CASCADE,
    position      int           NOT NULL CHECK (position >= 0),
    project_id    bigint        NOT NULL REFERENCES project (id),
    contractor_id bigint        NOT NULL REFERENCES contractor (id),
    description   varchar(300)  NOT NULL,
    hours         numeric(8, 2) NOT NULL CHECK (hours > 0 AND hours * 4 = trunc(hours * 4)),
    rate          numeric(12, 4) NOT NULL CHECK (rate >= 0),
    amount        numeric(16, 4) NOT NULL CHECK (amount >= 0),
    amount_clp    bigint        NOT NULL CHECK (amount_clp >= 0),
    UNIQUE (invoice_id, position),
    UNIQUE (invoice_id, project_id, contractor_id)
);

CREATE INDEX invoice_line_project_idx ON invoice_line (project_id);
CREATE INDEX invoice_line_contractor_idx ON invoice_line (contractor_id);

-- The time entries a line bills. An entry is billed at most once: two invoices issued at the same
-- moment for the same hours cannot both succeed. Voiding an invoice deletes its rows here, which
-- makes the hours billable again; the line itself keeps the billed hours as a record.
CREATE TABLE invoice_line_entry (
    invoice_line_id bigint NOT NULL REFERENCES invoice_line (id) ON DELETE CASCADE,
    time_entry_id   bigint NOT NULL UNIQUE REFERENCES time_entry (id),
    PRIMARY KEY (invoice_line_id, time_entry_id)
);
