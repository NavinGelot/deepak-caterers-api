# Implementation Notes

How things are built and why, per chunk. Read this before changing code in a new thread.
Status of chunks: [CHECKLIST.md](CHECKLIST.md). Live setup: [OPERATIONS.md](OPERATIONS.md). Requirements: project doc *Deepak_Caterers_Requirements.md*.

---

## 0. Overview

| | |
|---|---|
| API repo | `deepak-caterers-api`, branch `main` – Spring Boot 4.2, Java 21, Gradle (Groovy), Lombok, Hibernate 7, Jackson 3 (`tools.jackson`), Flyway, PostgreSQL 16 |
| Web repo | `caterers-web`, branch `master` – React 19, TypeScript, Vite 8, Tailwind v4, TanStack Query 5, React Router 7, i18next, dnd-kit |
| PDF | Gotenberg 8 (headless Chromium) + PDFBox 3 |
| Users | 1–2 people, **no roles**: every logged-in user can do everything |

### Working conventions
- One PR per feature in each repo (API + web paired, merged together). Branch fresh from latest `main` / `master`.
- Every API change has an integration test; web changes pass `npx tsc -b`, `npx eslint src`, `npm run build`.
- UI text always in **3 languages** (`src/i18n/locales/en.json`, `gu.json`, `hi.json`); plurals use `_one` / `_other`.
- Error codes: the API returns ProblemDetail with a `code` (e.g. `NAME_TAKEN`); the web maps it to `errors.<CODE>` in the locale files.

### API conventions
- Package per feature: `auth`, `user`, `menu/*`, `order`, `template`, `pdf`, `inventory`, `recipe`, `requirement`, `report`, `transliteration`, `common`, `config`.
- Errors: throw `ApiException.badRequest/notFound/conflict(code, message)`; `GlobalExceptionHandler` turns them into ProblemDetail.
  Do **not** use `@Validated` on controllers with `@RequestParam` constraints – it throws an unhandled ConstraintViolation; check manually.
- DTOs are Java records in a `*Dtos` class. 3-language names: `Names(gu, hi, en)`; entities use `LocalizedName` (`name_gu`, `name_hi`, `name_en` columns). Gujarati is required, Hindi/English optional.
- Time: inject `Clock` (UTC). "Today" in India = `LocalDate.now(clock.withZone(ZoneId.of("Asia/Kolkata")))`.
- Numbers to the UI: keep `BigDecimal.setScale(...)`; `stripTrailingZeros()` gives `1E+1` in JSON.
- Database changes only through new Flyway files `V<n>__name.sql` (never edit an old one).

### Web conventions
- `src/api/*.ts`: one file per area with types + TanStack Query hooks. `src/api/client.ts` = axios with JWT.
- `src/features/builder/*` = Menu Builder area (`/app/...`, maroon theme); `src/features/admin/*` = Admin area (`/admin/...`, navy theme). Routes in `src/routes.tsx`, nav in `src/layouts/*Layout.tsx`.
- Shared: `components/ui/*` (Button, Card, Modal, ConfirmDialog, PageHeader, Switch, TextField), `TranslatedField`, `FillFromEnglish`, `lib/names.ts` (`pickName`, `pickNames`), `lib/quantity.ts`, `lib/apiError.ts`.
- ESLint (React compiler rules): don't reassign variables after render, functions named `use*` are treated as hooks, no `_`-prefixed unused vars, component files export only components. The repo has **no Prettier** – don't run it.
- Unsaved changes: `useBlocker` from react-router (order editor, template editor, recipe editor).
- Mobile: no sideways scrolling, 16 px inputs; hide less important table columns with `hidden sm:table-cell`.

### Testing
- API: `gradle test` uses embedded PostgreSQL (zonky). Or set `TEST_DB_URL` (+ `TEST_DB_USERNAME/PASSWORD`) to use a real database; run with `--max-workers=1`.
- The test database is **shared between test classes**: use unique names (random suffix) and, for totals, compare "before vs after" (see `ReportApiTest`).
- Test profile disables transliteration; PDF tests mock `HtmlToPdf`.
- Local run: `docker compose up -d` (PostgreSQL + Gotenberg on port 3000). Without Gotenberg, PDF endpoints return 503 `PDF_SERVICE_UNAVAILABLE`.

