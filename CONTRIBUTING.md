# Contributing

Thanks for contributing to the inventory service.

## Development setup

1. Install Java 17 or newer (the Maven wrapper is included).
2. Optionally install Docker for the PostgreSQL Testcontainers test and the
   Compose stack.
3. From `sims/`, run:

```bash
./mvnw clean verify
```

`verify` compiles, runs all tests, and writes a JaCoCo report to
`target/site/jacoco/index.html`. The PostgreSQL test is skipped automatically
when Docker is unavailable.

## Making changes

- Keep changes focused and add or update tests with behaviour changes.
- Do not edit the schema directly in application code. Add a new Flyway
  migration under `sims/src/main/resources/db/migration`; never modify an
  already-released migration.
- Keep REST responses consistent with RFC 7807 problem details and update the
  README when endpoints, roles, or configuration change.
- Run the full verify before opening a pull request.
- Do not commit credentials, `.env` files, database files, or build output.

## Commit and PR checklist

- [ ] `./mvnw clean verify` passes.
- [ ] New migrations are additive and documented.
- [ ] Tests cover success and failure paths.
- [ ] Security roles still match the endpoint table.
- [ ] README/CHANGELOG updated when behaviour changes.
- [ ] No secrets or generated artefacts are included.

Use clear commit messages; the repository does not enforce a specific format.
Pull requests should explain the behaviour change and how it was verified.
