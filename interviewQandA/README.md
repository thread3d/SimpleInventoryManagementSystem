# Interview Questions and Answers

A study guide for the **Simple Inventory Management System** (v1.1.1). The
answers are written in the first person so they can be used directly as
interview preparation. Each answer describes what this project actually does,
including its tradeoffs and known limitations.

## Quick facts

- Java 17, Spring Boot 3.5.16, Spring Shell 3.4.3
- H2 (default) or PostgreSQL 16, with Flyway migrations V1–V4
- HTTP Basic security with `USER` and `ADMIN` roles
- REST API + interactive Shell CLI sharing one service layer
- Optimistic locking, ETag/`If-Match`, archive/retire, append-only stock ledger
  with type, actor, and idempotency key
- 104 tests, JaCoCo, Testcontainers PostgreSQL test, Docker/Compose, CI and
  tag-driven releases

## 1. Project and architecture (Q1–Q4)

### Q1. Give me a 60-second overview of this project.

**Answer.** It is a small inventory service for a store, built with Spring Boot.
It exposes product management through two front ends: a REST API and an
interactive Spring Shell CLI. Both call the same `ProductService`. The service
stores products and an append-only stock-movement ledger in H2 by default or
PostgreSQL through a profile. The schema is managed by Flyway migrations. The
REST API is secured with HTTP Basic roles, supports paged list/search, partial
updates with `PATCH`, optimistic concurrency through ETags and `If-Match`, stock
adjustments with type/actor/idempotency, archive/retire, OpenAPI docs, and
consistent problem+json errors. The project has 104 tests, a Docker/Compose
stack, CI, and a tag-driven release workflow.

### Q2. Why did you choose Spring Boot and this general architecture?

**Answer.** Spring Boot gave me the pieces a small service needs without a large
amount of manual wiring: embedded Tomcat, dependency injection, Spring Data JPA,
Bean Validation, Spring Security, actuator, and excellent test support. Spring
Shell let me reuse the same service for an operator CLI. The architecture is a
conventional layered one: controller/CLI → service → repositories → database,
with DTO records at the web boundary and domain rules in the entity/service.
That keeps the service testable and lets both front ends share validation and
business behavior. The tradeoff is a relatively large application JAR and more
framework surface than a minimal HTTP server, but for an inventory service with
security, persistence, and a CLI, the productivity and consistency are worth it.

### Q3. Walk me through the main packages and layers.

**Answer.** `product` contains the JPA entities, repositories, service, REST
controller, DTOs, exceptions, and the stock ledger. `security` contains the
Spring Security filter-chain configuration and the problem+json entry points.
`config` holds the OpenAPI metadata. `cli` contains the Spring Shell commands and
the prompt provider. `src/main/resources/db/migration` contains Flyway
migrations. The controller and CLI are adapters; `ProductService` is the
transactional application layer; `ProductRepository` and
`StockMovementRepository` are persistence ports; and `Product` enforces core
invariants such as non-blank names and non-negative quantities.

### Q4. What would you demo first, and why?

**Answer.** I would create a product, show the `ETag` returned by `GET`, then send
a `PATCH` with `If-Match` to demonstrate optimistic concurrency. Next I would
post a stock receipt with an idempotency key, repeat the request to show that it
does not double-apply, and fetch the movement history to show type, actor, and
resulting quantity. Finally I would archive the product and show that it
disappears from list/search while remaining retrievable by id. That sequence
demonstrates the parts that distinguish the project from a basic CRUD demo:
concurrency, auditability, safe retries, and retirement semantics.

## 2. Spring Boot and application design (Q5–Q10)

### Q5. Why use DTO records instead of exposing JPA entities directly?

**Answer.** The entities contain persistence details and internal columns such as
`name_key`; exposing them would couple the API to the schema and risk lazy-loading
or serialization surprises. Records such as `ProductRequest`,
`ProductUpdateRequest`, `ProductResponse`, and `StockMovementResponse` give a
stable wire format, allow Bean Validation at the boundary, and make it explicit
which fields clients may set. Mapping is centralized in `ProductResponse.from`
and `StockMovementResponse.from`. The cost is a small amount of mapping code, but
it keeps API evolution independent from persistence and avoids accidental mass
assignment.

