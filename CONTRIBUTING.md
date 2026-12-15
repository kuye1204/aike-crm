# Contributing

Thanks for considering a contribution to AIKE CRM Community.

## Before you start

- Search existing issues and discussions first.
- For a large feature, open an issue describing the use case before writing code.
- Keep changes small and focused; do not add real customer data, credentials or internal infrastructure configuration.
- Use synthetic test data only.

## Development

1. Read `README.md` and `docs/ARCHITECTURE.md`.
2. Run the demo database and backend locally.
3. Make one logical change per pull request.
4. Add or update automated tests for backend behavior.
5. Run the checks below before opening a PR.

```bash
cd backend
mvn test

cd ../frontend
npm ci
npm run build
```

## Pull request checklist

- [ ] The change is described in plain language.
- [ ] No credentials, tokens, real customer data or private hostnames are included.
- [ ] Backend tests pass (or the reason they cannot run is documented).
- [ ] Frontend build passes.
- [ ] README/docs are updated for user-visible changes.
- [ ] New dependencies have compatible licenses and are listed in `THIRD_PARTY_NOTICES.md`.

## Commit style

Use short, imperative messages, for example:

- `feat: add customer duplicate warning`
- `fix: prevent last-admin removal`
- `docs: clarify Gmail mock mode`

## Code style

- Java: standard Spring Boot conventions, constructor injection, no secrets in source.
- Vue: `<script setup>`, existing request helpers, avoid inline credentials.
- SQL: new migrations should be additive; do not rewrite an existing migration in place.

## Security

Do not open public issues containing a real vulnerability, customer record, token or password. Report security concerns privately to the maintainers listed in the repository profile.

## License

By contributing, you agree that your contributions are licensed under the Apache License 2.0.
