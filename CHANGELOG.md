# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project aims
to follow [Semantic Versioning](https://semver.org/).

## [1.1.1] - 2026-12-02

### Added

- Interview preparation guide with 42 project-specific questions and answers.

### Changed

- JaCoCo upgraded from 0.8.13 to 0.8.16.
- springdoc-openapi upgraded from 2.8.17 to 2.10.1 (Spring Boot 3.5.x line,
  including swagger-ui security fixes).
- Corrected security reporting guidance for the private/free repository plan.

No application API or runtime behavior changes.

## [1.1.0] - 2026-12-02

### Added

- Flyway schema migrations for H2 and PostgreSQL, with a baseline path for
  pre-Flyway databases.
- PostgreSQL profile, Compose stack, and a Testcontainers integration test.
- HTTP Basic security with `ADMIN` and `USER` roles, plus actuator health/info.
- Product `createdAt`/`updatedAt` timestamps and archive/retire support.
- Archive and unarchive REST endpoints and CLI commands.
- Stock-movement type, actor, and idempotency-key support.
- Product ETag/`If-Match` optimistic concurrency with 412 responses.
- OpenAPI schema and Swagger UI.
- Consistent problem+json responses for 400/401/403/404/409/412/415 errors and
  invalid sort properties.
- Dockerfile and Compose application service.
- CI artifact uploads, container build, Dependabot, and a tag-driven release
  workflow.
- JaCoCo coverage, concurrency tests, Flyway migration tests, and security
  tests.

### Changed

- Schema management moved from `schema.sql` to Flyway migrations.
- List/search exclude archived products.
- Product responses include timestamps, version, and archive state.
- Stock adjustment requests accept `type`, `reason`, and `idempotencyKey`.
- The Maven project version is 1.1.0.

### Security

- REST API is authenticated; writes require `ADMIN`.
- Default development credentials are documented and overridable via environment
  variables.
- Branch protection and CodeQL are documented as unavailable on the current
  private/free repository plan; Dependabot is enabled.

## [1.0.0] - 2026-12-02

### Added

- Initial REST API and Spring Shell CLI for products.
- H2 persistence, validation, problem+json errors, and stock-movement ledger.
- Maven wrapper, CI workflow, and MIT license.