---

## Chunk 1 – Foundation & theme

- Login: `POST /api/v1/auth/login` (username **or** mobile + password) → JWT; `GET /auth/me`, `PUT /auth/me/password`.
- `FirstUserInitializer` creates the first user from `app.bootstrap.*` when the table is empty.
- Profiles: `dev` (safe defaults), `prod` (all secrets from environment, see `deploy/.env.example`).
- Web: `AuthContext`, `RequireAuth`, `tokenStore`; `TopBar` with language switcher and Menu Builder ↔ Admin switch.
- Colours are Tailwind role tokens (`brand`, `brand-strong`, `brand-soft`, `surface`, `page`, `label`, `muted`, …); Admin layout swaps them to navy.
- Fonts: Hind Vadodara (gu), Hind (hi), Poppins (en).

## Chunk 2 – Menu master data

- Migrations V1–V4: users (soft delete, `delete_locked`), categories, function types, times of day, items (dishes).
- Endpoints: `/users` (incl. `/{id}/password`, `/{id}/delete-lock`), `/categories`, `/function-types`, `/times-of-day`, `/items`. Lookups share a `LookupEntity` base with `sort_order` and `PUT /order`.
- User rules: can't delete yourself or a protected user; at least one active user stays.
- Dish search matches all 3 languages. `name_gu` is unique (case-insensitive).
- **Transliteration** (`transliteration` package): `GET /api/v1/transliterate?text=&lang=gu|hi` proxies Google Input Tools word by word, LRU cache 5000, timeout configurable (`app.transliteration.*`). Dish form auto-fills Gujarati/Hindi from English (`TranslatedField`, never overwrites manual edits); categories/function types use a "Fill from English" button.
- V11 seeded 283 dishes from the printed menu card (main categories only) + a Soup category.

## Chunk 3 – Menu Builder

- Tables (V5): `menu_order` → `menu_function` → `menu_section` (category heading, nullable = no heading) → `menu_line` (dish).
  Names of dishes/categories/types/times are **copied onto the order** so renaming later doesn't change sent menus.
- Order numbers `DC-<year>-<seq>` from `menu_order_no_seq`. Optimistic locking: send `version`, else 409 `ORDER_CHANGED`.
- Status: DRAFT → QUOTED → CONFIRMED → COMPLETED, or CANCELLED. Only Draft/Cancelled can be deleted.
- V6: party name / locality / venue also in `_gu` / `_hi`.
- Lines: `live`, `choiceWithPrevious` (prints "A / B" on one line), `note`. Validation: every function needs a dish (`FUNCTION_NEEDS_DISH`).
- Orders list: search, status, `from`/`to` date filter.
- **Templates** (V7, `template` package): saved sections of dishes, applied to a function then editable (`TemplateDialogs.tsx`, shared `SectionsEditor.tsx`).
- `MenuUsageRepository`: blocks deleting a dish/category used in orders or templates.
- Web editor: `OrderEditorPage` + `editor/*` (reducer in `draft.ts`), dnd-kit ordering, live preview (`preview/*`) uses the same layout rules as the PDF.

## Chunk 4 – PDF

