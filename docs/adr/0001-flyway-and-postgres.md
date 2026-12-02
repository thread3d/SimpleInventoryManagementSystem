# 0001 — Flyway migrations for H2 and PostgreSQL

- Status: Accepted
- Date: 2026-12-02

## Context

The application originally created and upgraded its schema with an idempotent
`schema.sql` run by Spring SQL initialization. That worked for H2 but offered no
version history, no rollback discipline, and no portable path to PostgreSQL.

## Decision

Use Flyway as the single source of schema changes. `V1__baseline.sql` represents
the original products/stock-movements schema; additive migrations add
timestamps, constraints, archive state, and movement metadata. H2 remains the
default development database, and a `postgres` profile plus Compose/Testcontainers
cover PostgreSQL. Existing pre-Flyway H2 databases are baselined at V1 and then
upgraded by V2+.

## Consequences

- Schema changes require a new versioned migration, never edits to a released
  file.
- Hibernate runs with `ddl-auto=validate`, so entity/schema drift fails fast.
- Tests run the same migrations against H2; a Testcontainers test verifies
  PostgreSQL.
- Databases with case-only duplicate names must resolve them before the unique
  `name_key` index can be created.
