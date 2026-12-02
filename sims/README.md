# Simple Inventory Management System

A Spring Boot inventory service for a small store. It exposes the same domain
service through a secured REST API and an interactive Spring Shell CLI, backed
by H2 or PostgreSQL, with Flyway migrations and an append-only stock ledger.

## Requirements

- Java 17 or newer
- No system Maven required; the Maven wrapper is included
- Docker optional, for the PostgreSQL Testcontainers test and the Compose stack

## Build and test

```bash
./mvnw clean verify
```

`verify` runs the full test suite and generates a JaCoCo report at
`target/site/jacoco/index.html`. The PostgreSQL test uses Testcontainers and is
skipped automatically when Docker is unavailable.

## Run the REST API

```bash
./mvnw spring-boot:run
# or
java -jar target/inventory-management-system-1.1.1.jar
```

The API listens on port 8080.

### Security

The REST API uses HTTP Basic authentication with two roles. Development
credentials are:

| Username | Password | Role | Permissions |
| --- | --- | --- | --- |
| `admin` | `admin` | `ADMIN` | read and write |
| `user` | `user` | `USER` | read-only |

Override them with `INVENTORY_ADMIN_USERNAME`, `INVENTORY_ADMIN_PASSWORD`,
`INVENTORY_USER_USERNAME`, and `INVENTORY_USER_PASSWORD`. Change the defaults in
any shared or production deployment.

The Spring Shell CLI calls the service layer directly and is a local,
single-user front end; it is not behind the HTTP security boundary.

### REST examples

```bash
# Create (ADMIN)
curl -i -u admin:admin -X POST http://localhost:8080/api/products \
  -H 'Content-Type: application/json' \
  -d '{"name":"Widget","description":"A basic widget","price":9.99,"quantity":10}'

# List (paged, USER or ADMIN)
curl -u user:user 'http://localhost:8080/api/products?page=0&size=10&sort=name,asc'

# Get one, with an ETag
curl -i -u user:user http://localhost:8080/api/products/1

# Partial update, guarded by If-Match (ADMIN)
curl -i -u admin:admin -X PATCH http://localhost:8080/api/products/1 \
  -H 'Content-Type: application/json' \
  -H 'If-Match: "0"' \
  -d '{"quantity":42}'

# Search (paged; literal %, _ and ! are escaped)
curl -u user:user 'http://localhost:8080/api/products/search?name=wid'

# Stock adjustment: positive adds, negative removes (ADMIN)
curl -i -u admin:admin -X POST http://localhost:8080/api/products/1/stock \
  -H 'Content-Type: application/json' \
  -d '{"delta":5,"type":"RECEIPT","reason":"delivery","idempotencyKey":"receipt-1"}'

# Stock history (paged, newest first; USER or ADMIN)
curl -u user:user 'http://localhost:8080/api/products/1/movements'

# Archive/retire and restore (ADMIN)
curl -i -u admin:admin -X POST http://localhost:8080/api/products/1/archive
curl -i -u admin:admin -X POST http://localhost:8080/api/products/1/unarchive

# Delete (ADMIN; 409 if the product has stock history)
curl -i -u admin:admin -X DELETE http://localhost:8080/api/products/1
```

### Endpoints

| Method | Path | Role | Notes |
| --- | --- | --- | --- |
| `POST` | `/api/products` | ADMIN | create |
| `GET` | `/api/products` | USER/ADMIN | paged list; archived excluded |
| `GET` | `/api/products/{id}` | USER/ADMIN | returns `ETag` |
| `PATCH` | `/api/products/{id}` | ADMIN | partial update; optional `If-Match` |
| `DELETE` | `/api/products/{id}` | ADMIN | 409 if movements exist |
| `GET` | `/api/products/search` | USER/ADMIN | paged substring search |
| `POST` | `/api/products/{id}/archive` | ADMIN | retire |
| `POST` | `/api/products/{id}/unarchive` | ADMIN | restore |
| `POST` | `/api/products/{id}/stock` | ADMIN | adjustment + ledger entry |
| `GET` | `/api/products/{id}/movements` | USER/ADMIN | paged history |

Pagination defaults to size 50, sorted by name ascending; the maximum page size
is 200.

### Concurrency and ETags

`GET /api/products/{id}` and successful `PATCH` responses return an `ETag` of the
form `"<version>"`. Send it back as `If-Match` on `PATCH`; a stale version
returns 412 and an invalid header returns 400. The database also uses a
`@Version` column, so concurrent writes cannot silently overwrite each other.

### Stock ledger

Adjustments accept:

```json
{"delta": 5, "type": "RECEIPT", "reason": "delivery", "idempotencyKey": "receipt-1"}
```

- `delta` is required and non-zero; a negative delta removes stock.
- `type` is one of `RECEIPT`, `SALE`, `ADJUSTMENT`, `RETURN`; defaults to
  `ADJUSTMENT`.
- `reason` is optional free text (max 200 characters).
- `idempotencyKey` is optional (max 100 characters). Retrying the same key for
  the same product returns the current product without applying the delta twice.
  Reusing a key for another product returns 409.
- The actor is the authenticated principal; CLI adjustments use `cli`.
- Archived products cannot be adjusted.

### Errors

RFC 7807 `application/problem+json` is used consistently:

| Situation | Status |
| --- | --- |
| Validation failure, malformed JSON, bad `If-Match`, invalid sort | 400 |
| Missing or bad credentials | 401 |
| Authenticated but insufficient role | 403 |
| Unknown product | 404 |
| Duplicate name, idempotency-key conflict, delete with history | 409 |
| Stale `If-Match` version | 412 |
| Unsupported media type | 415 |

