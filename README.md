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
Endpoints are documented per problem below and in Swagger UI.

## Pull requests
| Problem | PR |
|---|---|
| P1 – Items and Orders API | _pending_ |
| P2 – Order Search | _pending_ |
| P3 – Daily Limits | _pending_ |
| P4 – Cancellation and Daily Collection | _pending_ |
