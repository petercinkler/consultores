-- SYNTHETIC UF values for offline demos (2026–2027): a smooth 3.4 % yearly rise from an
-- approximate starting value. They are NOT official figures and are marked source = 'DEMO';
-- the API prefers a real value from CMF or mindicador.cl whenever one is reachable.
INSERT INTO uf_value (date, value, source)
SELECT d::date,
       round(39727.85 * power(1.034, (d::date - DATE '2026-01-01') / 365.0), 2),
       'DEMO'
FROM generate_series(DATE '2026-01-01', DATE '2027-12-31', INTERVAL '1 day') AS d;
