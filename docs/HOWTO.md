# HOWTO: Use the inventory system

This guide shows how to add, update, list, search, adjust, archive and remove
products, with runnable command lines.

The system has two front ends over the same data and business rules:

- an interactive **CLI** (`inventory>` prompt) for local, single-user work
- a **REST API** on port 8080 for scripts and other programs

Use the CLI for day-to-day local work. Use the REST API when something else
needs to talk to the inventory. Both share the same database, so a change made
in one is visible in the other.

## 1. Start the system

Build the application once:

```cmd
build-app.cmd
```

### Start the CLI (Windows)

```cmd
run-app.cmd --spring.profiles.active=shell
```

You get an `inventory>` prompt. The commands in sections 3-10 are typed at
that prompt; do not type the `inventory>` part.

### Start the REST API (Windows)

```cmd
run-app.cmd
```

The API listens on `http://localhost:8080`.

### Other platforms

From the repository root, with Java 17+:

```bash
cd sims

# REST API
./mvnw spring-boot:run

# CLI
./mvnw spring-boot:run -Dspring-boot.run.profiles=shell

# Or run the built jar directly
java -jar target/inventory-management-system-1.1.1.jar
java -jar target/inventory-management-system-1.1.1.jar --spring.profiles.active=shell
```

### Docker with PostgreSQL

```bash
docker compose up --build
```

The REST API is at `http://localhost:8080`, backed by PostgreSQL. The Compose
stack uses `admin`/`change-me-admin` and `user`/`change-me-user`. It runs the
API only, not the CLI. Stop it with `docker compose down -v` (the `-v` also
deletes the database volume).

### Default credentials (REST only)

| Username | Password | Role | Can do |
| --- | --- | --- | --- |
| `admin` | `admin` | `ADMIN` | read and write |
| `user` | `user` | `USER` | read only |

These are development defaults. Change them before sharing a deployment
(`INVENTORY_ADMIN_USERNAME`, `INVENTORY_ADMIN_PASSWORD`,
`INVENTORY_USER_USERNAME`, `INVENTORY_USER_PASSWORD`). The CLI is local and is
not protected by these credentials.

Data is stored in an H2 file at `sims/data/inventory.mv.db` when the app is
started with the scripts above (they start in `sims`) or from `sims` directly.
The path is relative to the working directory, so a jar started elsewhere puts
`data/inventory.mv.db` there instead. Only one process can open that file at a
time, so stop the REST API before starting the CLI. To run both front ends at
once, point them at PostgreSQL using the `postgres` profile and the `DB_*`
settings (see the application README).

## 2. Commands at a glance

| Command | What it does | Example |
| --- | --- | --- |
| `add` | Add a new product | `add --name Widget --description "A basic widget" --price 9.99 --quantity 10` |
| `update` | Change an existing product's details | `update --name Widget --price 12.50` |
| `update-quantity` | Set a product's quantity directly | `update-quantity --name Widget --quantity 3` |
| `list` | List active products | `list` |
| `search` | Find products by part of their name | `search --name wid` |
| `adjust-stock` | Add or remove stock and record the movement | `adjust-stock --name Widget --delta 5 --type RECEIPT --reason delivery` |
| `stock-history` | Show a product's stock movements | `stock-history --name Widget --limit 10` |
| `archive` | Retire a product without deleting its data | `archive --name Widget` |
| `unarchive` | Restore an archived product | `unarchive --name Widget` |
| `remove` | Delete a product permanently | `remove --name Widget` |
| `help` | Show available commands | `help` |
| `quit` | Leave the CLI | `quit` |

### How names work in the CLI

CLI commands identify products by **name**, not by id. Matching ignores case
and surrounding spaces, so `widget`, `Widget` and `WIDGET` refer to the same
product. Names are unique, so a second product cannot use a name that differs
only in case.

Quote any value that contains spaces:

```text
add --name "Blue Widget" --description "Limited edition" --price 19.99
```

## 3. Add a product

Required options are `--name` and `--price`. `--quantity` defaults to `0`, and
`--description` is optional.

```text
inventory> add --name Widget --description "A basic widget" --price 9.99 --quantity 10
Added product Widget (id=1)
```

Add a product with no starting stock:

```text
inventory> add --name Gadget --price 24.50
Added product Gadget (id=2)
```

Rules:

- price must be positive and is stored with two decimal places
- quantity must be zero or greater
- name is at most 120 characters; description at most 500
- duplicate names fail with `Could not add product: A product named '...' already exists`

## 4. List and search products

List every active product, sorted by name:

```text
inventory> list
```

Search for part of a name (case-insensitive substring match):

```text
inventory> search --name wid
```

