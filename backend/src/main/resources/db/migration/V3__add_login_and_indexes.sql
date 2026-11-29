-- V3: The only NEW changes on top of the original schema/data.
--   1. Login columns (password_hash, role) for Spring Security.
--   2. Demo passwords for the seeded customers + one ADMIN user.
--   3. Indexes on columns we search/filter often.

-- 1. Login columns ---------------------------------------------------------
ALTER TABLE customers ADD COLUMN IF NOT EXISTS password_hash VARCHAR(100);
ALTER TABLE customers ADD COLUMN IF NOT EXISTS role VARCHAR(20) NOT NULL DEFAULT 'CUSTOMER';

ALTER TABLE customers ADD CONSTRAINT chk_customer_role
    CHECK (role IN ('CUSTOMER', 'ADMIN'));

-- 2. Demo passwords ----------------------------------------------------------
-- pgcrypto's crypt(..., gen_salt('bf')) creates a BCrypt hash ($2a$...),
-- the same format Spring Security's BCryptPasswordEncoder checks.
-- Rule: password = first name in lowercase + 1001.
CREATE EXTENSION IF NOT EXISTS pgcrypto;

UPDATE customers SET password_hash = crypt('rahul1001', gen_salt('bf', 10)) WHERE email = 'rahul@gmail.com';
UPDATE customers SET password_hash = crypt('priya1001', gen_salt('bf', 10)) WHERE email = 'priya@gmail.com';
UPDATE customers SET password_hash = crypt('amit1001',  gen_salt('bf', 10)) WHERE email = 'amit@gmail.com';
UPDATE customers SET password_hash = crypt('neha1001',  gen_salt('bf', 10)) WHERE email = 'neha@gmail.com';
UPDATE customers SET password_hash = crypt('vikas1001', gen_salt('bf', 10)) WHERE email = 'vikas@gmail.com';

-- Admin user (can search and pay for ANY policy). Stored in the same table to keep things simple.
INSERT INTO customers (customer_name, date_of_birth, email, phone_number, address, password_hash, role)
VALUES ('HealthDekho Admin', '1990-01-01', 'admin@healthdekho.com', '9999999999', 'Head Office',
        crypt('admin1001', gen_salt('bf', 10)), 'ADMIN')
ON CONFLICT (email) DO NOTHING;

-- Every user must now have a password.
ALTER TABLE customers ALTER COLUMN password_hash SET NOT NULL;

-- 3. Indexes for frequently searched / joined columns ---------------------
CREATE INDEX IF NOT EXISTS idx_products_active          ON insurance_products (active);
CREATE INDEX IF NOT EXISTS idx_policies_customer        ON customer_policies (customer_id);
CREATE INDEX IF NOT EXISTS idx_policies_status          ON customer_policies (policy_status);
CREATE INDEX IF NOT EXISTS idx_installments_policy      ON premium_installments (policy_id);
CREATE INDEX IF NOT EXISTS idx_payments_installment     ON premium_payments (installment_id);
CREATE INDEX IF NOT EXISTS idx_payments_date            ON premium_payments (payment_date);
CREATE INDEX IF NOT EXISTS idx_recommendations_customer ON policy_recommendations (customer_id);