- Final PDF = **constant front pages + menu pages (chosen language) + constant back pages**, merged with PDFBox.
- Menu pages: `resources/pdf/menu.html` (frame: SVG scallops, side lines, footer; JS paginator). Order JSON is injected at `/*__MENU_DATA__*/null` (with `</` escaped). Gotenberg waits for `window.menuReady === true`.
- Layout rules: two columns, repeat category heading on the next page, keep short lists (≤ 8) together, no heading alone at the bottom.
- Fonts are embedded woff2 (`resources/pdf/fonts/`, @fontsource, OFL) and all loaded before layout – Chromium shapes Gujarati/Hindi correctly.
- `PdfLanguage` (GU/HI/EN) holds the words: date prefix, "persons", "live", invocation.
- `GotenbergClient` (`app.pdf.gotenberg-url`, timeout 30 s), A4 8.27 × 11.69 in, margins 0.
- Constant pages (V8, `constant_page_set`): one active FRONT and one active BACK; upload must be A4, ≤ 20 pages, not protected. Seeded from `front.pdf` / `back.pdf` in resources. Thumbnails: `/constant-pages/{id}/pages/{n}.png`.
- Generated PDFs (`generated_pdf`) store **only the menu pages** + ids of the constant sets used, so old PDFs re-download exactly even after constant pages change. File name `DeepakCaterers_<Party>_<dd-MM-yyyy>_<lang>.pdf`.
- Endpoints under `/api/v1/orders/{orderId}`: `POST /pdf?lang=`, `GET /pdfs`, `GET /pdfs/{pdfId}`.

## Chunk 5 – Raw materials, recipes, calculator

- V10: `unit` (16), `material_group` (13), `supplier`, `product` (111 seeded), `product_rate` (rate history by `effective_from`).
- Units: base kg / L / pc / bunch / btl / cyl / pkt; g, qtl, ml, dz convert to a base unit; **packs** (tin, bag, box, crate, can) have a size set per product (pack and size both set or both empty).
- V12: `recipe` (one per dish, `batch_persons`, notes) and `recipe_line` (product, qty, unit, wastage 0–100 %, `fixed`). Saving empty lines deletes the recipe.
- **Calculation** (`RequirementService`), per function then summed:
  `qty = line qty × unit factor × (persons / batch_persons unless fixed) × (1 + wastage %)`
  - Rate = latest rate on or before the function date (else the earliest rate). Cost = qty × rate.
  - Packs = ceil(qty / pack size).
  - Both dishes of an "A / B" choice are counted. **No consumption-factor reduction** (always full quantity).
  - Result also lists dishes without recipe and materials without rate.