Both commands show a table with `ID`, `NAME`, `DESCRIPTION`, `PRICE` and
`QUANTITY`, and both hide archived products. `list` on an empty inventory
prints `The inventory is empty.`; a search with no match prints
`No products matched '...'`.

## 5. Update a product

`update` takes the **current** name in `--name` and applies only the options
you supply. Omitted options stay unchanged.

Change the price and description:

```text
inventory> update --name Widget --price 12.50 --description "A better widget"
Updated product Widget: Product{id=1, name='Widget', description='A better widget', price=12.50, quantity=10, version=1}
```

Rename a product and change several fields at once:

```text
inventory> update --name Widget --new-name "Widget Pro" --price 14.00 --quantity 8
Updated product Widget Pro: Product{id=1, name='Widget Pro', description='A better widget', price=14.00, quantity=8, version=2}
```

Clear the description by passing a single space. The CLI trims it to an empty
description:

```text
inventory> update --name "Widget Pro" --description " "
Updated product Widget Pro: Product{id=1, name='Widget Pro', description='', price=14.00, quantity=8, version=3}
```

Use a space rather than `--description ""`: an empty value can be dropped by
the shell or by the command parser before it reaches the product.

Set the quantity directly:

```text
inventory> update-quantity --name "Widget Pro" --quantity 3
Updated product Widget Pro: Product{id=1, name='Widget Pro', description='', price=14.00, quantity=3, version=4}
```

`update-quantity` is a shortcut for `update --quantity`, and it accepts `0`.
Calling `update` with no changes prints `No changes supplied.`

To use stock movements instead of setting a number directly, see the next
section.

## 6. Add or remove stock

`adjust-stock` changes the quantity by a delta and appends an entry to the
stock ledger. A positive delta adds stock; a negative delta removes it.

Receive a delivery:

```text
inventory> adjust-stock --name "Widget Pro" --delta 5 --type RECEIPT --reason delivery
Adjusted Widget Pro by 5; quantity is now 8.
```

Record a sale (removing stock):

```text
inventory> adjust-stock --name "Widget Pro" --delta -2 --type SALE --reason "sold at counter"
Adjusted Widget Pro by -2; quantity is now 6.
```

Record a write-off or correction:

```text
inventory> adjust-stock --name "Widget Pro" --delta -1 --type ADJUSTMENT --reason "damaged"
Adjusted Widget Pro by -1; quantity is now 5.
```

Options:

| Option | Meaning |
| --- | --- |
| `--name` | Product name (required) |
| `--delta` | Quantity change (required, non-zero; negative removes) |
| `--type` | `RECEIPT`, `SALE`, `ADJUSTMENT` or `RETURN`; defaults to `ADJUSTMENT` |
| `--reason` | Optional free text, up to 200 characters |
| `--idempotency-key` | Optional key that makes retries safe, up to 100 characters |

Rules:

- the resulting quantity cannot go below zero
- a zero delta is rejected
- archived products cannot be adjusted; unarchive first
- the ledger records the actor as `cli` for CLI adjustments

### Safe retries with an idempotency key

If a command may be retried (for example from a script), give it a unique key.
Retrying the same key for the same product returns the current product without
applying the change twice:

```text
inventory> adjust-stock --name "Widget Pro" --delta 5 --type RECEIPT --reason delivery --idempotency-key receipt-2026-12-02
Adjusted Widget Pro by 5; quantity is now 10.
inventory> adjust-stock --name "Widget Pro" --delta 5 --type RECEIPT --reason delivery --idempotency-key receipt-2026-12-02
Adjusted Widget Pro by 5; quantity is now 10.
```

Reusing a key for a **different** product fails:

```text
Could not adjust stock: Idempotency key 'receipt-2026-12-02' was already used for a different product
```

## 7. View stock history

Show the most recent movements, newest first:

```text
inventory> stock-history --name "Widget Pro" --limit 10
```

Columns are `TIME`, `TYPE`, `DELTA`, `ACTOR`, `REASON` and `QUANTITY AFTER`.
`--limit` defaults to 20 and is capped at 100. A product with no movements
prints `No stock movements for ...`.

## 8. Archive and restore a product

Archiving retires a product without deleting it. It disappears from `list` and
`search`, cannot be updated or adjusted, but keeps its stock history and can
still be found by the REST API by id.

```text
inventory> archive --name "Widget Pro"
Archived product Widget Pro.
inventory> list
The inventory is empty.
```

Restore it:

```text
inventory> unarchive --name "Widget Pro"
Unarchived product Widget Pro.
```

Both commands are safe to repeat and can find an archived product by name.
Archive is the right choice when a product has stock history.

## 9. Remove a product

Delete a product permanently:

```text
inventory> remove --name Gadget
Removed product Gadget.
```

`remove` is rejected when the product has stock movements, because the ledger
is an audit trail:

```text
inventory> remove --name "Widget Pro"
Could not remove product: Product with id 1 has stock movements and cannot be deleted
```

In that case, archive the product instead. Removing an unknown name prints
`Could not remove product: Product with name '...' was not found`.

Deletion cannot be undone.

## 10. Leave the CLI

```text
inventory> quit
```

## 11. Complete example session

```text
inventory> add --name Widget --description "A basic widget" --price 9.99 --quantity 10
Added product Widget (id=1)
inventory> add --name Gadget --price 24.50
Added product Gadget (id=2)
inventory> adjust-stock --name Widget --delta 5 --type RECEIPT --reason delivery --idempotency-key receipt-1
Adjusted Widget by 5; quantity is now 15.
inventory> adjust-stock --name Widget --delta -3 --type SALE --reason "counter sale"
Adjusted Widget by -3; quantity is now 12.
inventory> stock-history --name Widget --limit 10
┌─────────────────────┬─────────┬───────┬───────┬──────────────┬────────────────┐
│TIME                 │TYPE     │DELTA  │ACTOR  │REASON        │QUANTITY AFTER  │
├─────────────────────┼─────────┼───────┼───────┼──────────────┼────────────────┤
│2026-12-02 15:29:35  │SALE     │-3     │cli    │counter sale  │12              │
│2026-12-02 15:29:35  │RECEIPT  │5      │cli    │delivery      │15              │
└─────────────────────┴─────────┴───────┴───────┴──────────────┴────────────────┘
inventory> update --name Widget --price 11.99 --description "Improved widget"
Updated product Widget: Product{id=1, name='Widget', description='Improved widget', price=11.99, quantity=12, version=3}
inventory> update --name Widget --new-name "Widget Pro" --price 14.00 --quantity 8
Updated product Widget Pro: Product{id=1, name='Widget Pro', description='Improved widget', price=14.00, quantity=8, version=4}
inventory> search --name wid
┌────┬────────────┬─────────────────┬───────┬──────────┐
│ID  │NAME        │DESCRIPTION      │PRICE  │QUANTITY  │
├────┼────────────┼─────────────────┼───────┼──────────┤
│1   │Widget Pro  │Improved widget  │14.00  │8         │
└────┴────────────┴─────────────────┴───────┴──────────┘
inventory> update --name "Widget Pro" --description " "
Updated product Widget Pro: Product{id=1, name='Widget Pro', description='', price=14.00, quantity=8, version=5}
inventory> remove --name Gadget
Removed product Gadget.
inventory> remove --name "Widget Pro"
Could not remove product: Product with id 1 has stock movements and cannot be deleted
inventory> archive --name "Widget Pro"
Archived product Widget Pro.
inventory> list
The inventory is empty.
inventory> unarchive --name "Widget Pro"
Unarchived product Widget Pro.
inventory> quit
```

## 12. Use the REST API

Base URL: `http://localhost:8080`. All inventory endpoints are under
`/api/products` and require HTTP Basic authentication. Read requests accept
`user` or `admin`; writes require `admin`.

On Windows, use `curl.exe` in PowerShell so it does not resolve to the
`Invoke-WebRequest` alias. The examples use bash-style single quotes; in
`cmd.exe`, use double quotes around headers and JSON instead.

Windows PowerShell 5.1 can also strip the inner double quotes from JSON passed
to native programs, which causes `400 Malformed JSON request body`. If that
happens, use PowerShell 7+, run the command from `cmd.exe`, or save the JSON to
a file and pass it with `--data-binary "@product.json"`.

### Endpoints

| Method | Path | Role | Purpose |
| --- | --- | --- | --- |
| `POST` | `/api/products` | ADMIN | Add a product |
| `GET` | `/api/products` | USER/ADMIN | List products (paged) |
| `GET` | `/api/products/{id}` | USER/ADMIN | Get one product (returns `ETag`) |
| `PATCH` | `/api/products/{id}` | ADMIN | Partially update a product |
| `DELETE` | `/api/products/{id}` | ADMIN | Remove a product (`409` if it has stock history) |
| `GET` | `/api/products/search?name=...` | USER/ADMIN | Search by name (paged) |
| `POST` | `/api/products/{id}/archive` | ADMIN | Archive a product |
| `POST` | `/api/products/{id}/unarchive` | ADMIN | Restore an archived product |
| `POST` | `/api/products/{id}/stock` | ADMIN | Adjust stock and record a movement |
| `GET` | `/api/products/{id}/movements` | USER/ADMIN | Stock history (paged, newest first) |

Pagination uses `page` (default `0`), `size` (default `50`, maximum `200`) and
`sort` (default `name,asc`). Movement history defaults to 20 per page.

### Add a product

