# tdb-prasadam-backend

Prasadam (temple food offering) pre-order service. Devotees pre-order prasadam such as Aravana, Appam or Payasam and collect it at a temple counter on a chosen date.

## Stack
- Java 21, Spring Boot 3.5
- H2 in-memory database, schema managed by Flyway migrations
- JUnit 5, Spring Boot Test, MockMvc, AssertJ
- springdoc-openapi for API docs

## Project layout
```
com.example.app
├── Application.java
├── config/       Clock bean and other configuration
├── controller/   REST controllers
├── service/      business rules and transactions
├── repository/   Spring Data JPA repositories
├── entity/       JPA entities and enums
├── dto/          request and response records
├── mapper/       entity to DTO mapping
└── exception/    ApiError and GlobalExceptionHandler
```

## Run the app
```bash
./mvnw spring-boot:run
```
On Windows use `mvnw.cmd spring-boot:run`. The app listens on http://localhost:8080.
Swagger UI: http://localhost:8080/swagger-ui.html

## Run the tests
```bash
./mvnw test
```
CI runs `./mvnw verify` on every pull request and on pushes to `main`.

## Configuration
| Property | Default | Meaning |
|---|---|---|
| `app.time-zone` | `Asia/Kolkata` | Zone used for business days (collection dates, daily reports) |

## Error format
Every error response uses the same JSON body:
```json
{
  "timestamp": "2026-12-22T10:15:30.123+05:30",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/orders",
  "fieldErrors": [{ "field": "items[0].quantity", "message": "must be greater than or equal to 1" }]
}
```

## API
Endpoints are also documented in Swagger UI. Temples are seeded by migration: `1` Sabarimala, `2` Guruvayur.

### Items and orders (P1)
| Method | Path | Result |
|---|---|---|
| POST | `/api/temples/{templeId}/items` | 201 item, 400 invalid, 404 unknown temple, 409 duplicate name |
| GET | `/api/temples/{templeId}/items` | 200 items sorted by name |
| PUT | `/api/items/{id}` | 200 item (name, price, active), 404, 409 |
| POST | `/api/orders` | 201 order with server-computed total, 400 invalid or past date, 404 unknown temple/item, 409 inactive item |
| GET | `/api/orders/{id}` | 200 order, 404 |

```bash
curl -s -X POST localhost:8080/api/temples/1/items -H 'Content-Type: application/json' \
  -d '{"name":"Aravana","price":100.00,"active":true}'
curl -s -X POST localhost:8080/api/temples/1/items -H 'Content-Type: application/json' \
  -d '{"name":"Appam","price":50.00,"active":true}'
curl -s -X POST localhost:8080/api/orders -H 'Content-Type: application/json' \
  -d '{"templeId":1,"devoteeName":"Ramesh","phone":"9876543210","counter":"PAMBA",
       "collectionDate":"2026-12-31","items":[{"itemId":1,"quantity":2},{"itemId":2,"quantity":1}]}'
```
Counters: `PAMBA`, `SANNIDHANAM`, `NILAKKAL`. Phone: 10-digit Indian mobile number.

### Order search (P2)
| Method | Path | Result |
|---|---|---|
| GET | `/api/temples/{templeId}/orders` | 200 page of orders, 400 invalid parameter, 404 unknown temple |

Query parameters (all optional): `collectionDate` (`YYYY-MM-DD`), `status` (`PLACED`, `CANCELLED`), `phone` (10 digits),
`page` (1-based, default 1), `size` (1–100, default 20), `asOf` (snapshot id from a previous response).
Results are always sorted newest first (`placedAt desc, id desc`). Every response returns `asOf`, the highest order id
at the time of the first request. Pass it back when fetching the next pages, so orders placed in between can't shift rows
between pages.

```bash
curl -s "localhost:8080/api/temples/1/orders?phone=9876543210"
curl -s "localhost:8080/api/temples/1/orders?collectionDate=2026-12-31&status=PLACED&page=1&size=20"
curl -s "localhost:8080/api/temples/1/orders?collectionDate=2026-12-31&status=PLACED&page=2&size=20&asOf=1234"
```
Response: `{ "items": [...], "page": 2, "size": 20, "totalElements": 45, "totalPages": 3, "asOf": 1234 }`

### Daily limits (P3)
Items accept an optional `dailyLimit` (a positive integer; omit it or send `null` for no limit) on create and update.
An order is rejected with **409** if it would take any item over its limit for that **collection date**. Cancelled orders
don't count. The limit holds under simultaneous online and counter orders: the order transaction locks the item rows
(`SELECT … FOR UPDATE`, in ascending id order) before summing what has already been ordered for that temple and day.
If an order can't get the lock within H2's 10 s `LOCK_TIMEOUT`, it gets **503** "Too many simultaneous orders, please retry".

```bash
curl -s -X PUT localhost:8080/api/items/1 -H 'Content-Type: application/json'   -d '{"name":"Aravana","price":100.00,"active":true,"dailyLimit":500}'
```
Rejection example: `{"status":409,"error":"Conflict","message":"Daily limit reached for 'Aravana' on 2026-12-31: 1 of 5 left",...}`

### Cancellation and daily collection (P4)
| Method | Path | Result |
|---|---|---|
| POST | `/api/orders/{id}/cancel` | 200 order with `status: CANCELLED`, 404 unknown, 409 already cancelled or collection date passed |
| GET | `/api/temples/{templeId}/reports/daily-collection?date=YYYY-MM-DD` | 200 report, 400 missing/invalid date, 404 unknown temple |

- A cancelled order frees its daily limit immediately: limits only count orders that are not cancelled.
- Orders can be cancelled up to and including their collection date (IST), never afterwards, so a day finance has reconciled can't change later.
- Report rows show the item name and amount as they were at order time, so renaming or repricing an item never changes a past report.
- The report covers orders **placed** on that date in Indian Standard Time (`app.time-zone`, `[00:00 IST, next day 00:00 IST)`),
  excluding cancelled orders. Each item row has the quantity sold, the number of orders and the amount. `totalAmount` is the
  sum of the item amounts, exact to the paisa (two decimals).

```bash
curl -s -X POST localhost:8080/api/orders/1/cancel
curl -s "localhost:8080/api/temples/1/reports/daily-collection?date=2026-12-22"
```
```json
{"templeId":1,"date":"2026-12-22","timeZone":"Asia/Kolkata","totalAmount":250.00,
 "items":[{"itemId":2,"itemName":"Appam","quantity":1,"orderCount":1,"amount":50.00},
          {"itemId":1,"itemName":"Aravana","quantity":2,"orderCount":1,"amount":200.00}]}
```

## Pull requests
| Problem | PR |
|---|---|
| P1 – Items and Orders API | [#5](https://github.com/eaiswarya/tdb-prasadam-backend/pull/5) |
| P2 – Order Search | [#6](https://github.com/eaiswarya/tdb-prasadam-backend/pull/6) |
| P3 – Daily Limits | [#7](https://github.com/eaiswarya/tdb-prasadam-backend/pull/7) |
| P4 – Cancellation and Daily Collection | [#8](https://github.com/eaiswarya/tdb-prasadam-backend/pull/8) |
