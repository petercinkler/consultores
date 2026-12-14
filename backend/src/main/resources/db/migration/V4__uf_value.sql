-- Daily UF values (CLP per UF), cached from CMF or mindicador.cl. DEMO rows are synthetic
-- values seeded by the demo profile; real values replace them when a provider is reachable.
CREATE TABLE uf_value (
    date       date          PRIMARY KEY,
    value      numeric(10, 2) NOT NULL CHECK (value > 0),
    source     varchar(20)   NOT NULL CHECK (source IN ('CMF', 'MINDICADOR', 'DEMO')),
    fetched_at timestamptz   NOT NULL DEFAULT now()
);