### Q6. Where are transactions declared, and why?

**Answer.** Write methods on `ProductService` are annotated `@Transactional`;
read methods use `@Transactional(readOnly = true)`. The important case is a stock
adjustment: the product quantity update and the ledger insert happen in one
transaction, so either both commit or both roll back. The service methods are
called through the Spring proxy from controllers and CLI commands, so the
transaction advice applies. A self-invocation would bypass the proxy, so I kept
the public entry points explicit and the delegating overloads simple.

### Q7. How do you validate input, and where?

**Answer.** There are three layers. Bean Validation runs at the REST boundary on
the DTOs: `@NotBlank`, `@Size`, `@NotNull`, `@DecimalMin`, `@Digits`, and
`@PositiveOrZero`. The `Product` entity enforces invariants that must hold
regardless of front end: trimmed non-blank names, length limits, positive prices,
non-negative quantities, and valid archived state. The database adds CHECK
constraints for price, quantity, movement delta, and resulting quantity. The CLI
does not go through Bean Validation, so it relies on the entity/service
invariants and reports violations as readable messages. This defense in depth is
deliberate: the API is friendly, the domain is safe, and the database is the last
line of defense.

### Q8. How is configuration organized across H2, PostgreSQL, the CLI, and tests?

**Answer.** `application.properties` holds the default H2 file database, Flyway
settings, JPA validation, security defaults, actuator exposure, and shell
settings. `application-postgres.properties` overrides the datasource URL,
credentials, and driver through `DB_URL`, `DB_USER`, and `DB_PASSWORD`.
`application-shell.properties` disables the web server, enables interactive
shell mode, and reduces logging noise. `application-test.properties` uses an
in-memory H2 database, runs Flyway, and disables the shell runners. Individual
test classes override the datasource with unique H2 database names, and the
PostgreSQL test overrides it with Testcontainers via `@DynamicPropertySource`.
Flyway and `ddl-auto=validate` are consistent across environments.

### Q9. Why is the CLI in the same application as the REST API?

**Answer.** For a small operator-facing tool, shipping one artifact is convenient:
the same service, domain rules, security-independent business logic, and
database configuration are reused, and there is one build and one release. The
CLI is useful for local administration when starting the full web API is
unnecessary. The tradeoff is coupling: the CLI pulls in Spring Shell/JLine
dependencies and shares the application lifecycle. In a larger deployment I would
consider separating the operator CLI into its own module or container, or
fronting everything with the REST API. The current choice is a pragmatic one for
a small store, not an architectural requirement.

### Q10. How does Spring Shell discover and bind these commands?

**Answer.** `ProductCommands` is annotated with `@Command(group = "Inventory")`,
each method is annotated `@Command(command = "...")`, and parameters use
`@Option`. `@CommandScan` on `InventoryApplication` registers the command class
and method registrations in the Spring context. Spring Shell's conversion
service binds options such as `--delta`, `--type`, and `--idempotency-key` to the
method parameters, including enum conversion for `StockMovementType`. The
commands return formatted strings, and a `TableBuilder` renders product and
movement tables. I disabled persistent shell history so the CLI does not write a
history file into the repository, and I disabled non-interactive argument
execution so Spring Boot options are not mistaken for shell commands.

## 3. Persistence, JPA, and Flyway (Q11–Q17)

### Q11. Why use Flyway instead of Hibernate's `ddl-auto=update`?

**Answer.** `ddl-auto=update` is convenient for a prototype but not reviewable:
it mutates the schema based on the current entity model, gives no version
history, and behaves differently across databases. Flyway makes every change an
explicit, ordered SQL migration that can be reviewed in a pull request, tested,
and replayed consistently on H2 and PostgreSQL. In this project migrations are
the single source of schema truth, Hibernate runs with `validate`, and the tests
execute the real migrations. The discipline is that released migrations are
immutable; a fix or a new feature gets a new version.

### Q12. Describe the Flyway migrations.