```bash
curl -i -u admin:admin -X POST http://localhost:8080/api/products \
  -H 'Content-Type: application/json' \
  -d '{"name":"Widget","description":"A basic widget","price":9.99,"quantity":10}'
```

Returns `201 Created` with a `Location` header and the product JSON, including
its `id`, `version`, timestamps and `archived` flag.

### List, get and search

```bash
# List, paged and sorted
curl -u user:user 'http://localhost:8080/api/products?page=0&size=10&sort=name,asc'

# Get one product; -i shows the ETag response header
curl -i -u user:user http://localhost:8080/api/products/1

# Search for part of a name
curl -u user:user 'http://localhost:8080/api/products/search?name=wid'
```

### Update a product

`PATCH` applies only the fields in the body. Sending the `If-Match` header from
a previous `GET` makes the update fail with `412 Precondition Failed` if
another change happened in the meantime.

```bash
curl -i -u admin:admin -X PATCH http://localhost:8080/api/products/1 \
  -H 'Content-Type: application/json' \
  -H 'If-Match: "0"' \
  -d '{"quantity":42}'
```

Rename and clear the description:

```bash
curl -i -u admin:admin -X PATCH http://localhost:8080/api/products/1 \
  -H 'Content-Type: application/json' \
  -H 'If-Match: "1"' \
  -d '{"name":"Widget Pro","description":""}'
```

`If-Match` is optional, but supplying it is recommended. The ETag is the
product version (`"0"` after creation, then `"1"`, `"2"`, ...).

### Adjust stock and view history

Positive `delta` adds stock; negative removes it. `type` is one of `RECEIPT`,
`SALE`, `ADJUSTMENT` or `RETURN` and defaults to `ADJUSTMENT`.

```bash
# Add 5 units, with an idempotency key for safe retries
curl -i -u admin:admin -X POST http://localhost:8080/api/products/1/stock \
  -H 'Content-Type: application/json' \
  -d '{"delta":5,"type":"RECEIPT","reason":"delivery","idempotencyKey":"receipt-1"}'

# Remove 3 units
curl -i -u admin:admin -X POST http://localhost:8080/api/products/1/stock \
  -H 'Content-Type: application/json' \
  -d '{"delta":-3,"type":"SALE","reason":"counter sale"}'

# Show the 10 most recent movements
curl -u user:user 'http://localhost:8080/api/products/1/movements?page=0&size=10'
```

The actor is the authenticated username (`admin` or `user`). Retrying the same
`idempotencyKey` for the same product does not apply the delta twice; using it
for a different product returns `409`.

### Archive, restore and remove

```bash
# Archive (retire) - hidden from list/search, history kept
curl -i -u admin:admin -X POST http://localhost:8080/api/products/1/archive

# Restore
curl -i -u admin:admin -X POST http://localhost:8080/api/products/1/unarchive

# Remove permanently; 409 if the product has stock history
curl -i -u admin:admin -X DELETE http://localhost:8080/api/products/1
```

### Errors

Errors are returned as RFC 7807 `application/problem+json` with a `status`,
`title` and `detail`, for example:

```json
{"type":"about:blank","title":"Not Found","status":404,"detail":"Product with id 99 was not found","instance":"/api/products/99"}
```

| Status | Meaning |
| --- | --- |
| `400` | Validation failure, malformed JSON, bad `If-Match`, invalid sort |
| `401` | Missing or bad credentials |
| `403` | Authenticated but not allowed (write without `ADMIN`) |
| `404` | Unknown product |
| `409` | Duplicate name, idempotency-key conflict, delete with stock history |
| `412` | Stale `If-Match` version |
| `415` | Body was not sent as `application/json` |

### Docs and health

- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- OpenAPI schema: `http://localhost:8080/v3/api-docs`
- Health: `http://localhost:8080/actuator/health` (no credentials needed)

## 13. Rules to remember

- **Names are unique.** Comparison ignores case and surrounding spaces.
- **The ledger is an audit trail.** Any product with stock movements cannot be
  deleted; archive it instead.
- **Archived means retired.** Archived products are hidden from `list` and
  `search`, cannot be updated or adjusted, and keep their history. Unarchive to
  make changes again.
- **Stock stays at zero or above.** Adjustments that would make the quantity
  negative fail, as do zero deltas.
- **Prices are positive**, with two decimal places.
- **One writer to the H2 file.** Stop the REST API before starting the CLI, or
  run both against PostgreSQL for concurrent access.

## 14. Reset local data (destructive)

To start with an empty inventory, stop the application, then delete the H2
database file. This assumes the app was started from `sims`; otherwise delete
`data/inventory.mv.db` from the directory where it was started.

```cmd
del sims\data\inventory.mv.db
```

Restart to recreate the schema and an empty inventory. This deletes all products
and stock history.
