# Simple Inventory Management System

[![CI](https://github.com/thread3d/SimpleInventoryManagementSystem/actions/workflows/ci.yml/badge.svg)](https://github.com/thread3d/SimpleInventoryManagementSystem/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/thread3d/SimpleInventoryManagementSystem?sort=semver)](https://github.com/thread3d/SimpleInventoryManagementSystem/releases)

A small inventory service for a store, built with Spring Boot. It exposes the
same domain service through two front ends:

- a REST API for products, partial updates, stock adjustments, stock history,
  search, and retirement
- an interactive Spring Shell CLI for the same operations

The service is production-hardened for a small deployment: Flyway-managed
schema migrations, H2 or PostgreSQL, HTTP Basic roles, optimistic locking,
ETag/`If-Match`, an append-only stock ledger with idempotency, OpenAPI docs,
Docker packaging, and CI.

## Highlights

- Flyway migrations for H2 and PostgreSQL
- `ADMIN`/`USER` HTTP Basic security; actuator health/info
- Product timestamps, archive/retire, and case-insensitive unique names
- Stock movements with type, actor, idempotency key, and audit history
- `PATCH` partial updates with ETag/`If-Match` optimistic concurrency
- OpenAPI at `/v3/api-docs` and Swagger UI at `/swagger-ui/index.html`
- Dockerfile and Compose stack (app + PostgreSQL)
- 104 tests, JaCoCo coverage, GitHub Actions CI, and tagged releases

## Quick start

### Local, H2

```bash
cd sims
./mvnw clean verify
./mvnw spring-boot:run
```

The API is at `http://localhost:8080`. Development credentials are
`admin`/`admin` (write) and `user`/`user` (read-only); override them with the
`INVENTORY_*` environment variables before deploying.

```bash
curl -u admin:admin -X POST http://localhost:8080/api/products \
  -H 'Content-Type: application/json' \
  -d '{"name":"Widget","description":"A basic widget","price":9.99,"quantity":10}'
```

### Docker with PostgreSQL

```bash
docker compose up --build
```

The app is at `http://localhost:8080`; Compose uses the PostgreSQL profile and
`admin`/`change-me-admin` (change these values for anything shared). Stop with:

```bash
docker compose down -v
```

## Documentation

- [HOWTO: use the inventory system](docs/HOWTO.md) — step-by-step CLI and REST
  examples for adding, updating, adjusting, archiving, and removing products
- [Application README](sims/README.md) — setup, API/CLI usage, security,
  configuration, migrations, and design notes
- [Interview preparation: 42 questions and answers](interviewQandA/README.md)
- [Contributing](CONTRIBUTING.md)
- [Security policy](SECURITY.md)
- [Changelog](CHANGELOG.md)
- [Architecture decisions](docs/adr)

## Repository layout

- `sims/` — Spring Boot application, tests, Flyway migrations, Maven wrapper,
  Dockerfile
- `.github/workflows/` — CI and release workflows
- `.github/dependabot.yml` — weekly Maven and Actions updates
- `compose.yaml` — PostgreSQL + application stack
- `interviewQandA/` — 42 interview questions with project-specific answers

## License

MIT — see [LICENSE](LICENSE).
