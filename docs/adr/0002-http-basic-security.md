# 0002 — HTTP Basic security and local shell

- Status: Accepted
- Date: 2026-12-02

## Context

The REST API was unauthenticated, and the Spring Shell CLI shares the service
layer locally. A small internal inventory service needs clear read/write
authorization without introducing an external identity provider.

## Decision

Secure the REST API with HTTP Basic and two in-memory roles: `USER` for reads
and `ADMIN` for writes. Credentials come from `app.security.*` properties with
environment-variable overrides and documented development defaults. CSRF is
disabled and sessions are stateless. Actuator health/info and OpenAPI docs are
public. The shell is a local, single-user front end and remains outside the HTTP
security boundary.

## Consequences

- Credentials must be rotated in shared environments and served over HTTPS.
- The in-memory user store is intentional for this size of deployment; an OAuth2
  or JWT provider can replace it later.
- The CLI has no authentication; it must run on a trusted host.
