# Repair Request Service Database Configuration

## Ownership

The Repair Request Service owns its own PostgreSQL database and Flyway migration history:

| Setting | Local development value |
|---|---|
| Database | `repair_request_db` |
| Database role | `repair_request_user` |
| JDBC URL | `jdbc:postgresql://localhost:5432/repair_request_db` |
| Migration location | `classpath:db/migration` |

A PostgreSQL server may be shared locally, but every FixForward service must use its own database and service-specific credentials. Do not query or modify another service's database directly. Use service APIs or RabbitMQ for cross-service communication.

## 1. Create the database role and database

Connect to the local PostgreSQL server using an administrative account. For example:

```powershell
psql -h localhost -p 5432 -U postgres -d postgres
```

Replace `postgres` with your local PostgreSQL administrator account if it uses a different name.

Run the following SQL once. Replace the password placeholder with a local-only value:

```sql
CREATE ROLE repair_request_user
    WITH LOGIN
    PASSWORD 'replace_with_a_local_password';

CREATE DATABASE repair_request_db
    OWNER repair_request_user;
```

The application role owns only the Repair Request Service database. Do not use this role for another microservice.

## 2. Configure the application

From the Repair Request Service repository root, copy the example file:

```powershell
Copy-Item .env.example .env
```

Edit the local `.env` file and set `DB_PASSWORD` to the same password assigned to `repair_request_user`.

Supported settings:

| Variable | Purpose | Default |
|---|---|---|
| `DB_URL` | PostgreSQL JDBC URL | `jdbc:postgresql://localhost:5432/repair_request_db` |
| `DB_USERNAME` | Service database role | `repair_request_user` |
| `DB_PASSWORD` | Service database password | Required |
| `SERVER_PORT` | Application HTTP port | `8080` |

The application also reads these settings from process environment variables. Environment variables take precedence over values loaded from the optional local `.env` file.

Never commit `.env`, real credentials, or passwords. The committed `.env.example` contains placeholders only.

## 3. Flyway behavior

Flyway is enabled and reads migrations from:

```text
classpath:db/migration
```

Migration validation is enabled. A failed migration or validation prevents a successful application startup.

Hibernate uses `spring.jpa.hibernate.ddl-auto=validate`. Flyway owns schema changes; Hibernate must not create, update, or drop application tables automatically.

K4.2 includes `V1__baseline_repair_request_schema.sql`. It is intentionally a baseline-only migration that does not create business tables. It verifies Flyway discovery and application while keeping the RepairRequest and FaultDetails schema work for K4.3.

## 4. Verify the database integration

Docker Desktop must be running because the integration tests use a disposable PostgreSQL 16 container.

From the repository root:

```powershell
docker info
.\mvnw.cmd clean verify
```

The tests verify that:

- Spring Boot starts with PostgreSQL available.
- A JDBC query succeeds against PostgreSQL.
- Flyway records the version 1 baseline migration as successful.
- No business tables exist yet (the Flyway history table is excluded from this check).

The Testcontainers database is disposable and independent of the developer's local `repair_request_db`.