### OpenAPI

- Schema: `http://localhost:8080/v3/api-docs`
- Swagger UI: `http://localhost:8080/swagger-ui/index.html`

Both are publicly readable; the schema declares the `basicAuth` scheme.

## Run the CLI

The default profile runs the web API. Start the interactive shell with the
`shell` profile, which disables the web server:

```bash
java -jar target/inventory-management-system-1.1.1.jar --spring.profiles.active=shell
```

Example:

```text
inventory> add --name Widget --description "A basic widget" --price 9.99 --quantity 10
Added product Widget (id=1)
inventory> adjust-stock --name Widget --delta 5 --type RECEIPT --reason delivery --idempotency-key receipt-1
Adjusted Widget by 5; quantity is now 15.
inventory> stock-history --name Widget --limit 10
...
inventory> archive --name Widget
Archived product Widget.
inventory> list
The inventory is empty.
inventory> unarchive --name Widget
Unarchived product Widget.
inventory> quit
```

`update` only applies supplied options; `--description ""` clears the
description. `update-quantity` accepts 0. `remove` is rejected for a product
with stock history; archive it instead. The shell writes no history file.

## Databases and migrations

Flyway owns the schema:

- `V1__baseline.sql` — products and stock movements
- `V2__product_timestamps_and_constraints.sql` — timestamps and CHECK constraints
- `V3__product_archive.sql` — archive flag and index
- `V4__stock_movement_metadata.sql` — type, actor, idempotency key, and constraints

The default profile uses a file-backed H2 database at `./data/inventory`.
Existing pre-Flyway H2 databases are baselined at V1 and upgraded by V2-V4.

PostgreSQL:

```bash
docker compose up -d postgres
SPRING_PROFILES_ACTIVE=postgres \
DB_URL=jdbc:postgresql://localhost:5432/inventory \
DB_USER=inventory DB_PASSWORD=inventory \
java -jar target/inventory-management-system-1.1.1.jar
```

Application defaults are in `application.properties`; the PostgreSQL overrides
are in `application-postgres.properties`. `compose.yaml` runs PostgreSQL and
the application together.

## Configuration

| Property | Default | Notes |
| --- | --- | --- |
| `server.port` | `8080` | HTTP port |
| `spring.datasource.url` | `jdbc:h2:file:./data/inventory` | H2 by default |
| `spring.flyway.baseline-on-migrate` | `true` | Upgrades pre-Flyway databases |
| `spring.jpa.hibernate.ddl-auto` | `validate` | Flyway owns schema changes |
| `app.security.admin.username/password` | `admin`/`admin` | Override via env |
| `app.security.user.username/password` | `user`/`user` | Override via env |
| `spring.shell.interactive.enabled` | `false` | `shell` profile enables it |
| `spring.shell.noninteractive.enabled` | `false` | Avoids parsing Boot options as commands |
| `management.endpoints.web.exposure.include` | `health,info` | Actuator |
| `springdoc.api-docs.enabled` | `true` | Set false to hide docs |

## Testing

- 104 tests: entity, service, controller, security, CLI, OpenAPI, concurrency,
  Flyway migrations, and PostgreSQL/Testcontainers.
- `./mvnw verify` produces JaCoCo coverage under `target/site/jacoco`.
- Tests use a separate in-memory H2 database per class and roll back each test;
  the Postgres test runs in a container and is skipped when Docker is absent.

## CI, release, and containers

- `.github/workflows/ci.yml` runs `./mvnw -B clean verify`, uploads the jar,
  test reports and coverage, then builds the container image.
- `.github/workflows/release.yml` runs on `v*` tags and creates a GitHub release
  with the application jar.
- `.github/dependabot.yml` updates Maven and GitHub Actions dependencies weekly.
- `sims/Dockerfile` is a multi-stage build; `compose.yaml` runs the app with
  PostgreSQL.

Branch protection and CodeQL code scanning are not enabled because this
repository is private on a free plan (they require Pro/GHAS). Dependabot is
enabled; enable those controls if the repository becomes public or is upgraded.

## Design notes

- Product names are trimmed, stored with a lower-case `name_key`, and protected
  by a unique database index. Legacy duplicate case variants must be resolved
  before V1 baseline upgrades the database.
- Products carry `@Version` optimistic locking, `createdAt`/`updatedAt`, and an
  `archived` flag. Archived products are hidden from list/search and cannot be
  updated or adjusted; they remain retrievable by id.
- The stock ledger is append-only: it records delta, type, actor, reason,
  idempotency key, resulting quantity, and timestamp. Deleting a product with
  history is blocked.
- Stock adjustments are transactional: the product update and ledger insert
  commit or roll back together.
- The REST API and CLI share `ProductService`; the web layer additionally applies
  Bean Validation at the boundary.

## Project layout

```text
src/main/java/com/store/inventory
├── InventoryApplication.java
├── cli/           Spring Shell commands and prompt configuration
├── config/        OpenAPI metadata
├── security/      HTTP Basic security configuration
└── product/       Entities, repositories, service, REST controller, DTOs, errors
src/main/resources
├── application.properties
├── application-postgres.properties
├── application-shell.properties
├── db/migration/  Flyway V1-V4
└── logback-spring.xml
src/test/java/com/store/inventory
├── cli/           command registration and behaviour tests
├── product/       entity, service, controller tests
└── ...             security, OpenAPI, concurrency, Flyway, and PostgreSQL tests
```
