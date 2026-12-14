-- Tax rates are data, not constants: the boleta de honorarios retention rises every January
-- (Ley 21.133), and an admin adds new rates without a deploy.
-- valid_to is exclusive; NULL means "until further notice".

CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE tax_rate (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    kind        varchar(30)  NOT NULL CHECK (kind IN ('IVA', 'RETENCION_HONORARIOS')),
    rate        numeric(5, 2) NOT NULL CHECK (rate >= 0 AND rate < 100),
    valid_from  date         NOT NULL,
    valid_to    date,
    legal_basis varchar(200),
    created_at  timestamptz  NOT NULL DEFAULT now(),
    CHECK (valid_to IS NULL OR valid_to > valid_from),
    -- The database itself refuses two rates of the same kind for the same day.
    CONSTRAINT tax_rate_no_overlap EXCLUDE USING gist (
        kind WITH =,
        daterange(valid_from, valid_to, '[)') WITH &&
    )
);

INSERT INTO tax_rate (kind, rate, valid_from, valid_to, legal_basis) VALUES
    ('IVA', 19.00, DATE '2003-10-01', NULL, 'DL 825, art. 14'),
    ('RETENCION_HONORARIOS', 10.00, DATE '2019-01-01', DATE '2020-01-01', 'Ley 21.133'),
    ('RETENCION_HONORARIOS', 10.75, DATE '2020-01-01', DATE '2021-01-01', 'Ley 21.133'),
    ('RETENCION_HONORARIOS', 11.50, DATE '2021-01-01', DATE '2022-01-01', 'Ley 21.133'),
    ('RETENCION_HONORARIOS', 12.25, DATE '2022-01-01', DATE '2023-01-01', 'Ley 21.133'),
    ('RETENCION_HONORARIOS', 13.00, DATE '2023-01-01', DATE '2024-01-01', 'Ley 21.133'),
    ('RETENCION_HONORARIOS', 13.75, DATE '2024-01-01', DATE '2025-01-01', 'Ley 21.133'),
    ('RETENCION_HONORARIOS', 14.50, DATE '2025-01-01', DATE '2026-01-01', 'Ley 21.133'),
    ('RETENCION_HONORARIOS', 15.25, DATE '2026-01-01', DATE '2027-01-01', 'Ley 21.133'),
    ('RETENCION_HONORARIOS', 16.00, DATE '2027-01-01', DATE '2028-01-01', 'Ley 21.133'),
    ('RETENCION_HONORARIOS', 17.00, DATE '2028-01-01', NULL,              'Ley 21.133');
