# Testing

## Backend unit tests

Default command (no database required):

```bash
cd backend
mvn test
```

The Maven Surefire configuration excludes `*IntegrationTest` and `GmailApiFailureTest` so a fresh clone can run the unit suite without a database. The suite covers authentication, JWT, roles, user-management guards, follow records, quote lifecycle rules, B2B normalization, Gmail classification and JSON security handlers.

Expected result for v0.1.0: **43 tests, 0 failures, 0 errors**.

## Backend integration tests

Integration tests are present but need dedicated MySQL test databases and seeded test accounts. They are not run by default. Use an isolated database; never point them at a real CRM database.

Relevant classes:

- `AuthIntegrationTest`
- `B2bCustomerIntegrationTest`
- `GmailIntegrationTest`
- `GmailApiFailureTest`
- `*IntegrationTest` suites for bulk, delivery, manufacturing, quotes, contracts, backup and reminders

Configure `TEST_DB_URL`, `TEST_DB_USERNAME`, `TEST_DB_PASSWORD` and `TEST_JWT_SECRET` in the environment and run with a test-specific database. The sanitized YAML files under `src/test/resources/` contain no real credentials.

## Frontend

```bash
cd frontend
npm ci
npm run build
```

There is no frontend unit-test runner in this release. The build performs Vue/Vite compilation and bundling. Browser smoke testing is done against the demo database.

## Demo verification

1. Start MySQL and seed `sql/schema.sql` + `sql/demo-data.sql`.
2. Start backend and frontend using the README steps.
3. Log in with `admin` / `DemoAike#2026`.
4. Verify dashboard, customers, projects, quotations, payments and users load.
5. Create a user, change a role/password and verify the list refreshes.
6. Confirm `sales` cannot call `/api/users`.
7. Open Gmail integration in mock mode; no external request is made.

## Evidence in the internal preparation

The internal preparation recorded the build, unit tests and browser screenshots from the demo database. Those records are not needed to run the community project and may contain local paths; do not publish internal evidence with credentials or machine-specific data.
