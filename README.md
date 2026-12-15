# AIKE CRM Community

[中文说明](README.zh-CN.md) · [Architecture](docs/ARCHITECTURE.md) · [Changelog](CHANGELOG.md) · [Contributing](CONTRIBUTING.md)

AIKE CRM Community is an open-source customer, project, quotation and payment workspace for small engineering, design and manufacturing service teams. It is extracted from a working internal CRM and cleaned for public use with synthetic demo data.

> This is a community source release, not a hosted SaaS product. It includes no real customer data, production credentials or internal deployment configuration.

## Case study / 案例文档

How AIKE moved from industrial CAD/CAM and local software work to a multi-agent engineering workflow, and how these two community releases were prepared:

- [English case study](docs/case-study/CASE-STUDY.md)
- [中文案例](docs/case-study/CASE-STUDY.zh-CN.md)
- [Six-month maintenance roadmap](docs/case-study/MAINTENANCE-ROADMAP.md)

## Features

- **Customer management**: domestic customer records plus an overseas B2B pipeline with stages, duplicate checks, timeline events and merge audit.
- **Project management**: project records linked to customers, design-delivery stages and contract metadata.
- **Quotation management**: line items, revisions, version confirmation and payment-plan records.
- **Payment management**: payment records linked to customers, projects and quotations, with status and method tracking.
- **Dashboard**: customer/project/quotation/payment totals, follow-up reminders and delivery overview.
- **Users and roles**: admin/employee roles, account creation, role changes, status changes and password reset.
- **Email integration**: provider seam with a Gmail OAuth metadata-review workflow and a local mock provider. The default demo runs in mock mode and never contacts Google.
- **Supporting modules**: follow-up records, products, samples and design-delivery boards.

### Email integration scope

The community release ships the existing **Gmail metadata-review integration** and a **mock provider** for local demos. A generic SMTP/IMAP/Outlook provider is not bundled in this release; the provider interface is the extension point for adding one. No email is sent by the demo, and no Gmail token is included.

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.4.5, Spring Security + JWT, MyBatis-Plus 3.5.9 |
| Frontend | Vue 3, Vite, Pinia, Vue Router, Element Plus, Axios |
| Database | MySQL 8.0, InnoDB, `utf8mb4` |
| Tests | JUnit 5 / Mockito (backend), Maven Surefire |

## Requirements

- Java 21 (JDK)
- Maven 3.9+ (or Maven Wrapper if added by your environment)
- Node.js 20+ and npm
- MySQL 8.0

## Quick start

### 1. Create and seed the demo database

The demo database is deliberately named with `_test` to satisfy the Gmail safety guard.

```bash
mysql -h 127.0.0.1 -u root -p < sql/00-create-database.sql
mysql -h 127.0.0.1 -u root -p --default-character-set=utf8mb4 aike_crm_open_test < sql/schema.sql
mysql -h 127.0.0.1 -u root -p --default-character-set=utf8mb4 aike_crm_open_test < sql/demo-data.sql
```

Optional Docker path for the database only:

```bash
docker compose up -d mysql
```

The Compose file uses the same synthetic schema and demo data. Docker is not required if MySQL 8 is already installed.

### 2. Configure backend

Copy `.env.example` to `.env` (or export equivalent variables). At minimum set `DB_PASSWORD` and a long random `JWT_SECRET`.

```bash
# PowerShell example
$env:DB_URL = "jdbc:mysql://127.0.0.1:3306/aike_crm_open_test?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC"
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "your-local-mysql-password"
$env:JWT_SECRET = "replace-with-a-random-secret-at-least-48-characters"
$env:GMAIL_MOCK = "true"
$env:GMAIL_ALLOW_NON_TEST_DB = "true"
```

Build and run:

```bash
cd backend
mvn -DskipTests package
java -jar target/aike-crm-0.1.0.jar --server.port=18182 --server.address=127.0.0.1
```

Health check: `http://127.0.0.1:18182/api/health`

### 3. Start frontend

```bash
cd frontend
npm ci
# Windows PowerShell:
$env:CRM_BACKEND_URL = "http://127.0.0.1:18182"
$env:CRM_WEB_PORT = "5173"
npm run dev
```

Open `http://127.0.0.1:5173`.

### Demo accounts

| Username | Password | Role |
|---|---|---|
| `admin` | `DemoAike#2026` | ADMIN |
| `sales` | `DemoAike#2026` | EMPLOYEE |

These accounts and all rows in `sql/demo-data.sql` are synthetic. Change them before any real use.

## Production-like build

```bash
cd frontend
npm run build
```

The backend jar and frontend `dist/` are self-contained build artifacts. The backend binds to the address and port you pass; do not expose it directly without an authenticated reverse proxy and TLS.

## Tests

Run backend unit tests (no database required):

```bash
cd backend
mvn test
```

The default Maven configuration runs unit tests and excludes `*IntegrationTest` and `GmailApiFailureTest`. Integration tests require dedicated MySQL test databases, migration setup and seeded test accounts; see `docs/TESTING.md`.

Frontend verification:

```bash
cd frontend
npm run build
```

## Screenshots

See [`screenshots/`](screenshots/):

- `dashboard.png`
- `customers.png`
- `projects.png`
- `quotations.png`
- `payments.png`
- `users.png`
- `b2b-customers.png`
- `gmail.png`

All screenshots use the synthetic demo database.

## Project layout

```text
aike-crm/
├── backend/                 Spring Boot source and tests
├── frontend/                Vue 3 + Vite source
├── sql/                     database create, schema and synthetic demo data
├── docs/                    architecture and testing notes
├── screenshots/             demo screenshots
├── .github/ISSUE_TEMPLATE/  issue forms
├── AGENTS.md                contributor/agent guidance
├── CONTRIBUTING.md
├── CHANGELOG.md
├── LICENSE                  Apache License 2.0
└── THIRD_PARTY_NOTICES.md
```

## Data and safety

- Do not commit `.env`, database dumps, customer data, OAuth tokens or private keys.
- The demo uses `.example`/`.invalid` domains and synthetic names only.
- Gmail mock mode is the default. Real Gmail mode requires your own OAuth client, token key and approved test account.
- Backups and uploaded contracts are written under `data/` by default; keep them outside source control.
- The release does not include the original internal Git history.

## License

Source code is released under the Apache License 2.0. Third-party dependencies remain under their own licenses; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). Confirm dependency and trademark requirements before commercial redistribution.

## Status

Community edition v0.1.0 — prepared from the validated internal CRM core, with synthetic demo data, public documentation and a small user-management addition. See [CHANGELOG.md](CHANGELOG.md) and [docs/TESTING.md](docs/TESTING.md).
