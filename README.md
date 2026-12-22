# Query Builder

A Spring Boot web application (**QueryBuilder Studio**) that turns natural-language requests into SQL using OpenRouter / OpenAI and Spring AI, and safely executes read-only queries against a live relational database.

Given a plain-English request, the service first identifies relevant database tables, builds a focused schema context (introspected from the live database and enriched with `table-schemas.json`), generates a read-only SQL query (with automatic offline fallback if OpenAI is unavailable or unconfigured), validates it for safety, and returns both the generated SQL and live query results.

### Home Page
<img width="800" height="400" alt="Screenshot 2026-12-17 231606" src="https://github.com/user-attachments/assets/3cdb0f91-6c95-422d-b911-a860a45f1baa" />
<img width="800" height="400" alt="Screenshot 2026-12-17 232226" src="https://github.com/user-attachments/assets/e7d58929-8726-4ee1-af2e-e5afab606110" />

### H2 Console
<img width="800" height="400" alt="Screenshot 2026-12-17 233414" src="https://github.com/user-attachments/assets/5d60b20f-62c6-4182-98f4-b06d7bdec607" />


## Features

- **Text-to-SQL** generation from natural-language input (`POST /v1/query/generate`)
- **Two-stage prompting** — identify relevant tables first, then generate SQL using only those tables' schemas
- **Live Relational Database & Query Execution** — JPA entities (`users`, `orders`, `products`, `order_items`), Spring Data repositories, startup sample data seeding (`DataSeeder`), and read-only `JdbcTemplate` execution returning actual rows and columns
- **SQL Safety Guardrails** — blocks non-`SELECT` statements, DML/DDL keywords (`DROP`, `DELETE`, `UPDATE`, `INSERT`, `ALTER`, etc.), and stacked multi-statement queries
- **Offline Demo Fallback** — automatically switches to a deterministic rule-based SQL generator (`OfflineSqlFallbackService`) when `OPENAI_API_KEY` is unset or OpenAI is unreachable
- **Multi-Database Support** — runs out of the box with embedded H2 (including `/h2-console`), with ready-to-use `mysql` and `postgres` Spring profiles
- **Global Exception Handling & Validation** — structured JSON error payloads (`400`, `422`, `500`)

## Tech Stack

- **Java 17**
- **Spring Boot 3.5.10** (`spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`)
- **Spring AI 1.1.2** (`spring-ai-starter-model-openai`)
- **Databases**: H2 (default embedded), MySQL, PostgreSQL
- **Lombok**
- **Maven** (wrapper included)

## Configuration

| Environment variable | Description | Default |
|----------------------|-------------|---------|
| `OPENAI_API_KEY` | OpenAI API key (optional; uses offline fallback if unset) | `demo-key` |
| `OPENROUTER_API_KEY` | OpenRouter API key when using the `openrouter` profile | `demo-key` |
| `OPENROUTER_MODEL` | OpenRouter model ID when using the `openrouter` profile | `nvidia/nemotron-3.5-lightning:free` |
| `SPRING_PROFILES_ACTIVE` | Optional profiles: `openrouter`, `mysql`, `postgres` | H2 embedded |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | External DB credentials when using `mysql` or `postgres` profile | — |

### Build & Run

```bash
./mvnw clean test
./mvnw spring-boot:run
```

Run with OpenRouter:

```bash
OPENROUTER_API_KEY=sk-or-v1-your-key ./mvnw spring-boot:run -Dspring-boot.run.profiles=openrouter
```

Run with MySQL or PostgreSQL:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=mysql
# or
./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres
```

The application starts on port **8080**.
- **Web Studio UI**: `http://localhost:8080/` (interactive prompt composer, live schema explorer, SQL highlighter, query history, CSV export)
- **H2 Database Console**: `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:mem:querybuilder`, user: `sa`, password: empty)

## API Endpoints

### 1. Generate & Execute SQL

`POST /v1/query/generate` — supports both `application/json` and `text/plain`.

```bash
curl -X POST http://localhost:8080/v1/query/generate \
  -H "Content-Type: application/json" \
  -d '{"query": "Get all active users who made purchases in the last 30 days", "execute": true}'
```

Plain-text requests are also supported:

```bash
curl -X POST http://localhost:8080/v1/query/generate \
  -H "Content-Type: text/plain" \
  -d "List electronics products"
```

### 2. Inspect Live Database Schemas

`GET /v1/schema/tables` — returns all introspected tables, columns, primary keys, and foreign keys.  
`GET /v1/schema/tables/{tableName}` — returns metadata for a single table.

### 3. Backend Diagnostics Status

`GET /v1/query/status` — reports application health, whether live OpenAI is configured, active mode, and available table count.

## Project Structure

```
src/main/java/com/querybuilder/app/
├── QueryBuilderApplication.java
├── config/
│   └── DataSeeder.java                       # Seeds users, products, orders, order_items
├── controller/
│   ├── QueryController.java                  # /v1/query/generate, /v1/query/status
│   └── SchemaController.java                 # /v1/schema/tables
├── entity/                                   # JPA entities (User, Order, Product, OrderItem)
├── repository/                               # Spring Data JPA repositories
├── exception/                                # GlobalExceptionHandler & UnsafeSqlException
├── models/                                   # Request/response DTOs & schema records
└── service/
    ├── QueryService.java                     # Orchestrates generation + execution
    ├── SchemaService.java                    # Live JDBC introspection + JSON descriptions
    ├── QueryExecutionService.java            # Read-only SQL validation & JdbcTemplate execution
    └── helper/
        ├── QueryServiceHelper.java           # Spring AI ChatClient + fallback orchestration
        └── OfflineSqlFallbackService.java    # Deterministic offline SQL generator
```

## License

Licensed under the GNU General Public License v3.0 (GPL-3.0) — see [LICENSE](LICENSE).