- Endpoints: `/units`, `/material-groups`, `/suppliers`, `/products` (+ `/{id}/rates`), `GET/PUT /items/{itemId}/recipe`, `GET /recipes`, `GET /orders/{id}/requirements`.
- **Suppliers are hidden** (owner doesn't need them): no page, field or column on the website, not on the purchase list PDF. The table, `product.supplier_id` and `/suppliers` stay; the website sends a saved `supplierId` back unchanged.
- Kitchen sheet PDF: `GET /orders/{id}/kitchen-sheet?lang=gu` (`kitchen.html`, Gujarati default; below 1 kg/L shown in g/ml).
- Web: `admin/inventory/*`, `admin/items/RecipeEditorPage.tsx`, `builder/MaterialsPage.tsx`.
- Hand-checked example in `RequirementApiTest` javadoc – keep it passing when touching the calculator.

## Chunk 6 – Purchase list (stock dropped)

- Decision: **no stock keeping** (no stock in/out, no low-stock alerts, no actual consumption).
- `GET /orders/{id}/purchase-list?lang=gu&prices=true|false` → PDF (`purchase.html`), grouped by material group, quantity, packs; with prices adds rate, cost and total (Indian digit grouping).
- Web: buttons on the Raw materials page; language buttons apply to both downloads.

## Chunk 7 – Reports (kept simple)

- `GET /api/v1/reports/dashboard?year=` (`report` package, plain SQL with `JdbcClient`, no migration).
  - Cards: functions & persons next 7 / 30 days; orders waiting (Draft/Quoted) and confirmed, with a function from today on.
  - Upcoming: functions in the next 30 days.
  - Month by month (by function date) and top 10 dishes (number of functions served at) for the year.
  - Cancelled orders never counted. `BAD_YEAR` outside 2000–2100.
- Web: `builder/ReportsPage.tsx` (tab "Reports"), no chart library – bars are plain divs.

## Chunk 8 – Go-live (live since 12-12-2026)

Running system, server, DNS, backups, costs and known problems: **[OPERATIONS.md](OPERATIONS.md)**. Summary of the code side:

The plan changed from requirements §6.3 (S3 + CloudFront) to a cheaper, simpler one:

| URL | Serves | Hosted on |
|---|---|---|
| `https://deepakcaterers.site` (+ `www`) | React | Cloudflare Workers Static Assets (`caterers-web/wrangler.jsonc`) |
| `https://api.deepakcaterers.site/api/...` | Spring Boot | EC2 t3.small (x86), Ubuntu, Docker Compose |

- Domain bought at Spaceship, DNS on Cloudflare. `api` = CNAME → `deepak-caterers.duckdns.org` (DNS only); the server
  updates DuckDNS itself because its IP changes on every start (no Elastic IP).
- Server is stopped 11 PM – 7 AM IST by EventBridge Scheduler. Containers have `restart: unless-stopped`.
- `deploy/docker-compose.yml`: `caddy` (80/443, automatic Let's Encrypt), `backend` (GHCR image), `db` (PostgreSQL 16, volume
  `pgdata`), `gotenberg`. Only Caddy has ports. Secrets in `~/caterers/.env` on the server.
- **Different domains → CORS**: `app.cors.allowed-origins` (`APP_CORS_ALLOWED_ORIGINS`), exposes `Content-Disposition` so
  downloads keep their file name (`CorsTest`). Web uses `VITE_API_URL` from `.env.production`.
- **GitHub Actions**:
  - API (`.github/workflows/deploy.yml`, push to `main`): gradle build + tests on GitHub → image
    `ghcr.io/navingelot/deepak-caterers-api:<sha>` + `latest` → SSH → `docker compose pull/up` → wait for `/api/actuator/health`.
    The server logs in to GHCR with the run's own short-lived token. Secrets: `SSH_HOST`, `SSH_USER`, `SSH_PRIVATE_KEY`,
    `SSH_KNOWN_HOSTS`. Fails with a clear message when the server is off at night.
  - Web (`caterers-web/.github/workflows/deploy.yml`, push to `master`): eslint, build, `wrangler deploy`.
    Secrets: `CLOUDFLARE_API_TOKEN`, `CLOUDFLARE_ACCOUNT_ID`.
- At night the site loads but the API doesn't answer; login shows "server works 7 AM – 11 PM" (`errors.NETWORK`).
- Step-by-step setup: [deploy/README.md](../deploy/README.md).
- Backup: `deploy/backup.sh` (cron 16:30 UTC = 10 PM IST) → `pg_dump -Fc` → `rclone` to `gdrive:DeepakCaterers/backups`
  (scope `drive.file`): one file `caterers_latest.dump` on Drive (upload as `.new`, then swap), 2 newest dated copies locally. Restore with `pg_restore --clean --if-exists` (deploy/README.md). The AWS Free plan ends after 6 months – move to
  the Paid plan (or export data) before then.

## Landing page & inquiries (after go-live)

- Public page `/` on the website (Photo wall design) with an inquiry form: name (optional), mobile, "What is it for?".
- Public API, **no login** (`SecurityConfig` permits exactly these two): `GET /api/v1/public/function-types` (visible function
  types, names only) and `POST /api/v1/public/inquiries`. Package `inquiry`, table `inquiry` (V13).
  - Mobile is stored as 10 digits (+91, 0, spaces and Gujarati / Hindi digits are accepted): `BAD_MOBILE`.
  - Spam limit in memory (`InquiryLimiter`): 10 per address and hour, 200 per day in total: 429 `TOO_MANY_INQUIRIES`.
  - The occasion's names are copied to the inquiry, so renaming or deleting a function type doesn't change it.
- After login: `GET /api/v1/inquiries?status=`, `GET /inquiries/new-count`, `PUT /inquiries/{id}/status` (NEW / CALLED), `DELETE`.
- Web: `features/landing/LandingPage.tsx`, `features/builder/InquiriesPage.tsx` (tab next to Orders, with the number of new ones).
  Public calls use `publicApi` (no token), so an expired login can't break the form. When the server is off at night the form
  asks the visitor to call.
