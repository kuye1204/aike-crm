# AIKE CRM Community v0.1.0

First public candidate of AIKE CRM Community: a self-hostable customer, project, quotation, payment and follow-up workspace for small engineering, design and manufacturing service teams.

## Highlights

- Customer management, including an overseas B2B pipeline with stages, duplicate checks, timeline and merge audit.
- Projects and design-delivery boards.
- Quotations with line items, revisions, version confirmation and payment plans.
- Payment records linked to customers, projects and quotations.
- Dashboard, follow-up records, products and samples.
- Admin/employee roles plus user management (create, role/status update, password reset, last-admin protection).
- Email integration seam: Gmail OAuth metadata review and local Mock provider.
- 23-table MySQL schema with synthetic demo data.
- English and Chinese documentation, 43 backend unit tests and 8 demo screenshots.

## Notes

- This is a community source release, not a hosted SaaS.
- Email integration currently means Gmail OAuth metadata review + Mock provider; generic SMTP/IMAP/Outlook providers are not included.
- No real customer data, production credentials or internal Git history are included.
- Apache License 2.0 for AIKE-authored code; see THIRD_PARTY_NOTICES for dependency obligations (including MySQL Connector/J's GPLv2 + FOSS Exception).

## Screenshots

![Dashboard](screenshots/dashboard.png)

More screenshots: `screenshots/`.

## Verification

- `mvn test`: 43 tests, 0 failures
- `npm run build`: PASS
- Synthetic demo database login and page smoke checks: PASS
