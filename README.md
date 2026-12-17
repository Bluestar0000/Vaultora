# Vaultora

A banking account and transaction system built as an internship assignment.
Customers can open savings and current accounts, deposit, withdraw and transfer money, and view statements. Admins can freeze, unfreeze and close accounts and run the monthly interest posting.

**Live application:** https://vaultora-nikhila.duckdns.org
Demo logins are in the submission message.

## Tech stack

- Backend: Java 21, Spring Boot, Spring Security (JWT), JPA
- Frontend: Angular
- Database: PostgreSQL 16
- Deployment: Docker Compose, Caddy (automatic HTTPS), nginx, AWS EC2

## What it does

- Customer registration and login, with CUSTOMER and ADMIN roles
- Savings and current accounts
- Deposit, withdraw and transfer, with no overdraft
- Statement with date filter, paging and a running balance
- Monthly interest job (01:00 on the 1st, IST) and a manual run from the admin page
- Admin freeze, unfreeze and close
- Idempotency-Key support, so a repeated payment request does not move money twice

## How money is kept correct

- Amounts use `BigDecimal` in Java and `NUMERIC(19,2)` in PostgreSQL.
- Every money movement is a row in the `transactions` ledger.
- The account row is locked while it is changed (`SELECT ... FOR UPDATE`). Transfers lock the lower account id first, to avoid deadlocks.
- A CHECK constraint in the database also rejects a negative balance.
- Interest is posted once per account per month, enforced by a primary key on `interest_postings`.

## Project layout

```
backend/                  Spring Boot application and tests
frontend/vaultora-web/    Angular application and nginx config
database/                 schema.sql, reports.sql, reconciliation.sql
docker-compose.yml        db, backend, frontend, caddy
Caddyfile                 HTTPS reverse proxy
.env.example              environment variables (empty values)
```

## Run it locally

1. Install Docker.
2. Copy `.env.example` to `.env` and fill in `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `ADMIN_EMAIL` and `ADMIN_PASSWORD`. Leave `DOMAIN` empty for local use.
3. Run `docker compose up -d --build`.
4. Open http://localhost:8088 and sign in with the admin email and password from `.env`, or register as a customer.

The database schema is loaded automatically from `database/schema.sql` the first time the database container starts.

## Tests

There are 28 automated tests: unit tests, concurrency tests and integration tests.
The integration tests need a PostgreSQL database running on localhost port 5433 (database `vaultora`, user `bank`). Start it first, then run the tests from IntelliJ or your build tool.

## SQL queries

`database/reports.sql` has the running-balance statement, the monthly interest report and the top accounts by transaction count, plus a few more reports.
`database/reconciliation.sql` checks that every account balance equals the sum of its ledger rows.
