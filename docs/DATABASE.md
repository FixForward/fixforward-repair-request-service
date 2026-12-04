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

- `V1__baseline_repair_request_schema.sql` establishes the initial Flyway baseline.
- `V2__create_repair_request_and_fault_details_tables.sql` creates the K4.3 repair request persistence tables.

Do not edit an already-applied migration. Introduce subsequent schema changes as new versioned migrations.

The V4 migration adds the required repair request status column and constrains it to supported lifecycle values.

## 4. K4.3 Repair Request Schema

### repair_requests

| Column | PostgreSQL type | Constraint / purpose |
|---|---|---|
| id | UUID | Primary key |
| customer_id | UUID | Required external Customer reference |
| product_id | UUID | Required external Product reference |
| status | VARCHAR(32) | Required repair request lifecycle status |
| created_at | TIMESTAMP WITHOUT TIME ZONE | Required, immutable creation timestamp |
| updated_at | TIMESTAMP WITHOUT TIME ZONE | Required update timestamp |

Indexes:
- `idx_repair_requests_customer_id`
- `idx_repair_requests_product_id`

Customer and product identifiers are UUID references. They do not create foreign keys to another microservice database.

### fault_details

| Column | PostgreSQL type | Constraint / purpose |
|---|---|---|
| id | UUID | Primary key |
| repair_request_id | UUID | Required unique foreign key to repair_requests |
| fault_description | TEXT | Required and must not be blank |
| error_code | VARCHAR(100) | Optional error code |
| additional_information | TEXT | Optional supporting information |
| created_at | TIMESTAMP WITHOUT TIME ZONE | Required creation timestamp |
| updated_at | TIMESTAMP WITHOUT TIME ZONE | Required update timestamp |

The relationship is one-to-one: a repair request can have at most one associated FaultDetails record.

The database enforces uniqueness on `repair_request_id`. Deleting a repair request cascades to its associated fault details.

Customer and Product records are not deleted or modified by this relationship.

The JPA entities use lifecycle callbacks for creation and update timestamps. Hibernate validates mappings against the Flyway-managed schema.

## 5. Verify the database integration

Docker Desktop must be running because the integration tests use a disposable PostgreSQL 16 container.

From the repository root:

```powershell
docker info
.\mvnw.cmd clean verify
```

The tests verify that:

- Spring Boot starts with PostgreSQL available.
- A JDBC query succeeds against PostgreSQL.
- Flyway successfully applies V1 and V2.
- Hibernate validates both entity mappings against the PostgreSQL schema.
- Both repair request tables exist.
- RepairRequest and FaultDetails records persist successfully.
- Database constraints reject duplicate fault details and blank descriptions.
- Missing customer and product identifiers are rejected.
- Customer and Product identifiers remain external UUID references without cross-service foreign keys.
- Creation and update timestamps are populated and updated through entity lifecycle callbacks.

The Testcontainers database is disposable and independent of the developer's local `repair_request_db`.