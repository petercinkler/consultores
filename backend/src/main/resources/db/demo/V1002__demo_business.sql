-- Demo clients, contractors, projects and timesheets (profile `demo` only).
-- Companies and RUTs are fictional; every RUT has a valid check digit.

INSERT INTO client (rut, razon_social, giro, direccion, comuna) VALUES
    ('76543210-3', 'Banco Demo S.A.',   'Banca',                       'Av. Apoquindo 3000', 'Las Condes'),
    ('77123456-9', 'Fintech Demo SpA',  'Servicios de pago',           'Av. Providencia 1200', 'Providencia'),
    ('78901234-2', 'Seguros Demo S.A.', 'Seguros generales',           'Huérfanos 800', 'Santiago');

INSERT INTO contractor (user_id, rut, document_type, rate_currency, hourly_rate)
SELECT id, '15876543-8', 'FACTURA', 'CLP', 35000 FROM app_user WHERE email = 'contractor@demo.cl';
INSERT INTO contractor (user_id, rut, document_type, rate_currency, hourly_rate)
SELECT id, '17654321-3', 'BOLETA_HONORARIOS', 'UF', 0.9 FROM app_user WHERE email = 'contractor.boleta@demo.cl';

INSERT INTO project (client_id, name, manager_id)
SELECT c.id, p.name, (SELECT id FROM app_user WHERE email = 'manager@demo.cl')
FROM (VALUES ('76543210-3', 'Migración core bancario'),
             ('77123456-9', 'API de pagos'),
             ('78901234-2', 'Portal de siniestros')) AS p (rut, name)
JOIN client c ON c.rut = p.rut;

INSERT INTO project_contractor (project_id, contractor_id)
SELECT p.id, k.id
FROM (VALUES ('Migración core bancario', 'contractor@demo.cl'),
             ('API de pagos',            'contractor@demo.cl'),
             ('API de pagos',            'contractor.boleta@demo.cl'),
             ('Portal de siniestros',    'contractor.boleta@demo.cl')) AS a (project, email)
JOIN project p ON p.name = a.project
JOIN app_user u ON u.email = a.email
JOIN contractor k ON k.user_id = u.id;

-- Weeks relative to the first start: three weeks ago approved, last week submitted.
-- The current week is left empty for the visitor to fill in.
CREATE TEMPORARY TABLE demo_week AS
SELECT (date_trunc('week', current_date)::date - 21) AS approved_week,
       (date_trunc('week', current_date)::date - 7)  AS submitted_week;

INSERT INTO timesheet (contractor_id, week_start, status, submitted_at)
SELECT k.id, w.week, w.status, now() - interval '2 days'
FROM contractor k
CROSS JOIN LATERAL (SELECT approved_week AS week, 'APPROVED' AS status FROM demo_week
                    UNION ALL
                    SELECT submitted_week, 'SUBMITTED' FROM demo_week) AS w;

-- Mon–Fri hours. María: 6 h core + 2 h API. Felipe: 4 h API + 4 h siniestros.
INSERT INTO time_entry (timesheet_id, project_id, work_date, hours)
SELECT t.id, p.id, t.week_start + d, h.hours
FROM timesheet t
JOIN contractor k ON k.id = t.contractor_id
JOIN app_user u ON u.id = k.user_id
JOIN (VALUES ('contractor@demo.cl',        'Migración core bancario', 6.0),
             ('contractor@demo.cl',        'API de pagos',            2.0),
             ('contractor.boleta@demo.cl', 'API de pagos',            4.0),
             ('contractor.boleta@demo.cl', 'Portal de siniestros',    4.0)) AS h (email, project, hours)
  ON h.email = u.email
JOIN project p ON p.name = h.project
CROSS JOIN generate_series(0, 4) AS d;

INSERT INTO timesheet_review (timesheet_id, project_id, status, decided_by, decided_at)
SELECT DISTINCT t.id, e.project_id,
       CASE t.status WHEN 'APPROVED' THEN 'APPROVED' ELSE 'PENDING' END,
       CASE t.status WHEN 'APPROVED' THEN (SELECT id FROM app_user WHERE email = 'manager@demo.cl') END,
       CASE t.status WHEN 'APPROVED' THEN now() - interval '1 day' END
FROM timesheet t
JOIN time_entry e ON e.timesheet_id = t.id;

DROP TABLE demo_week;
