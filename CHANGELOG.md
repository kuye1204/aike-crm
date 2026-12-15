# Changelog

All notable changes to AIKE CRM Community are documented here.

## [0.1.0] - 2026-12-15

### Added

- First public community candidate extracted from the validated internal CRM core.
- Customer management (domestic + overseas B2B pipeline).
- Project and design-delivery management.
- Quotation versions, confirmation and payment-plan support.
- Payment records linked to customer/project/quotation.
- Dashboard and follow-up reminders.
- Admin/employee roles with a new admin-only user-management page and API:
  - list users
  - create users
  - change role/status
  - reset password
  - protect the last active admin
- Provider seam for email integration with Gmail OAuth metadata review and local mock provider.
- Synthetic demo database, schema and demo accounts.
- Public English and Chinese READMEs, architecture and testing docs.
- Apache 2.0 license, third-party notices, contribution guide and issue templates.

### Changed for open-source distribution

- Removed internal deployment scripts, internal docs, DB dumps and original Git history.
- Removed hard-coded CORS origins in favor of `CRM_CORS_ORIGINS`.
- Made DB URL/username/password, JWT, backup directory and `mysqldump` path environment-configurable.
- Excluded database-dependent integration tests from the default `mvn test` run.
- Replaced internal example IPs in frontend placeholders with `example.com`.

### Known limitations

- Generic SMTP/IMAP/Outlook provider is not bundled; Gmail and mock are the provided providers.
- Frontend has no unit-test runner in this release; automated tests are backend JVM tests plus build checks.
- No Docker images for the app itself; Compose covers MySQL only.
- No billing/subscription features.