**Answer.** `V1__baseline.sql` creates `products` and `stock_movements` with
their original columns, keys, foreign key, and indexes. `V2` adds
`created_at`/`updated_at`, backfills them for existing rows, makes them
non-null, and adds CHECK constraints for price, quantity, delta, and resulting
quantity. `V3` adds the `archived` boolean and an index for archived/name
queries. `V4` adds `movement_type`, `actor`, and `idempotency_key`, a CHECK
constraint for the allowed movement types, and a unique index on the idempotency
key. The default profile sets `baseline-on-migrate=true` with baseline version
1, so a pre-Flyway H2 database is marked as V1 and then upgraded by V2–V4.

### Q13. How do you support both H2 and PostgreSQL with one schema?

**Answer.** The migrations use portable SQL: `BIGINT GENERATED BY DEFAULT AS
IDENTITY`, `VARCHAR`, `DECIMAL`, `BOOLEAN`, `TIMESTAMP(6) WITH TIME ZONE`,
`CHECK` constraints, foreign keys, and `CREATE ... IF NOT EXISTS` where needed.
The main profile uses H2; `application-postgres.properties` selects the
PostgreSQL driver and environment-provided URL/credentials. Flyway has both H2
and PostgreSQL support on the classpath. The PostgreSQL path is verified with a
Testcontainers test that runs the same migrations and a repository/service flow,
and the Compose stack runs the actual containerized app against PostgreSQL 16.
The main differences I watch are identity/sequence behavior and timestamp types,
which are covered by the migration test.

### Q14. How does optimistic locking work here?

**Answer.** `Product` has a `@Version` field. Hibernate includes the version in
the `UPDATE ... WHERE` clause; if another transaction has changed the row, the
update affects zero rows and Spring translates the stale state into an
optimistic-locking failure. The API also exposes the version as an `ETag`; a
client can send `If-Match` on `PATCH`, and the service rejects a stale expected
version with 412 before applying changes. That gives two complementary
protections: a precise precondition for cooperative clients and a database-level
guard for clients that omit the header. On conflict the client should reload and
retry; I did not add automatic retries because retrying a write without
re-evaluating intent can be wrong.

### Q15. Why is there a separate `name_key` column?

**Answer.** Product names are required to be unique case-insensitively. The
entity derives `name_key` by trimming and lower-casing the display name, and the
database has a unique index on `name_key`. A service-level `existsByNameKey`
check gives a friendly 409 in the normal case, but two concurrent creates could
both pass that check; the unique index is what actually closes the race. The
display name remains separate, so users see their capitalization. The key is not
exposed in the API. A remaining limitation is Unicode normalization: lower-casing
alone does not equate composed and decomposed accents, so a production system
might normalize to NFC/NFKC as well.

### Q16. How is the stock ledger modeled, and why make it append-only?

**Answer.** `StockMovement` records the product id, signed delta, movement type,
actor, reason, optional idempotency key, resulting quantity, and timestamp. It is
never updated or deleted through the application. The ledger answers questions
such as “why did stock change, who changed it, and was it a receipt, sale,
adjustment, or return?” while the product's `quantity` remains the fast current
value. Corrections are represented by compensating movements rather than editing
history. This is a deliberate auditability tradeoff: more rows and a slightly
more complex write path, but a trustworthy history and a basis for reporting.

### Q17. What happens when you delete a product that has stock history?

**Answer.** The foreign key from `stock_movements.product_id` to `products.id`
means deleting the product would either fail or destroy audit history, depending
on the database action. The service explicitly checks for movements and throws
`ProductHasStockHistoryException`, which maps to 409. The intended lifecycle is
to archive the product instead: it stays addressable by id and keeps its ledger,
but is removed from list/search and cannot be updated or adjusted. Products with
no movements can still be hard-deleted. In a regulated environment I would also
consider a dedicated retirement workflow and retention policy.

## 4. REST and API design (Q18–Q24)

### Q18. Why expose partial updates as PATCH instead of PUT?

