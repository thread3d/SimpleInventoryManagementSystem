# 0003 — Append-only, idempotent stock ledger

- Status: Accepted
- Date: 2026-12-02

## Context

Product quantity alone cannot explain why stock changed, who changed it, or
whether a retried request was already applied. It also cannot support an audit
trail or safe client retries.

## Decision

Record every adjustment as an immutable `StockMovement` containing the signed
delta, business type (`RECEIPT`, `SALE`, `ADJUSTMENT`, `RETURN`), actor, reason,
optional idempotency key, resulting quantity, and timestamp. The product update
and movement insert share one transaction. A unique database index on the
idempotency key prevents duplicate application; reusing a key for a different
product returns 409. Products with movements cannot be hard-deleted; archive
them instead. Archived products are hidden from list/search and cannot be
updated or adjusted.

## Consequences

- The ledger is the audit source; correcting a mistake means posting a
  compensating adjustment, not editing history.
- Concurrent retries of the same key may still surface as a 409 at the database
  boundary; clients should treat 409 as “already applied/conflicting”.
- The product quantity remains denormalized as the fast read path.
