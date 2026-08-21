-- ============================================================
-- BankLite schema (DDL: Data Definition Language)
-- CREATE / ALTER / DROP define structure; the statements below
-- create three related tables.
--
-- Relationships:
--   customers 1 --- * accounts 1 --- * transactions
-- ============================================================

-- Parent table: one row per customer.
CREATE TABLE customers (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    first_name  TEXT    NOT NULL,
    last_name   TEXT    NOT NULL,
    email       TEXT    NOT NULL UNIQUE,
    created_at  TEXT    NOT NULL DEFAULT (datetime('now'))
);

-- Child table: each account belongs to exactly one customer.
-- The FOREIGN KEY makes the one-to-many relationship explicit and
-- stops orphan accounts (an account_id pointing at a customer that
-- does not exist) from ever being inserted.
CREATE TABLE accounts (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    account_number TEXT    NOT NULL UNIQUE,
    customer_id    INTEGER NOT NULL,
    account_type   TEXT    NOT NULL CHECK (account_type IN ('CHECKING', 'SAVINGS')),
    balance        REAL    NOT NULL DEFAULT 0,
    interest_rate  REAL,
    created_at     TEXT    NOT NULL DEFAULT (datetime('now')),
    FOREIGN KEY (customer_id) REFERENCES customers (id)
);

-- Ledger table: every deposit, withdrawal, transfer leg, and interest
-- credit is appended here. related_account_id is a nullable foreign key
-- holding the counterparty account for transfers.
CREATE TABLE transactions (
    id                 INTEGER PRIMARY KEY AUTOINCREMENT,
    account_id         INTEGER NOT NULL,
    type               TEXT    NOT NULL CHECK
        (type IN ('DEPOSIT', 'WITHDRAWAL', 'TRANSFER_IN', 'TRANSFER_OUT', 'INTEREST')),
    amount             REAL    NOT NULL,
    balance_after      REAL    NOT NULL,
    description        TEXT,
    related_account_id INTEGER,
    created_at         TEXT    NOT NULL DEFAULT (datetime('now')),
    FOREIGN KEY (account_id)         REFERENCES accounts (id),
    FOREIGN KEY (related_account_id) REFERENCES accounts (id)
);
