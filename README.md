# BankLite

A full-stack banking account management system built from the ground up with **core Java** — no frameworks. The backend is plain Java 17 with the JDK's built-in HTTP server, persistence is **JDBC + SQLite**, and the front end is vanilla **HTML/CSS/JavaScript**.

The goal of this project is to demonstrate solid fundamentals: object-oriented design (all four pillars), exception handling, the collections framework, layered architecture, relational modeling with real SQL (joins, constraints, transactions), and a clean REST API consumed by a hand-written front end.

![BankLite dashboard](docs/screenshot.png)

## Features

- Manage customers and open **checking** or **savings** accounts for them
- **Deposit / withdraw** with per-type business rules:
  - Checking allows a $500 overdraft
  - Savings enforces a $25 minimum balance and earns interest
- **Atomic transfers** between accounts (JDBC transaction with commit/rollback)
- **Monthly interest** applied to every interest-bearing account in one click
- Full **transaction ledger** per account and bank-wide recent activity
- Live dashboard: bank totals, per-customer summaries, in-memory session activity feed
- Meaningful HTTP errors driven by a custom exception hierarchy (400 / 404 / 409)

## Tech Stack

| Layer      | Technology                                          |
|------------|-----------------------------------------------------|
| Language   | Java 17                                             |
| Web        | JDK built-in `com.sun.net.httpserver` (no framework)|
| JSON       | Gson                                                |
| Data       | JDBC, SQLite (single-file embedded database)        |
| Front end  | HTML5, CSS3, vanilla JavaScript (fetch API)         |
| Tests      | JUnit 5 (unit + integration)                        |
| Build      | Maven                                               |

## Architecture

Classic layered design — each layer only talks to the one below it, and the service layer depends on DAO **interfaces**, not JDBC classes:

```
Browser (HTML/CSS/JS, fetch)
        │  JSON over HTTP
ApiServer (web)          routing, JSON, exception -> status code mapping
        │
BankService (service)    business rules, validation, transactions
        │
DAO interfaces (dao)     CustomerDao / AccountDao / TransactionDao
        │
JDBC implementations     PreparedStatements, joins, commit/rollback
        │
SQLite (bank.db)         customers ─< accounts ─< transactions
```

Package layout:

```
com.bankapp
├── App.java                  entry point, wires the layers together
├── model                     Customer, Account (abstract), CheckingAccount,
│                             SavingsAccount, InterestBearing, Transaction,
│                             TransactionType, CustomerSummary
├── exception                 BankException hierarchy + InvalidAmountException
├── dao                       Database + DAO interfaces
│   └── jdbc                  JDBC implementations
├── service                   BankService
└── web                       ApiServer
```

## Database Schema

```
customers (id PK, first_name, last_name, email UNIQUE, created_at)
    │ 1
    │
    │ *  FK customer_id
accounts (id PK, account_number UNIQUE, customer_id FK, account_type,
          balance, interest_rate, created_at)
    │ 1
    │
    │ *  FK account_id (+ nullable FK related_account_id for transfers)
transactions (id PK, account_id FK, type, amount, balance_after,
              description, related_account_id FK, created_at)
```

See [`src/main/resources/schema.sql`](src/main/resources/schema.sql) for the DDL with constraints.

## REST API

| Method | Endpoint                          | Description                                 |
|--------|-----------------------------------|---------------------------------------------|
| GET    | `/api/customers`                  | Customers with account counts (LEFT JOIN)   |
| POST   | `/api/customers`                  | Create a customer                           |
| GET    | `/api/accounts`                   | All accounts with owner names (INNER JOIN)  |
| POST   | `/api/accounts`                   | Open a checking/savings account             |
| GET    | `/api/accounts/{id}/transactions` | One account's ledger history                |
| POST   | `/api/accounts/{id}/deposit`      | Deposit `{ "amount": 100 }`                 |
| POST   | `/api/accounts/{id}/withdraw`     | Withdraw (may return 409)                   |
| POST   | `/api/transfer`                   | Atomic transfer between two accounts        |
| POST   | `/api/interest`                   | Credit monthly interest to savings accounts |
| GET    | `/api/transactions/recent`        | Latest ledger entries (3-table JOIN)        |
| GET    | `/api/stats`                      | Bank-wide totals                            |
| GET    | `/api/activity`                   | In-memory session activity feed             |

Error responses are JSON with the business reason, e.g.

```json
{ "error": "Insufficient funds in account SAV-10000002: requested $4990.00 but only $4975.00 is available." }
```

## Getting Started

Requirements: **JDK 17+** and **Maven**.

```bash
# run the tests
mvn test

# start the app (creates + seeds bank.db on first run)
mvn compile exec:java

# then open http://localhost:8080
```

Or build a runnable jar:

```bash
mvn package
java -jar target/banklite-1.0.0.jar
```

To start over with fresh seed data, stop the app and delete `bank.db`.

## Testing

- `AccountTest` — pure unit tests for the model layer: deposit/withdraw rules, overdraft and minimum-balance policies, interest math, polymorphic dispatch.
- `BankServiceTest` — integration tests running the real service and DAOs against a temporary SQLite database per test: persistence, atomic transfers, failure rollback, duplicate-email rejection, sorting.

## Design Notes

- **Why an abstract `Account` class?** Checking and savings share identity and deposit behavior but differ in withdrawal policy — a textbook case for an abstract base class with an abstract `withdraw` method overridden per subclass.
- **Why is `InterestBearing` an interface?** Earning interest is a *capability*, not an identity. The interest job iterates accounts and checks `instanceof InterestBearing`, so new products can opt in without touching that code.
- **Why checked exceptions for business failures?** `InsufficientFundsException` is a recoverable, expected outcome the caller must plan for; invalid amounts are programming/input errors and stay unchecked.
- **Why PreparedStatement everywhere?** Parameters are sent separately from SQL text, which prevents SQL injection and quoting bugs.
- **Money as `double`?** Kept deliberately simple for this project's scope with values rounded to 2 decimals at every mutation; a production system would use `BigDecimal` or integer cents.