**Answer.** The update payload is genuinely partial: omitted fields mean “leave
unchanged”, and the CLI relies on that behavior. `PATCH` matches those semantics;
`PUT` normally means replace the entire representation, which would require all
fields and would make the null-means-unchanged contract surprising. Using
`PATCH` also pairs naturally with `If-Match` for optimistic concurrency. The
tradeoff is that some clients expect `PUT`; the README documents `PATCH`, and a
future API version could add a strict full-replacement `PUT` if needed. I chose
consistency over supporting both operations with subtly different rules.

### Q19. How does pagination work, and what limits did you choose?

**Answer.** The list and search endpoints accept `page`, `size`, and `sort` and
return a Spring Data `Page` containing content plus total elements/pages. The
default page size is 50, sorted by name ascending; the configured maximum is 200.
The service uses `findByArchivedFalse(Pageable)` or the paged search query, so
archived products do not leak into results. One refinement would be a stable
secondary sort (for example name plus id) to make pages deterministic when names
are identical, and another would be cursor pagination if the dataset grew large.
For a small store, offset pagination is simple and adequate.

### Q20. How does search work, and how do you avoid wildcard injection?

**Answer.** Search is a case-insensitive substring match over non-archived
products, implemented as `lower(name) LIKE :pattern ESCAPE '!'`. The service
escapes `!`, `%`, and `_` in the user's text before wrapping it in `%...%`, so a
search for `%` looks for a literal percent sign rather than matching everything.
The repository returns results ordered by name, and the paged variant supports
sorting. This is simple and safe, but it is a leading-wildcard scan: a normal
B-tree index cannot accelerate it. For larger data I would consider PostgreSQL
trigram indexes or a dedicated search index, and I would add a maximum query
length.

### Q21. Walk me through the ETag and If-Match flow.

**Answer.** `GET /api/products/{id}` returns `ETag: "<version>"` and
`PATCH` accepts an optional `If-Match` header. The controller parses quoted or
weak forms such as `"0"` or `W/"0"`, the service compares that expected version
with the current product version, and a mismatch raises a 412. If the header is
present but malformed, the response is 400. Successful `GET` and `PATCH`
responses carry the current ETag. The database `@Version` remains the ultimate
guard, so omitting `If-Match` still cannot silently overwrite a concurrent
update. Making the header optional preserves simple clients; a stricter API could
require it for all writes.

### Q22. Why use RFC 7807 ProblemDetail instead of custom error JSON?

**Answer.** A single error contract makes the API easier for clients to consume:
every handled error returns `application/problem+json` with `type`, `title`,
`status`, `detail`, and `instance`. The `GlobalExceptionHandler` maps domain
exceptions, validation failures, malformed JSON, bad path variables, unsupported
methods/media types, invalid sort properties, conflicts, and optimistic-locking
failures to appropriate statuses. Spring Security's entry point and access-denied
handler also write problem details rather than HTML. The tradeoff is that some
Spring internals still have their own error shapes, and 406 is hard to test well
because the requested representation may itself be unacceptable, but the main
API surface is consistent.

### Q23. How does archive/retire differ from delete?

**Answer.** Archive is a reversible retirement state. An archived product is
excluded from list and search, cannot be updated or adjusted, and cannot receive
new stock movements, but it remains retrievable by id and keeps its history; an
unarchive endpoint restores it. Delete is permanent and is allowed only when the
product has no stock movements. This gives operators a safe response to “this
product is discontinued” without destroying audit data. The REST API exposes
`POST /{id}/archive` and `POST /{id}/unarchive`, and the CLI has matching
commands. A future improvement would be a reason/effective-date on retirement and
filtering that can include archived products for administrators.

### Q24. Why isn't the API versioned?

**Answer.** It is a small, single-client-oriented service at `1.1.x`, and adding
`/v1` now would create duplicate mappings or force all clients to change without a
concrete need. The API is deliberately documented, tested, and kept backward
compatible within the release line. If it were exposed to independent clients, I
would version at the path (`/api/v1/...`) or through a media type, then deprecate
old versions on a schedule. The current choice is a conscious simplification,
not a claim that versioning is unnecessary in general; the project README and
release notes make the contract explicit.

