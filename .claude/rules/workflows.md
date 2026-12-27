# GitHub Actions and release rules

Apply to files under `.github/workflows/**` and Android release configuration.

- Keep debug validation and production release responsibilities separate.
- Production APKs must be signed with the existing persistent release keystore from GitHub Secrets.
- Never create or commit a replacement keystore or expose secret values in logs.
- Keep the application ID unchanged so installed users can update without losing app data.
- Ensure version codes increase for distributable updates.
- Verify APK existence and signature before publishing.
- Do not publish a production release for every ordinary source push unless explicitly intended.
- Inspect workflow triggers, tags, concurrency, and release asset naming before changing release automation.
