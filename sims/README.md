# Simple Inventory Management System

A small inventory service for a store, built with Spring Boot. It exposes the
same domain service through two front ends:

- a REST API (`/api/products`)
- an interactive Spring Shell CLI (`add`, `update`, `update-quantity`,
  `adjust-stock`, `list`, `search`, `stock-history`, `remove`)

Product data is stored in a file-backed H2 database (`./data/inventory`) and the
schema is created from `src/main/resources/schema.sql`.

## Requirements

- Java 17 or newer
- No system Maven required; the Maven wrapper is included

## Build and test

```bash
./mvnw clean test      # run unit and integration tests
./mvnw clean package   # build the executable jar
```

The test suite uses a separate in-memory H2 database per test class and rolls
each test back, so tests are independent of execution order.

## Run the REST API

```bash
./mvnw spring-boot:run
# or
java -jar target/inventory-management-system-1.0.0.jar
```

The API listens on port 8080 by default. Examples:

```bash
# Create
curl -i -X POST http://localhost:8080/api/products \
  -H 'Content-Type: application/json' \
  -d '{"name":"Widget","description":"A basic widget","price":9.99,"quantity":10}'

# List (paged; default page size 50, sorted by name)
curl http://localhost:8080/api/products
curl 'http://localhost:8080/api/products?page=0&size=10&sort=name,asc'

# Get one
curl http://localhost:8080/api/products/1

# Partial update (PATCH: omitted fields stay unchanged)
curl -i -X PATCH http://localhost:8080/api/products/1 \
  -H 'Content-Type: application/json' \
  -d '{"quantity":42}'

# Search (paged; literal %, _ and ! are escaped)
curl 'http://localhost:8080/api/products/search?name=wid'

# Adjust stock: positive adds, negative removes. The adjustment is recorded.
curl -i -X POST http://localhost:8080/api/products/1/stock \
  -H 'Content-Type: application/json' \
  -d '{"delta":5,"reason":"delivery"}'

# Stock movement history (paged, newest first)
curl 'http://localhost:8080/api/products/1/movements'

# Delete (rejected with 409 if the product has stock history)
curl -i -X DELETE http://localhost:8080/api/products/1
```

Errors use RFC 7807 `application/problem+json` responses:

| Situation | Status |
| --- | --- |
| Validation failure / malformed JSON | 400 |
| Unknown product | 404 |
| Duplicate name | 409 |
| Concurrent update (optimistic lock) | 409 |
| Delete of a product with stock history | 409 |

## Run the CLI

The default profile runs the web API. Start the interactive shell with the
`shell` profile, which disables the web server:

```bash
java -jar target/inventory-management-system-1.0.0.jar --spring.profiles.active=shell
```

Example session:

```text
inventory> add --name Widget --description "A basic widget" --price 9.99 --quantity 10
Added product Widget (id=1)
inventory> list
+----+--------+----------------+-------+----------+
| ID | NAME   | DESCRIPTION    | PRICE | QUANTITY |
+----+--------+----------------+-------+----------+
| 1  | Widget | A basic widget | 9.99  | 10       |
+----+--------+----------------+-------+----------+
inventory> search --name wid
...
inventory> update-quantity --name Widget --quantity 0
Updated product Widget: Product{...}
inventory> update --name Widget --new-name "Widget Pro" --price 12.50
Updated product Widget Pro: Product{...}
inventory> adjust-stock --name "Widget Pro" --delta 5 --reason delivery
Adjusted Widget Pro by 5; quantity is now 15.
inventory> stock-history --name "Widget Pro" --limit 10
┌─────────────────────┬───────┬──────────┬────────────────┐
│TIME                │DELTA  │REASON    │QUANTITY AFTER  │
├─────────────────────┼───────┼──────────┼────────────────┤
│2026-01-01 10:00:00 │5      │delivery  │15              │
└─────────────────────┴───────┴──────────┴────────────────┘
inventory> remove --name "Widget Pro"
Could not remove product: Product with id 1 has stock movements and cannot be deleted
inventory> quit
```

`update-quantity` accepts `0`; `update` only applies the options you supply.
Supplying `--description ""` clears the description. `adjust-stock` accepts
positive and negative deltas and refuses to take the quantity below zero.
`stock-history` shows the newest movements first; `remove` is rejected for a
product that has history.

## Configuration

| Property | Default | Notes |
| --- | --- | --- |
| `server.port` | `8080` | Web API port |
| `spring.datasource.url` | `jdbc:h2:file:./data/inventory` | File-backed H2 database |
| `spring.jpa.hibernate.ddl-auto` | `validate` | Schema comes from `schema.sql` |
| `spring.shell.interactive.enabled` | `false` | Set to `true` (or use the `shell` profile) |
| `spring.shell.noninteractive.enabled` | `false` | Disabled so Spring Boot options are not parsed as shell commands |

## Design notes

- Product names are trimmed and stored with a normalized lower-case `name_key`.
  A unique index on `name_key` enforces case-insensitive uniqueness at the
  database level, closing the race between concurrent creates. The key is
  derived by the entity and is not exposed by the API.
- `schema.sql` adds and backfills `name_key` for databases created before the
  column existed. If an older database contains names that differ only by case,
  resolve those rows before starting because the unique index cannot be created
  over duplicates.
- Each product carries a `@Version` for optimistic locking, returned in the API
  as `version`.
- Updates are exposed as `PATCH` because they are partial; a `PUT` with a full
  representation is intentionally not offered.
- `PATCH`/`add` reject prices with more than two decimal places at the API
  boundary. The entity rounds defensively, but rounding to zero is rejected.
- The API and the CLI share `ProductService`, so core business rules are
  shared; the web layer additionally applies Bean Validation at the boundary.
  The CLI gets the same entity invariants and reports violations as messages.
- `GET /api/products` and `GET /api/products/search` are paged and accept
  `page`, `size` and `sort` query parameters. The default page size is 50 and
  the maximum is 200.
- Stock changes are stored as append-only `stock_movements` rows containing the
  delta, reason, resulting quantity and timestamp. The ledger is the audit
  trail for received, sold and corrected stock; the current quantity on the
  product remains the fast path for reads.
- `POST /api/products/{id}/stock` (CLI `adjust-stock`) applies a delta inside a
  transaction and records the movement. The product's optimistic-locking
  version protects concurrent adjustments.
- Deleting a product that has movements returns 409; the history is not
  discarded. Retire products instead of deleting them once they have a ledger.

## Continuous integration

`.github/workflows/ci.yml` runs `./mvnw -B clean verify` inside `sims` on Java 17
for pushes and pull requests.

## Project layout

```text
src/main/java/com/store/inventory
├── InventoryApplication.java
├── cli/           Spring Shell commands and prompt configuration
└── product/       Entities, repositories, service, REST controller, DTOs, errors
src/main/resources
├── application.properties
├── application-shell.properties
├── schema.sql
└── logback-spring.xml
src/test/java/com/store/inventory
├── cli/           command registration and behaviour tests
└── product/       entity, service and controller tests
```