## 5. Security (Q25–Q28)

### Q25. How does authentication and authorization work?

**Answer.** Spring Security is configured with an in-memory `UserDetailsService`
containing an `ADMIN` and a `USER`. Credentials come from
`app.security.*` properties with environment overrides. `GET` requests under
`/api/**` require either role; all other `/api/**` requests require `ADMIN`.
Sessions are stateless, CSRF is disabled because this is a Basic-authenticated
REST API, and the filter chain uses HTTP Basic. `/actuator/health`,
`/actuator/info`, the OpenAPI schema, and Swagger UI are public. Passwords are
BCrypt-encoded at startup. The default credentials are explicitly development
defaults and are called out in the README and security policy.

### Q26. Why HTTP Basic rather than OAuth2 or JWT?

**Answer.** For a small internal inventory service, Basic auth over HTTPS is
simple, standard, and requires no identity provider or token lifecycle. It keeps
the deployment self-contained and makes curl/Swagger testing easy. The downside
is that credentials are sent on every request and there is no fine-grained
delegation, refresh, or revocation; production would typically put this behind
TLS and use an OIDC provider or short-lived tokens. The security configuration is
isolated in `SecurityConfig`, so replacing Basic with JWT/OAuth2 would not
require changing the service layer. The CLI is local and does not use HTTP auth,
which is a separate trust decision.

### Q27. Is it acceptable that the CLI is unauthenticated?

**Answer.** Yes for the intended deployment, with qualifications. The shell runs
in the same JVM on a trusted operator host and calls the service directly, so it
does not expose a network authentication surface. Anyone with OS access and the
ability to start the process can already access the database configuration and
the application; HTTP authentication would add little there. If the CLI were
offered remotely, through a shared jump host, or with multi-user requirements, I
would add OS-level isolation or move the operation behind the authenticated REST
API. The README and security policy explicitly describe this boundary.

### Q28. How do you handle 401/403, default credentials, and secrets?

**Answer.** Custom `AuthenticationEntryPoint` and `AccessDeniedHandler`
implementations write problem+json 401 and 403 responses; Basic challenges also
set `WWW-Authenticate`. Default credentials exist only for development and are
documented; production deployments override them with `INVENTORY_*` environment
variables or a secrets manager. The repository contains no credentials, `.env`
files are ignored, and the Compose example uses placeholder passwords that must
be changed. HTTPS is a deployment responsibility and is documented in
SECURITY.md. Dependabot alerts are enabled, but branch protection and CodeQL are
not available on the current private/free GitHub plan and are documented as such.

## 6. Concurrency, transactions, and the ledger (Q29–Q33)

### Q29. How do you prevent lost updates?

**Answer.** Every product update goes through a versioned entity. Hibernate's
`@Version` check ensures a transaction can only update the version it loaded, and
the service can additionally require an `If-Match` version for a precise 412
precondition. If two operators load version 3 and both submit changes, the first
commits version 4 and the second fails rather than silently overwriting it. The
client then reloads the current state and decides what to do. I intentionally
did not implement automatic retries in the service, because blindly retrying an
absolute quantity update could apply a stale intent.

### Q30. How do you keep a stock adjustment and its ledger entry consistent?

**Answer.** `ProductService.adjustStock` is one `@Transactional` method. It loads
the product, checks that it is not archived, computes the new quantity with an
overflow-safe `Math.addExact`, rejects a negative result, updates the product,
and inserts a `StockMovement` in the same transaction. If either write fails, the
whole transaction rolls back; the product and ledger cannot diverge. The foreign
key from the movement to the product reinforces that relationship. The
optimistic-lock version also protects concurrent adjustments, so the ledger
entries reflect a serialized sequence of quantity changes.

### Q31. How does idempotency work for stock adjustments?

**Answer.** The adjustment request can include an `idempotencyKey`, and the
ledger has a unique index on that key. Before applying an adjustment, the service
looks up the key. If it exists for the same product, the service returns the
current product without appending another movement. If it belongs to a different
product, it returns 409. The unique index protects the race where two requests
both see no existing key. The key is optional; clients that need safe retries
supply one. Keys are retained indefinitely with the movements, so the retention
policy needs to be considered if the ledger grows large. This is idempotency for
stock adjustments only, not for product creation or updates.

