# Architecture

## Overview

```text
Vue 3 SPA (Vite)
  -> /api proxy
Spring Boot 3 REST API (JWT, Spring Security)
  -> MyBatis-Plus
MySQL 8.0
```

The frontend and backend are separate processes. In development Vite proxies `/api` to the backend; the frontend API modules use the `/api` prefix expected by the repository's release proxy convention. In production place both behind a TLS reverse proxy and serve `frontend/dist` as static files.

## Backend

- `controller/`: customer, project, quotation, payment, follow-up, user and dashboard-facing REST endpoints.
- `service/`: business services (customers, projects, quotations, payments, backup, JWT).
- `b2b/`: overseas B2B pipeline, duplicate detection, timeline, follow-ups and merge audit.
- `gmail/`: provider seam (`GmailClient`) with `GoogleGmailClient` and `MockGmailClient`, OAuth token encryption, sync and review services.
- `config/`: security, JWT filter, CORS, schema initialization.
- `security/`: `AuthUser`, role normalization and password hashing helper.
- `entity/` / `mapper/`: MyBatis-Plus entities and mappers.
- `sql/`: additive schema resources used by the application; the canonical fresh-install schema lives in `../sql/schema.sql`.

### Authentication and roles

- `/auth/login` verifies BCrypt passwords and issues a signed JWT.
- Roles are `ADMIN` and `EMPLOYEE`; `Roles.normalize` maps unknown values to `EMPLOYEE`.
- `/api/users/**` is admin-only. The user controller supports list/create/update, including role and status changes; it prevents disabling or demoting the last active admin.
- All other `/api/**` routes require authentication.

### Data

Core tables include `customer`, `project`, `quotation`, `payment`, `follow_record` and `sys_user`. Extended tables cover quote versions/payment plans, contracts, delivery boards, products/samples and the B2B/email review workflow. `sql/schema.sql` is generated from the validated schema and contains all tables; `sql/demo-data.sql` seeds a small synthetic graph.

### Email integration

`GmailClient` is the provider seam. `MockGmailClient` is selected with `GMAIL_MOCK=true` and supplies local fixtures; `GoogleGmailClient` is used with OAuth credentials. Tokens are encrypted with a key derived from `GMAIL_TOKEN_KEY`; no token is present in the repository. The current integration reads message metadata for manual review and lead creation; it does not send mail.

## Frontend

- `src/views/`: dashboard, customers, B2B customers, projects/delivery, quotations, payments, follow-ups, products, samples, Gmail integration and user management.
- `src/api/`: Axios wrappers per domain.
- `src/utils/`: token persistence, auth header and error handling.
- `src/router/`: authenticated routes; `/login` is public.

The sidebar exposes admin-only user management when the stored user role is `ADMIN`. Backend authorization remains authoritative.

## Demo boundary

All names, domains, identifiers and numbers in `sql/demo-data.sql` are synthetic. Demo accounts use a documented demo password and must be changed for any real deployment.
