# Deepak Caterers – API

Spring Boot backend for the Deepak Caterers menu / PDF / inventory app.
The React frontend lives in [`caterers-web`](https://github.com/NavinGelot/caterers-web).

| | |
|---|---|
| Java | 21 |
| Spring Boot | 4.2 |
| Database | PostgreSQL 16 (Flyway migrations) |
| Auth | Username **or** mobile + password → JWT (HS256). No roles. |
| Build | Gradle 8.14 (wrapper included – no Gradle install needed) |
| Boilerplate | Lombok (`@Getter`, `@RequiredArgsConstructor`, `@Slf4j`; no `@Data` on entities) |

Project status and next steps: [docs/CHECKLIST.md](docs/CHECKLIST.md). Live setup (server, deploys, backup): [docs/OPERATIONS.md](docs/OPERATIONS.md). How things are built: [docs/IMPLEMENTATION_NOTES.md](docs/IMPLEMENTATION_NOTES.md).

## Run locally

**1. Start the database and the PDF service** (needs Docker):

```bash
docker compose up -d
```

This starts PostgreSQL and **Gotenberg** (port 3000), which prints the menu pages to PDF with
Chromium so Gujarati and Hindi letters come out right. Without it everything works except
"Download PDF" (it answers 503 `PDF_SERVICE_UNAVAILABLE`). Other address: `APP_GOTENBERG_URL`.

No Docker? Install PostgreSQL 16 and create the database once:

```bash
sudo -u postgres psql -c "create user caterers password 'caterers';" -c "create database caterers owner caterers;"
```

**2. Start the API:**

```bash
./gradlew bootRun
```

It runs on http://localhost:8080 with the `dev` profile. On the very first start it creates a login:

- username: `admin`
- password: `admin123`

**3. Connect the React app:** in `caterers-web/.env.development` set `VITE_MOCK_AUTH=false`, then
`npm run dev`. Vite forwards `/api` to `localhost:8080`, so no CORS setup is needed.

**IDE:** IntelliJ IDEA supports Lombok out of the box. If you see red errors on getters, enable
*Settings → Build → Compiler → Annotation Processors → Enable annotation processing*.

## Useful URLs (dev)

| What | URL |
|---|---|
| Health | http://localhost:8080/api/actuator/health |
| Swagger UI | http://localhost:8080/api/swagger-ui.html |
| OpenAPI JSON | http://localhost:8080/api/docs |

## API so far

| Method | Path | Auth | Body / result |
|---|---|---|---|
| `POST` | `/api/v1/auth/login` | public | `{ "username", "password" }` → `{ "token", "name", "expiresAt" }` · 401 on wrong details |
| `GET` | `/api/v1/auth/me` | Bearer token | `{ "id", "username", "name" }` |
| `GET` | `/api/actuator/health` | public | `{ "status": "UP" }` |

| `POST` | `/api/v1/orders/{id}/pdf?lang=gu\|hi\|en` | Bearer token | the customer PDF (3 fixed pages + menu + 2 fixed pages), kept in the history |
| `GET` | `/api/v1/orders/{id}/pdfs` | Bearer token | PDFs made for the order, newest first |
| `GET` | `/api/v1/orders/{id}/pdfs/{pdfId}` | Bearer token | one of them again, exactly as it was |

Full list: Swagger UI (dev).

Errors are [problem+json](https://www.rfc-editor.org/rfc/rfc9457), e.g.
`{ "status": 401, "title": "Unauthorized", "detail": "Invalid username or password" }`.

## Tests

```bash
./gradlew test
```

Tests use a **real PostgreSQL 16** that starts automatically (embedded, no Docker needed; the
binaries are downloaded once). To use an existing database instead:

```bash
TEST_DB_URL=jdbc:postgresql://localhost:5432/caterers_test TEST_DB_USERNAME=caterers TEST_DB_PASSWORD=caterers ./gradlew test
```

## Build the server jar

```bash
./gradlew build          # runs the tests too
# -> build/libs/deepak-caterers-api-0.1.0-SNAPSHOT.jar
```

## Configuration

| Profile | Used when | Secrets |
|---|---|---|
| `dev` (default) | your laptop | safe built-in defaults |
| `prod` | EC2 Docker (`SPRING_PROFILES_ACTIVE=prod`) | **all from environment**, app refuses to start if any is missing |

Production runs in Docker on EC2 and deploys on every push to `main`: see [deploy/README.md](deploy/README.md).
Production variables are listed in [`deploy/.env.example`](deploy/.env.example).
`APP_CORS_ALLOWED_ORIGINS` lists the website(s) allowed to call the API (the site is on Cloudflare, the API on `api.` – different domains).

## Project layout

```
src/main/java/com/deepakcaterers/api/
  auth/ user/ config/ common/      login, users, security, errors
  menu/                            categories, dishes, function types, times of day
  order/ template/                 orders (menus) and menu templates
  pdf/                             menu PDF, constant pages, kitchen sheet, purchase list
  inventory/ recipe/ requirement/  raw materials, recipes, quantity & cost calculation
  report/ transliteration/         dashboard numbers, English → Gujarati/Hindi
src/main/resources/
  application*.yml, db/migration/ (Flyway V1…V12), pdf/ (HTML templates, fonts, constant pages)
```

Details per feature: [docs/IMPLEMENTATION_NOTES.md](docs/IMPLEMENTATION_NOTES.md).
