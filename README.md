# Simple Inventory Management System

[![CI](https://github.com/thread3d/SimpleInventoryManagementSystem/actions/workflows/ci.yml/badge.svg)](https://github.com/thread3d/SimpleInventoryManagementSystem/actions/workflows/ci.yml)

A small inventory service for a store, built with Spring Boot. The same domain
service is exposed through two front ends:

- a REST API for products, partial updates, paged search, stock adjustments and
  movement history
- an interactive Spring Shell CLI for the same operations

Product changes are protected by optimistic locking, product names are unique
case-insensitively through a normalized database key, and stock changes are
recorded in an append-only ledger.

The application lives in [`sims/`](sims/README.md). That README covers setup,
API and CLI examples, configuration, and design notes.

## Quick start

```bash
cd sims
./mvnw clean test
./mvnw spring-boot:run
```

The REST API listens on `http://localhost:8080`. For the interactive shell:

```bash
cd sims
java -jar target/inventory-management-system-1.0.0.jar --spring.profiles.active=shell
```

## Highlights

- REST API: create, list, get, patch, delete, search, adjust stock, and view
  stock-movement history
- Spring Shell CLI: `add`, `update`, `update-quantity`, `adjust-stock`, `list`,
  `search`, `stock-history`, `remove`
- H2 file database with `schema.sql`, Hibernate schema validation, and an
  idempotent upgrade path for older databases
- Optimistic locking (`@Version`) and case-insensitive unique product names
- 75 unit/integration tests and GitHub Actions CI

## Repository layout

- `sims/` — Spring Boot application, tests, schema, Maven wrapper
- `.github/workflows/ci.yml` — build and test on pushes and pull requests

## License

MIT — see [LICENSE](LICENSE).
