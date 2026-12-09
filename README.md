# Splitwise API

Expense sharing and debt settlement REST API. Java 21, Spring Boot 3.5, PostgreSQL + Flyway, JPA, Spring Security + JWT.

## Run it

Prerequisites: JDK 21, Maven 3.9+, Docker Desktop (running).

```powershell
docker compose up -d          # Postgres on :5432, Redis on :6379
mvn spring-boot:run           # Flyway migrates the schema on startup
mvn test                      # unit tests + Testcontainers integration test (needs Docker)
```

Try it (PowerShell):

```powershell
$r = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/auth/register -ContentType application/json `
  -Body '{"email":"a@example.com","displayName":"Alice","password":"password123"}'
$h = @{ Authorization = "Bearer $($r.accessToken)" }
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/groups -Headers $h -ContentType application/json `
  -Body '{"name":"Trip","currency":"USD"}'
```

## API (so far)

| Method | Path | Notes |
|---|---|---|
| POST | `/api/auth/register`, `/api/auth/login` | returns a JWT |
| POST/GET | `/api/groups` | create / list my groups |
| GET | `/api/groups/{id}` | members included; 404 if you are not a member |
| POST | `/api/groups/{id}/members` | owner only, by email |
| DELETE | `/api/groups/{id}/members/{userId}` | owner removes anyone; anyone removes self |
| POST/GET | `/api/groups/{id}/expenses` | EQUAL / EXACT / PERCENT; paged list |
| GET/DELETE | `/api/groups/{id}/expenses/{expenseId}` | delete is a soft delete |

## Roadmap

- [x] M1 Schema (Flyway V1-V4, including settlements and the append-only ledger)
- [x] M2 Auth + groups
- [x] M3 Expense splitting (exact-cent allocator)
- [ ] M4 Ledger writes, balances, settlements with idempotency keys
- [ ] M5 Debt simplification engine
- [ ] M6 Redis cache for group balances
- [ ] M7 Async notifications via Spring events (outbox pattern discussion)

## Reading order (to understand it)

1. `db/migration/V1..V4` : the data model and every constraint, with comments on *why*.
2. `common/Money`, `expense/MoneyAllocator` : the heart of the "no lost cents" guarantee.
3. `expense/SplitCalculator` : pure business logic; read its test next.
4. `auth/*` : request flows through `JwtAuthFilter` -> `SecurityConfig` -> controller.
5. `group/GroupService` : authorization rules, soft membership, the `FOR UPDATE` lock.
6. `expense/ExpenseService` : how a request becomes validated, exactly-split data in one transaction.
7. `ExpenseFlowTest` : the whole thing running against a real Postgres.

## Design decisions worth knowing

- **Money**: `NUMERIC(19,2)` in the DB, `BigDecimal` in Java, integer cents inside the allocator. Input with more than 2 decimals is rejected, never silently rounded.
- **Largest-remainder allocation** guarantees `sum(splits) == expense.amount` exactly. Property-tested over thousands of random inputs.
- **Hibernate never touches the schema** (`ddl-auto: validate`); Flyway migrations are the single source of truth and are never edited after being applied.
- **Aggregates reference each other by id** (not `@ManyToOne` everywhere), so there is no accidental lazy loading.
- **404 instead of 403** for groups you do not belong to, so ids cannot be probed.
- **Soft deletes** for expenses and group membership, because financial history must survive.
- **Constraints in the DB are the last line of defence**: `CHECK`, `UNIQUE`, FKs, and a trigger that makes `ledger_entries` append-only.
