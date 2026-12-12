# Production readiness tracker

This checklist is intentionally conservative. A successful frontend build alone does not make the application production-ready.

## Implemented on this branch

- [x] Added a single-host Docker Compose deployment scaffold: non-root backend and AI containers, production frontend image, private internal service network, persistent database/resume volumes, Caddy-managed HTTPS, and health checks. It still requires staging validation and does not replace the outstanding operational controls below.

- [x] Removed hardcoded database password and JWT signing key from Spring configuration; deployment must provide environment variables.
- [x] Added non-secret environment templates for frontend, backend, and AI service.
- [x] Added repository ignore rules for local environment files, generated files, and user uploads.
- [x] Removed committed personal resume PDFs from the current branch tree.
- [x] Removed verbose JWT filter logging and stopped logging raw JWT parser exception messages.
- [x] Centralized CORS configuration and removed controller-level wildcard CORS annotations.
- [x] Set safer production defaults for Hibernate schema handling, SQL logging, multipart limits, and open-session-in-view.
- [x] Removed the unused text-only interview page. The live voice interview remains the sole interview experience and is labelled **Personalized AI Mock Interview**.
- [x] Added GitHub Actions checks for frontend typecheck/build, backend tests against ephemeral MySQL, and AI-service tests plus Python syntax compilation.
- [x] Added Spring Boot Actuator health endpoints with only aggregate health exposed, no component details, and liveness/readiness probes; health GET requests are public for platform health checks.

## Blocking work before launch

- [ ] **Purge sensitive history.** The old resume PDFs and hardcoded credentials remain in earlier Git commits and may still be retrievable. Rotate database/JWT credentials immediately and rewrite Git history to remove personal files and secret values. Coordinate the history rewrite with collaborators.
- [x] **Authorization / IDOR (initial backend guard).** Resume upload derives its owner from the authenticated JWT email (the submitted userId is ignored); resume listing rejects another user's ID; extract, delete, analysis history, AI analysis, tailoring, and all live-interview endpoints verify ownership through a database ownership query. Foreign/missing resume IDs return the same 404 response. Unit tests cover current-user resolution, owned access, foreign-user rejection, and null IDs. **Still required:** run integration tests proving user A cannot read, analyze, tailor, interview with, or delete user B's resume through the HTTP API.
- [x] **Safe uploads (initial controls).** Enforce a 5 MB server-side cap, require PDF magic bytes and successful PDFBox parsing, reject encrypted/empty/over-100-page PDFs, ignore browser-supplied MIME types, generate UUID storage names, sanitize display filenames without using them in paths, and clean up stored files if database persistence fails. Tests cover spoofed MIME/non-PDF rejection, opaque names/path traversal, and cleanup after persistence failure. **Still required:** malware scanning and resource-exhaustion testing.
- [x] **Private storage (local deployment).** Store uploads under configurable `UPLOAD_DIR` (default `./var/private-uploads`), outside the frontend/static tree; constrain deletion to that root. **Still required:** provision a private persistent volume or private object storage in deployment, verify filesystem permissions/backups, and implement retention/account deletion policies.
- [x] **Initial database migration framework.** Added Flyway MySQL support and a V1 schema for fresh installs; CI now starts from an empty MySQL database, applies V1, and runs Hibernate with `ddl-auto=validate`. Existing non-empty databases are baselined at version 1 so V1 is not replayed over existing tables. **Still required before production:** take a backup, compare the live schema column-by-column with V1/entity mappings, verify Flyway baseline and validation against a copy of the real database, and create forward-only migrations for any differences. Do not point this branch at the live database until that rehearsal passes.
- [x] **Initial rate limiting.** Added configurable per-user limits for AI analysis, interview generation/follow-up/feedback, and tailoring; per-socket-peer-IP limits for login and registration; and per-user resume-upload limits. All are in-memory per-instance controls with bounded key tracking. **Still required:** move counters to a shared store such as Redis for multi-instance deployments, configure trusted-proxy IP handling at the edge, and add broader abuse controls (account lockout/verification, concurrency and global cost budgets).
- [ ] **AI service resilience.** Bounded provider request timeouts and transient-only retry/fallback handling are implemented. A minimal container health endpoint is available. Still required: concurrency limits, structured error responses, provider cost/usage budgets, and confirmation of model identifiers and provider quotas in the deployment account.
- [ ] **Privacy review.** Confirm the browser speech-recognition provider's audio handling, explain it in the consent notice, and ensure no audio/video recording is persisted. Publish retention and account deletion policies.
- [ ] **Operations.** Caddy is configured to obtain HTTPS certificates in the included single-host Compose deployment. Still required: managed secrets, encrypted off-host backups and restore drills, monitoring, error tracking, log redaction, alerting, resource limits, and a tested rollback plan.
- [ ] **Dependency review.** Resolve and verify all npm, Maven, and Python dependency advisories; commit lockfiles and run audits in CI.
- [ ] **End-to-end verification.** Test registration/login, upload, analysis, tailoring/export, live voice interview, typed fallback, follow-up questions, feedback, privacy controls, and cross-user authorization in a staging environment.

## Release gate

Do not deploy from this branch until every blocking item is checked, CI is green, the staging test suite passes, and the secret/history cleanup is verified.