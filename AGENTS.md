# AGENTS.md

Guidance for automated contributors and maintainers working in this repository.

## Scope

- This is a community open-source distribution of AIKE CRM.
- Do not add real customer records, production credentials, internal hostnames or original internal Git history.
- Keep demos synthetic and reproducible.

## Commands

```bash
# backend unit tests (no database)
cd backend && mvn test

# backend package (skip tests for a quick build)
cd backend && mvn -DskipTests package

# frontend build
cd frontend && npm ci && npm run build
```

## Ground rules

- Reuse existing services and patterns; do not reimplement a module without a clear issue.
- Keep the HTTP envelope (`code`, `message`, `data`) and JWT role checks consistent.
- Admin-only routes belong in `SecurityConfig` and must not rely only on the frontend.
- Never put passwords, tokens, private keys or customer data in source, tests, screenshots or logs.
- Use `.example` or `.invalid` domains in fixtures.
- New SQL must be additive; the fresh-install path is `sql/schema.sql` followed by `sql/demo-data.sql`.
- Update `THIRD_PARTY_NOTICES.md` when adding a dependency with a non-MIT/Apache license.
- Keep the README and architecture notes accurate when behavior changes.

## Mail integration

- `GMAIL_MOCK=true` is the default for local demos.
- Real Gmail mode must use environment-supplied client id/secret/token key; never commit them.
- Do not claim SMTP/IMAP support unless a provider and tests actually exist.