### Q32. What happens on a concurrent duplicate idempotency key?

**Answer.** Both requests can pass the lookup before either commits. One insert
wins the unique index; the other receives a database uniqueness violation, which
Spring translates to a data-integrity exception and the API maps to 409. The
losing transaction rolls back, so the adjustment is applied exactly once. The
client can then read the product and movement to confirm the result. A more
polished implementation could catch that specific conflict, re-read the winning
movement, and return the current product with a 200, but the current behavior is
safe and explicit. I documented this as a boundary condition rather than hiding
it behind a retry.

### Q33. Why can't a product with movements be hard-deleted, and what is the alternative?

**Answer.** The movement ledger is the audit history; deleting the product would
either violate the foreign key or require cascading deletion of that history.
The service checks `existsByProductId`, throws a domain conflict, and returns 409.
The alternative is `archive`: hide the product from active listings, prevent
updates and stock adjustments, keep it retrievable by id, and preserve its
movements. That supports the real business event—discontinuation—without losing
the record of what happened. If legal retention eventually permits deletion, a
separate controlled purge process with an audit trail would be the right place to
implement it, not a casual DELETE endpoint.

## 7. Testing (Q34–Q38)

### Q34. Describe your testing strategy and the 104 tests.

**Answer.** I use a mix of levels. `ProductTest` covers entity invariants and
price rounding. `ProductServiceTest` covers create, update, duplicate detection,
search, archive, deletion rules, stock adjustments, idempotency, and versioning
against a real H2 database with Flyway. `ProductControllerTest` uses MockMvc for
status codes, JSON, validation, pagination, ETags, and problem details.
`SecurityIntegrationTest` covers anonymous, USER, ADMIN, Basic auth, and actuator.
`ProductCommandsTest` covers command registration and command behavior.
`ApiDocumentationTest` checks OpenAPI/UI. `OptimisticLockingTest`,
`FlywayMigrationTest`, and `PostgresIntegrationTest` cover concurrency, migration
state, and real PostgreSQL. Tests use unique H2 databases and roll back, so order
does not matter. The gap is a true terminal-driven CLI test and load/performance
testing.

### Q35. How do you test PostgreSQL without a shared database?

**Answer.** `PostgresIntegrationTest` uses Testcontainers to start a disposable
PostgreSQL 16 container. `@DynamicPropertySource` overrides the datasource URL,
username, and password, so the normal `test` profile's H2 configuration is
replaced for that class. Flyway runs the same V1–V4 migrations against the
container, Hibernate validates the schema, and the test exercises
`ProductService`. `@Testcontainers(disabledWithoutDocker = true)` makes the test
skip cleanly when Docker is unavailable, while CI and local Docker runs execute
it. This catches SQL that works on H2 but not PostgreSQL without requiring a
long-lived test server.

### Q36. How do you test security?

**Answer.** `SecurityIntegrationTest` uses MockMvc with `@WithMockUser` for role
tests and `httpBasic` for credential tests. It verifies that anonymous reads are
401 problem+json, USER reads succeed, USER writes are 403, ADMIN writes succeed,
the health endpoint is public, valid Basic credentials work, and wrong
credentials return 401 problem+json. The main controller tests run as ADMIN so
their focus remains business behavior. I also verify the custom entry point and
access-denied handler content types, because a security failure that returns an
HTML login page or a bare 401 is a poor API experience.

### Q37. How do you test optimistic locking deterministically?

**Answer.** `OptimisticLockingTest` uses `TransactionTemplate` to control
transaction boundaries rather than relying on two racing threads. It loads a
product in one transaction and lets that entity detach, updates the product in a
second transaction (which commits a new version), then attempts to save the stale
entity in a third transaction with `saveAndFlush`. The stale version causes
`ObjectOptimisticLockingFailureException`. This is deterministic and verifies
the database-level guard, while the controller tests cover the `If-Match` 412
path. The test cleans up its products afterward.

