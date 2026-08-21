-- ============================================================
-- Seed data (DML: Data Manipulation Language — INSERT)
-- Gives the app a realistic starting state on first run.
-- Note: Dana has no accounts on purpose, so the LEFT JOIN in the
-- customer summary query has something interesting to show.
-- ============================================================

INSERT INTO customers (first_name, last_name, email) VALUES
    ('Alice', 'Johnson',   'alice.johnson@example.com'),
    ('Brian', 'Chen',      'brian.chen@example.com'),
    ('Carla', 'Diaz',      'carla.diaz@example.com'),
    ('Dana',  'Whitfield', 'dana.whitfield@example.com');

INSERT INTO accounts (account_number, customer_id, account_type, balance, interest_rate) VALUES
    ('CHK-10000001', 1, 'CHECKING', 1250.00, NULL),
    ('SAV-10000002', 1, 'SAVINGS',  5000.00, 0.045),
    ('CHK-10000003', 2, 'CHECKING',  320.50, NULL),
    ('SAV-10000004', 3, 'SAVINGS',  8000.00, 0.05);

INSERT INTO transactions (account_id, type, amount, balance_after, description, related_account_id) VALUES
    (1, 'DEPOSIT',    1500.00, 1500.00, 'Opening deposit',   NULL),
    (1, 'WITHDRAWAL',  250.00, 1250.00, 'ATM withdrawal',    NULL),
    (2, 'DEPOSIT',    5000.00, 5000.00, 'Opening deposit',   NULL),
    (3, 'DEPOSIT',     400.00,  400.00, 'Opening deposit',   NULL),
    (3, 'WITHDRAWAL',   79.50,  320.50, 'Debit card purchase', NULL),
    (4, 'DEPOSIT',    8000.00, 8000.00, 'Opening deposit',   NULL);
