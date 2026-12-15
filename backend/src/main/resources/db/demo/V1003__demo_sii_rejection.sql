-- A client the simulated SII always rejects (app.sii.mock.reject-ruts), with approved hours, so
-- the demo can show a rejected document. Profile `demo` only.

INSERT INTO client (rut, razon_social, giro, direccion, comuna) VALUES
    ('11111111-1', 'Comercial Rechazo Demo Ltda.', 'Comercio minorista', 'San Antonio 220', 'Santiago');

INSERT INTO project (client_id, name, manager_id)
SELECT c.id, 'Auditoría de datos', (SELECT id FROM app_user WHERE email = 'manager@demo.cl')
FROM client c WHERE c.rut = '11111111-1';

INSERT INTO project_contractor (project_id, contractor_id)
SELECT p.id, k.id
FROM project p, contractor k JOIN app_user u ON u.id = k.user_id
WHERE p.name = 'Auditoría de datos' AND u.email = 'contractor@demo.cl';

-- 2 h a day, Monday to Wednesday, in María's approved week.
INSERT INTO time_entry (timesheet_id, project_id, work_date, hours)
SELECT t.id, p.id, t.week_start + d, 2.0
FROM timesheet t
JOIN contractor k ON k.id = t.contractor_id
JOIN app_user u ON u.id = k.user_id
JOIN project p ON p.name = 'Auditoría de datos'
CROSS JOIN generate_series(0, 2) AS d
WHERE u.email = 'contractor@demo.cl' AND t.status = 'APPROVED';

INSERT INTO timesheet_review (timesheet_id, project_id, status, decided_by, decided_at)
SELECT t.id, p.id, 'APPROVED', (SELECT id FROM app_user WHERE email = 'manager@demo.cl'), now() - interval '1 day'
FROM timesheet t
JOIN contractor k ON k.id = t.contractor_id
JOIN app_user u ON u.id = k.user_id
JOIN project p ON p.name = 'Auditoría de datos'
WHERE u.email = 'contractor@demo.cl' AND t.status = 'APPROVED';
