-- Demo accounts (profile `demo` only). Every password is: demo1234
-- Contractor profiles (RUT, factura vs boleta) are attached in phase 3.
INSERT INTO app_user (email, password_hash, display_name, role) VALUES
    ('admin@demo.cl',            '{bcrypt}$2a$10$6JADMtIlV5Q5BVJwjh/9XOMrCbuCB6/7PSyBRvCgl3BD5kWjKZM0S', 'Carolina Muñoz',  'ADMIN'),
    ('manager@demo.cl',          '{bcrypt}$2a$10$6JADMtIlV5Q5BVJwjh/9XOMrCbuCB6/7PSyBRvCgl3BD5kWjKZM0S', 'Rodrigo Soto',    'MANAGER'),
    ('contractor@demo.cl',       '{bcrypt}$2a$10$6JADMtIlV5Q5BVJwjh/9XOMrCbuCB6/7PSyBRvCgl3BD5kWjKZM0S', 'María González',  'CONTRACTOR'),
    ('contractor.boleta@demo.cl','{bcrypt}$2a$10$6JADMtIlV5Q5BVJwjh/9XOMrCbuCB6/7PSyBRvCgl3BD5kWjKZM0S', 'Felipe Rojas',    'CONTRACTOR');