### Q38. How do you test Flyway migrations and the CLI?

**Answer.** `FlywayMigrationTest` autowires the `Flyway` bean and asserts that
four migrations are present, versions 1 through 4 are applied, and the current
state is `SUCCESS`. Because every test context runs Flyway, other tests also
exercise the migrations implicitly against H2, and the PostgreSQL test does the
same against PostgreSQL. `ProductCommandsTest` verifies that `add`, `update`,
`update-quantity`, `list`, `search`, `remove`, `adjust-stock`, `stock-history`,
`archive`, and `unarchive` are registered and that their methods produce the
expected messages/table content. What I have not done is drive a real JLine
terminal end to end; that would be the next CLI test layer.

## 8. CI/CD, Docker, and operations (Q39–Q40)

### Q39. Describe the CI, release, Dependabot, and Docker setup.

**Answer.** CI runs on pushes to `main` and pull requests. It checks out the
repo, sets up JDK 17 with Maven caching, makes `mvnw` executable, runs
`./mvnw -B clean verify`, uploads the test reports/coverage and the application
JAR, then builds the container image. The release workflow runs on `v*` tags,
rebuilds and tests, and creates a GitHub release with the JAR attached.
Dependabot checks Maven and GitHub Actions weekly; major Spring Boot, Spring
Shell, and springdoc upgrades are gated because they need deliberate migrations.
The Dockerfile is multi-stage (JDK build, JRE runtime), runs as a non-root user,
and `compose.yaml` starts PostgreSQL plus the app with the `postgres` profile.
Branch protection and CodeQL are not enabled on the current private/free plan.

### Q40. How do you run this with PostgreSQL, and what is missing for production?

**Answer.** `docker compose up --build` starts PostgreSQL 16 and the application
image. The app receives `SPRING_PROFILES_ACTIVE=postgres`, `DB_URL`,
`DB_USER`, `DB_PASSWORD`, and credential overrides; Flyway migrates the database
and actuator health reports UP. For production I would still add managed
PostgreSQL with backups and point-in-time recovery, secrets management, TLS
termination, a reverse proxy, rate limiting, CORS policy if a browser client
appears, centralized logs/metrics/traces, alerting, JVM/container tuning, and a
controlled migration rollout. I would not run the file-backed H2 database for a
multi-instance production service. The Compose file is a reproducible local
stack, not a production deployment manifest.

## 9. Tradeoffs, limitations, and reflection (Q41–Q42)

### Q41. What are the biggest limitations or next improvements?

**Answer.** The main product gaps are no SKU/barcode, categories, suppliers,
purchase orders, sales orders, returns, units of measure, currency, low-stock or
reorder thresholds, bulk import/export, and no UI. The technical gaps include
Basic auth rather than OAuth2/OIDC, no rate limiting/CORS, no API versioning,
no full-text search (the leading-wildcard search is a scan), no automatic retry
for optimistic conflicts, no idempotency for product create/update, and only
stock changes—not product edits—have an actor/audit trail. Operationally, H2 is
single-process, branch protection/CodeQL are unavailable on the current plan, and
there is no load/performance testing. The highest-value next steps would be a
managed PostgreSQL deployment with Flyway rollout discipline, OAuth2/OIDC,
low-stock reporting, SKU support, and observability.

### Q42. If you built it again, what would you do differently, and what did you learn?

**Answer.** I would define the domain identity earlier: using a mutable product
name as the practical identifier forced name-based CLI commands and created the
case-insensitive uniqueness problem. I would introduce a stable SKU or UUID from
the start, keep the display name separate, and make stock movements reference
that stable identifier. I would also put Flyway and a PostgreSQL test path in
from day one instead of starting with `schema.sql`, and I would add OpenAPI,
security, and ETag semantics before building UI-facing behavior. The biggest
lesson was to verify the API against the actual dependency versions early—many
of the original compile errors came from writing against an imagined Spring
Shell API. The second lesson was that test isolation and explicit transaction
boundaries are not optional: they are what make concurrency and migration
behavior trustworthy.
